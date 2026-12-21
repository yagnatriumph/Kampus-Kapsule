from __future__ import annotations

import hashlib
import re
import sqlite3
import uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional

from app.moderation import moderate_media_placeholder, moderate_post_text

BASE_DIR = Path(__file__).resolve().parent.parent
DB_PATH = BASE_DIR / "buzz.db"
UPLOAD_DIR = BASE_DIR / "uploads"
UPLOAD_DIR.mkdir(parents=True, exist_ok=True)

ALLOWED_IMAGE_EXT = {".jpg", ".jpeg", ".png", ".webp", ".gif"}
ALLOWED_VIDEO_EXT = {".mp4", ".mov", ".webm", ".mkv", ".3gp"}
MAX_MEDIA_BYTES = 25 * 1024 * 1024  # 25 MB
AUTO_HIDE_REPORT_THRESHOLD = 3

BUZZ_CATEGORIES = [
    "General",
    "Academics",
    "Events",
    "Sports",
    "Memes",
    "Lost & Found",
]


class BuzzStore:
    """SQLite-backed storage for Kampus Kapsule BUZZ (1:1 schema-compatible with Supabase Postgres)."""

    def __init__(self, db_path: Path = DB_PATH) -> None:
        self.db_path = db_path
        self._init_db()

    def _conn(self) -> sqlite3.Connection:
        con = sqlite3.connect(str(self.db_path))
        con.row_factory = sqlite3.Row
        return con

    def _init_db(self) -> None:
        with self._conn() as con:
            con.executescript(
                """
                CREATE TABLE IF NOT EXISTS buzz_users (
                    username TEXT PRIMARY KEY,
                    kk_id TEXT UNIQUE NOT NULL,
                    display_name TEXT NOT NULL,
                    campus TEXT NOT NULL,
                    created_at TEXT NOT NULL
                );
                CREATE TABLE IF NOT EXISTS buzz_posts (
                    id TEXT PRIMARY KEY,
                    author_username TEXT NOT NULL,
                    author_kk_id TEXT NOT NULL,
                    author_name TEXT NOT NULL,
                    campus TEXT NOT NULL,
                    category TEXT NOT NULL DEFAULT 'General',
                    text TEXT NOT NULL,
                    media_type TEXT NOT NULL DEFAULT 'NONE',
                    media_filename TEXT,
                    moderation_status TEXT NOT NULL DEFAULT 'APPROVED',
                    created_at TEXT NOT NULL
                );
                CREATE TABLE IF NOT EXISTS buzz_reactions (
                    post_id TEXT NOT NULL,
                    username TEXT NOT NULL,
                    reaction INTEGER NOT NULL, -- 1 = like, -1 = dislike
                    PRIMARY KEY (post_id, username)
                );
                CREATE TABLE IF NOT EXISTS buzz_reports (
                    id TEXT PRIMARY KEY,
                    post_id TEXT NOT NULL,
                    reporter_username TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    details TEXT NOT NULL DEFAULT '',
                    created_at TEXT NOT NULL,
                    UNIQUE (post_id, reporter_username)
                );
                CREATE TABLE IF NOT EXISTS buzz_follow_requests (
                    id TEXT PRIMARY KEY,
                    from_username TEXT NOT NULL,
                    to_username TEXT NOT NULL,
                    status TEXT NOT NULL DEFAULT 'PENDING',
                    created_at TEXT NOT NULL,
                    UNIQUE (from_username, to_username)
                );
                CREATE TABLE IF NOT EXISTS buzz_follows (
                    follower_username TEXT NOT NULL,
                    following_username TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    PRIMARY KEY (follower_username, following_username)
                );
                """
            )
            # Lightweight migrations for existing buzz.db files
            cols = {r["name"] for r in con.execute("PRAGMA table_info(buzz_posts)").fetchall()}
            if "category" not in cols:
                con.execute("ALTER TABLE buzz_posts ADD COLUMN category TEXT NOT NULL DEFAULT 'General'")
            if "moderation_status" not in cols:
                con.execute("ALTER TABLE buzz_posts ADD COLUMN moderation_status TEXT NOT NULL DEFAULT 'APPROVED'")
            # Migrate legacy buzz_likes table into buzz_reactions if present
            tables = {r["name"] for r in con.execute("SELECT name FROM sqlite_master WHERE type='table'").fetchall()}
            if "buzz_likes" in tables:
                con.execute(
                    "INSERT OR IGNORE INTO buzz_reactions (post_id, username, reaction) "
                    "SELECT post_id, username, 1 FROM buzz_likes"
                )
            con.commit()

    def ensure_user(self, username: str, display_name: str, campus: str) -> Dict[str, Any]:
        clean_user = username.strip().lower()
        clean_display = display_name.strip() or clean_user
        clean_campus = campus.strip() or "Amaravati"
        with self._conn() as con:
            row = con.execute("SELECT * FROM buzz_users WHERE username = ?", (clean_user,)).fetchone()
            if row:
                con.execute(
                    "UPDATE buzz_users SET display_name = ?, campus = ? WHERE username = ?",
                    (clean_display, clean_campus, clean_user),
                )
            else:
                digest = hashlib.sha256(clean_user.encode("utf-8")).hexdigest()
                numeric = str(int(digest[:8], 16) % 900000 + 100000)
                kk_id = f"KK-26-{numeric}"
                while con.execute("SELECT 1 FROM buzz_users WHERE kk_id = ?", (kk_id,)).fetchone():
                    kk_id = f"KK-26-{uuid.uuid4().int % 900000 + 100000}"
                con.execute(
                    "INSERT INTO buzz_users (username, kk_id, display_name, campus, created_at) VALUES (?, ?, ?, ?, ?)",
                    (clean_user, kk_id, clean_display, clean_campus, datetime.now(timezone.utc).isoformat()),
                )
            con.commit()
        return self.get_profile(clean_user)

    def get_profile(self, username: str) -> Dict[str, Any]:
        clean_user = username.strip().lower()
        with self._conn() as con:
            row = con.execute("SELECT * FROM buzz_users WHERE username = ?", (clean_user,)).fetchone()
            if not row:
                return {}
            followers = con.execute(
                "SELECT COUNT(*) FROM buzz_follows WHERE following_username = ?", (clean_user,)
            ).fetchone()[0]
            following = con.execute(
                "SELECT COUNT(*) FROM buzz_follows WHERE follower_username = ?", (clean_user,)
            ).fetchone()[0]
            pending = con.execute(
                "SELECT COUNT(*) FROM buzz_follow_requests WHERE to_username = ? AND status = 'PENDING'",
                (clean_user,),
            ).fetchone()[0]
            return {
                "username": row["username"],
                "kkId": row["kk_id"],
                "displayName": row["display_name"],
                "campus": row["campus"],
                "followersCount": followers,
                "followingCount": following,
                "pendingRequestsCount": pending,
            }

    def create_post(
        self,
        username: str,
        campus: str,
        category: str,
        text: str,
        media_type: str = "NONE",
        media_filename: Optional[str] = None,
    ) -> Dict[str, Any]:
        ok, reason = moderate_post_text(text)
        if not ok:
            raise ValueError(reason)

        clean_user = username.strip().lower()
        clean_cat = category.strip() if category.strip() in BUZZ_CATEGORIES else "General"
        user = self.ensure_user(clean_user, clean_user, campus)
        post_id = uuid.uuid4().hex[:16]
        now = datetime.now(timezone.utc).isoformat()
        with self._conn() as con:
            con.execute(
                """
                INSERT INTO buzz_posts
                (id, author_username, author_kk_id, author_name, campus, category, text,
                 media_type, media_filename, moderation_status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'APPROVED', ?)
                """,
                (
                    post_id,
                    clean_user,
                    user["kkId"],
                    user["displayName"],
                    campus or user["campus"],
                    clean_cat,
                    text.strip(),
                    media_type,
                    media_filename,
                    now,
                ),
            )
            con.commit()
        return self._format_post(post_id, clean_user)

    def list_posts(
        self,
        viewer_username: str,
        scope: str = "campus",
        campus: Optional[str] = None,
        category: Optional[str] = None,
        sort: str = "newest",
    ) -> List[Dict[str, Any]]:
        clean_viewer = viewer_username.strip().lower()
        where = ["p.moderation_status = 'APPROVED'"]
        params: List[Any] = []

        if scope == "following":
            where.append(
                "(p.author_username = ? OR p.author_username IN "
                "(SELECT following_username FROM buzz_follows WHERE follower_username = ?))"
            )
            params.extend([clean_viewer, clean_viewer])
        elif campus and campus.strip() and campus.strip().lower() != "all":
            where.append("LOWER(p.campus) = LOWER(?)")
            params.append(campus.strip())

        if category and category.strip() and category.strip().lower() != "all":
            where.append("LOWER(p.category) = LOWER(?)")
            params.append(category.strip())

        where_sql = " AND ".join(where)
        sql = f"""
            SELECT p.*,
                COALESCE((SELECT COUNT(*) FROM buzz_reactions r WHERE r.post_id = p.id AND r.reaction = 1), 0) AS likes_count,
                COALESCE((SELECT COUNT(*) FROM buzz_reactions r WHERE r.post_id = p.id AND r.reaction = -1), 0) AS dislikes_count
            FROM buzz_posts p
            WHERE {where_sql}
        """
        if sort == "top":
            sql += " ORDER BY likes_count DESC, p.created_at DESC LIMIT 100"
        elif sort == "category":
            sql += " ORDER BY p.category ASC, p.created_at DESC LIMIT 100"
        else:
            sql += " ORDER BY p.created_at DESC LIMIT 100"

        with self._conn() as con:
            rows = con.execute(sql, params).fetchall()
            return [self._row_to_post(con, row, clean_viewer) for row in rows]

    def set_reaction(self, post_id: str, username: str, value: int) -> Dict[str, Any]:
        """Toggles like (1) or dislike (-1). Calling with same value removes reaction."""
        clean_user = username.strip().lower()
        target = 1 if value >= 0 else -1
        with self._conn() as con:
            existing = con.execute(
                "SELECT reaction FROM buzz_reactions WHERE post_id = ? AND username = ?",
                (post_id, clean_user),
            ).fetchone()
            if existing and existing["reaction"] == target:
                con.execute(
                    "DELETE FROM buzz_reactions WHERE post_id = ? AND username = ?",
                    (post_id, clean_user),
                )
                my_reaction = 0
            elif existing:
                con.execute(
                    "UPDATE buzz_reactions SET reaction = ? WHERE post_id = ? AND username = ?",
                    (target, post_id, clean_user),
                )
                my_reaction = target
            else:
                con.execute(
                    "INSERT INTO buzz_reactions (post_id, username, reaction) VALUES (?, ?, ?)",
                    (post_id, clean_user, target),
                )
                my_reaction = target
            likes = con.execute(
                "SELECT COUNT(*) FROM buzz_reactions WHERE post_id = ? AND reaction = 1", (post_id,)
            ).fetchone()[0]
            dislikes = con.execute(
                "SELECT COUNT(*) FROM buzz_reactions WHERE post_id = ? AND reaction = -1", (post_id,)
            ).fetchone()[0]
            con.commit()
            return {
                "postId": post_id,
                "likesCount": likes,
                "dislikesCount": dislikes,
                "likedByMe": my_reaction == 1,
                "dislikedByMe": my_reaction == -1,
            }

    def report_post(
        self,
        post_id: str,
        reporter_username: str,
        reason: str,
        details: str = "",
    ) -> Dict[str, Any]:
        clean_user = reporter_username.strip().lower()
        clean_reason = reason.strip() or "Other"
        with self._conn() as con:
            exists = con.execute("SELECT 1 FROM buzz_posts WHERE id = ?", (post_id,)).fetchone()
            if not exists:
                return {"ok": False, "message": "Post not found."}
            con.execute(
                """
                INSERT OR REPLACE INTO buzz_reports (id, post_id, reporter_username, reason, details, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (uuid.uuid4().hex[:14], post_id, clean_user, clean_reason, details.strip(), datetime.now(timezone.utc).isoformat()),
            )
            count = con.execute(
                "SELECT COUNT(*) FROM buzz_reports WHERE post_id = ?", (post_id,)
            ).fetchone()[0]
            hidden = False
            if count >= AUTO_HIDE_REPORT_THRESHOLD:
                con.execute(
                    "UPDATE buzz_posts SET moderation_status = 'HIDDEN' WHERE id = ?", (post_id,)
                )
                hidden = True
            con.commit()
            msg = (
                "Report submitted — this post has been hidden for moderation review."
                if hidden
                else "Report submitted. Thank you for keeping Kampus Kapsule safe."
            )
            return {"ok": True, "status": "HIDDEN" if hidden else "REPORTED", "message": msg}

    def send_follow_request(self, from_username: str, target_kk_id: str) -> Dict[str, Any]:
        clean_from = from_username.strip().lower()
        clean_kk = target_kk_id.strip().upper()
        m = re.search(r"(KK-\d{2}-\d{6})", clean_kk)
        if m:
            clean_kk = m.group(1)

        with self._conn() as con:
            target = con.execute("SELECT * FROM buzz_users WHERE UPPER(kk_id) = ?", (clean_kk,)).fetchone()
            if not target:
                return {"ok": False, "message": f"No student found with ID {clean_kk}."}
            target_user = target["username"]
            if target_user == clean_from:
                return {"ok": False, "message": "That's your own Kampus Kapsule ID."}
            already = con.execute(
                "SELECT 1 FROM buzz_follows WHERE follower_username = ? AND following_username = ?",
                (clean_from, target_user),
            ).fetchone()
            if already:
                return {"ok": True, "status": "FOLLOWING", "message": f"You already follow {target['display_name']}."}
            existing = con.execute(
                "SELECT id, status FROM buzz_follow_requests WHERE from_username = ? AND to_username = ?",
                (clean_from, target_user),
            ).fetchone()
            if existing and existing["status"] == "PENDING":
                return {"ok": True, "status": "PENDING", "message": f"Follow request already sent to {clean_kk}."}

            req_id = uuid.uuid4().hex[:14]
            now = datetime.now(timezone.utc).isoformat()
            if existing:
                con.execute(
                    "UPDATE buzz_follow_requests SET status = 'PENDING', created_at = ? WHERE id = ?",
                    (now, existing["id"]),
                )
            else:
                con.execute(
                    """
                    INSERT INTO buzz_follow_requests (id, from_username, to_username, status, created_at)
                    VALUES (?, ?, ?, 'PENDING', ?)
                    """,
                    (req_id, clean_from, target_user, now),
                )
            con.commit()
            return {
                "ok": True,
                "status": "PENDING",
                "message": f"Follow request sent to {target['display_name']} ({clean_kk})!",
            }

    def list_incoming_requests(self, username: str) -> List[Dict[str, Any]]:
        clean_user = username.strip().lower()
        with self._conn() as con:
            rows = con.execute(
                """
                SELECT r.id, r.created_at, u.kk_id, u.display_name, u.campus
                FROM buzz_follow_requests r
                JOIN buzz_users u ON u.username = r.from_username
                WHERE r.to_username = ? AND r.status = 'PENDING'
                ORDER BY r.created_at DESC
                """,
                (clean_user,),
            ).fetchall()
            return [
                {
                    "id": row["id"],
                    "fromKkId": row["kk_id"],
                    "fromDisplayName": row["display_name"],
                    "campus": row["campus"],
                    "createdAtIso": row["created_at"],
                }
                for row in rows
            ]

    def respond_request(self, username: str, request_id: str, accept: bool) -> Dict[str, Any]:
        clean_user = username.strip().lower()
        with self._conn() as con:
            row = con.execute(
                "SELECT * FROM buzz_follow_requests WHERE id = ? AND to_username = ?",
                (request_id, clean_user),
            ).fetchone()
            if not row:
                return {"ok": False, "message": "Follow request not found."}
            status = "ACCEPTED" if accept else "DECLINED"
            con.execute("UPDATE buzz_follow_requests SET status = ? WHERE id = ?", (status, request_id))
            if accept:
                con.execute(
                    """
                    INSERT OR IGNORE INTO buzz_follows (follower_username, following_username, created_at)
                    VALUES (?, ?, ?)
                    """,
                    (row["from_username"], clean_user, datetime.now(timezone.utc).isoformat()),
                )
            con.commit()
            return {"ok": True, "status": status}

    def _format_post(self, post_id: str, viewer_username: str) -> Dict[str, Any]:
        with self._conn() as con:
            row = con.execute(
                """
                SELECT p.*,
                    COALESCE((SELECT COUNT(*) FROM buzz_reactions r WHERE r.post_id = p.id AND r.reaction = 1), 0) AS likes_count,
                    COALESCE((SELECT COUNT(*) FROM buzz_reactions r WHERE r.post_id = p.id AND r.reaction = -1), 0) AS dislikes_count
                FROM buzz_posts p WHERE p.id = ?
                """,
                (post_id,),
            ).fetchone()
            return self._row_to_post(con, row, viewer_username)

    def _row_to_post(self, con: sqlite3.Connection, row: sqlite3.Row, viewer_username: str) -> Dict[str, Any]:
        my_rx = con.execute(
            "SELECT reaction FROM buzz_reactions WHERE post_id = ? AND username = ?",
            (row["id"], viewer_username),
        ).fetchone()
        rx = my_rx["reaction"] if my_rx else 0
        is_following = con.execute(
            "SELECT 1 FROM buzz_follows WHERE follower_username = ? AND following_username = ?",
            (viewer_username, row["author_username"]),
        ).fetchone() is not None
        media_url = f"/api/v1/buzz/media/{row['media_filename']}" if row["media_filename"] else None
        return {
            "id": row["id"],
            "authorKkId": row["author_kk_id"],
            "authorName": row["author_name"],
            "campus": row["campus"],
            "category": row["category"] if "category" in row.keys() else "General",
            "text": row["text"],
            "mediaType": row["media_type"],
            "mediaUrl": media_url,
            "likesCount": row["likes_count"],
            "dislikesCount": row["dislikes_count"],
            "likedByMe": rx == 1,
            "dislikedByMe": rx == -1,
            "isFollowingAuthor": is_following,
            "isMine": row["author_username"] == viewer_username,
            "createdAtIso": row["created_at"],
        }


def save_uploaded_media(original_filename: str, content: bytes) -> tuple[str, str]:
    ext = Path(original_filename or "").suffix.lower()
    if ext in ALLOWED_IMAGE_EXT:
        media_type = "IMAGE"
    elif ext in ALLOWED_VIDEO_EXT:
        media_type = "VIDEO"
    else:
        raise ValueError("Unsupported file type. Upload an image (JPG/PNG/WebP/GIF) or video (MP4/MOV/WebM).")
    if len(content) > MAX_MEDIA_BYTES:
        raise ValueError("Media file exceeds 25 MB limit.")
    ok, reason = moderate_media_placeholder(media_type, original_filename, len(content))
    if not ok:
        raise ValueError(reason)
    safe_name = f"{uuid.uuid4().hex}{ext}"
    (UPLOAD_DIR / safe_name).write_bytes(content)
    return media_type, safe_name
