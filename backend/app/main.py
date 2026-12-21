from __future__ import annotations

import logging
import os
from typing import List, Optional

from dotenv import load_dotenv
from fastapi import FastAPI, File, Form, Header, HTTPException, Query, UploadFile
from fastapi.responses import FileResponse
from pydantic import BaseModel

from app.buzz import UPLOAD_DIR, BuzzStore, save_uploaded_media
from app.campuses import CAMPUS_LOGIN_URLS, CAMPUS_ORDER, resolve_campus_url
from app.models import (
    AttendanceDetailsResponseDto,
    CampusInfoDto,
    LoginRequest,
    LoginResponseDto,
    PortalSectionResponseDto,
    PortalSnapshotDto,
)
from app.scrapers.amrita_aums import AmritaAumsScraper
from app.scrapers.base import (
    CampusPortalScraper,
    CaptchaRequiredError,
    PortalAuthError,
    PortalUnavailableError,
)
from app.scrapers.demo_portal import DemoPortalScraper
from app.scrapers.generic_html import GenericHtmlPortalScraper
from app.security import SESSION_TTL_SECONDS, SessionStore

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")
load_dotenv()

app = FastAPI(title="Kampus Kapsule Backend", version="2.2.0")
session_store = SessionStore()
buzz_store = BuzzStore()


def _create_scraper() -> CampusPortalScraper:
    # Default to the real Amrita AUMS CAS scraper — never return fake/random data.
    mode = os.getenv("PORTAL_MODE", "amrita").lower()
    if mode == "demo":
        return DemoPortalScraper()
    if mode == "html":
        return GenericHtmlPortalScraper()
    return AmritaAumsScraper()


scraper: CampusPortalScraper = _create_scraper()


@app.get("/health")
async def health() -> dict:
    return {"status": "ok", "mode": os.getenv("PORTAL_MODE", "amrita")}


@app.get("/api/v1/campuses", response_model=List[CampusInfoDto])
async def list_campuses() -> List[CampusInfoDto]:
    return [CampusInfoDto(name=name, loginUrl=CAMPUS_LOGIN_URLS[name]) for name in CAMPUS_ORDER]


@app.post("/api/v1/auth/login", response_model=LoginResponseDto)
async def login(request: LoginRequest) -> LoginResponseDto:
    campus_name, resolved_url = resolve_campus_url(request.campus, request.portal_url)
    try:
        if isinstance(scraper, AmritaAumsScraper):
            result = await scraper.login_and_fetch(
                username=request.username,
                password=request.password,
                portal_url=resolved_url,
                campus=campus_name,
            )
        else:
            result = await scraper.login_and_fetch(
                username=request.username,
                password=request.password,
                portal_url=resolved_url,
            )
    except CaptchaRequiredError as exc:
        raise HTTPException(
            status_code=403,
            detail={"code": "CAPTCHA_REQUIRED", "message": str(exc)},
        )
    except PortalAuthError as exc:
        raise HTTPException(
            status_code=401,
            detail={"code": "INVALID_CREDENTIALS", "message": str(exc)},
        )
    except PortalUnavailableError as exc:
        raise HTTPException(
            status_code=503,
            detail={"code": "PORTAL_UNAVAILABLE", "message": str(exc)},
        )

    session = session_store.create(
        username=request.username.strip(),
        portal_url=resolved_url,
        cookies=result.cookies,
    )
    buzz_store.ensure_user(
        username=request.username.strip(),
        display_name=result.snapshot.student.displayName,
        campus=campus_name,
    )
    return LoginResponseDto(
        token=session.token,
        expiresInSeconds=SESSION_TTL_SECONDS,
        snapshot=result.snapshot,
    )


@app.get("/api/v1/sync", response_model=PortalSnapshotDto)
async def sync(authorization: Optional[str] = Header(default=None)) -> PortalSnapshotDto:
    token = _extract_bearer(authorization)
    session = session_store.get(token)
    if session is None:
        raise HTTPException(
            status_code=401,
            detail={"code": "SESSION_EXPIRED", "message": "Session expired. Re-login required."},
        )

    try:
        return await scraper.fetch_with_cookies(
            username=session.username,
            cookies=session.cookies,
            portal_url=session.portal_url,
        )
    except CaptchaRequiredError as exc:
        raise HTTPException(
            status_code=403,
            detail={"code": "CAPTCHA_REQUIRED", "message": str(exc)},
        )
    except PortalAuthError as exc:
        session_store.delete(token)
        raise HTTPException(
            status_code=401,
            detail={"code": "SESSION_EXPIRED", "message": str(exc)},
        )
    except PortalUnavailableError as exc:
        raise HTTPException(
            status_code=503,
            detail={"code": "PORTAL_UNAVAILABLE", "message": str(exc)},
        )


@app.get("/api/v1/attendance/details", response_model=AttendanceDetailsResponseDto)
async def attendance_details(
    subjectCode: str = Query(..., min_length=1),
    semester: str = Query(default="1"),
    attendanceType: str = Query(default="Regular"),
    authorization: Optional[str] = Header(default=None),
) -> AttendanceDetailsResponseDto:
    token = _extract_bearer(authorization)
    session = session_store.get(token)
    if session is None:
        raise HTTPException(
            status_code=401,
            detail={"code": "SESSION_EXPIRED", "message": "Session expired. Re-login required."},
        )
    if not isinstance(scraper, AmritaAumsScraper):
        return AttendanceDetailsResponseDto(
            subjectCode=subjectCode,
            semester=semester,
            attendanceType=attendanceType,
            available=False,
            message="Individual attendance details are only available in live AUMS mode.",
        )
    try:
        return await scraper.fetch_subject_attendance_details(
            username=session.username,
            cookies=session.cookies,
            subject_code=subjectCode,
            semester=semester,
            attendance_type=attendanceType,
            portal_url=session.portal_url,
        )
    except PortalAuthError as exc:
        session_store.delete(token)
        raise HTTPException(status_code=401, detail={"code": "SESSION_EXPIRED", "message": str(exc)})
    except PortalUnavailableError as exc:
        raise HTTPException(status_code=503, detail={"code": "PORTAL_UNAVAILABLE", "message": str(exc)})


@app.get("/api/v1/portal/section/{section}", response_model=PortalSectionResponseDto)
async def portal_section(
    section: str,
    authorization: Optional[str] = Header(default=None),
) -> PortalSectionResponseDto:
    token = _extract_bearer(authorization)
    session = session_store.get(token)
    if session is None:
        raise HTTPException(
            status_code=401,
            detail={"code": "SESSION_EXPIRED", "message": "Session expired. Re-login required."},
        )
    if not isinstance(scraper, AmritaAumsScraper):
        return PortalSectionResponseDto(
            section=section,
            title=section.replace("_", " ").title(),
            available=False,
            message="Portal section data is unavailable.",
        )
    try:
        return await scraper.fetch_portal_section(
            username=session.username,
            cookies=session.cookies,
            section=section,
            portal_url=session.portal_url,
        )
    except PortalAuthError as exc:
        session_store.delete(token)
        raise HTTPException(status_code=401, detail={"code": "SESSION_EXPIRED", "message": str(exc)})
    except PortalUnavailableError as exc:
        raise HTTPException(status_code=503, detail={"code": "PORTAL_UNAVAILABLE", "message": str(exc)})


@app.get("/api/v1/opac/search", response_model=PortalSectionResponseDto)
async def opac_search(
    kind: str = Query(default="books", pattern="^(books|journals)$"),
    library: str = Query(default="All"),
    materialType: str = Query(default=""),
    searchField: str = Query(default="Title"),
    matchMode: str = Query(default="Starts With"),
    query: str = Query(default=""),
    authorization: Optional[str] = Header(default=None),
) -> PortalSectionResponseDto:
    token = _extract_bearer(authorization)
    session = session_store.get(token)
    if session is None:
        raise HTTPException(
            status_code=401,
            detail={"code": "SESSION_EXPIRED", "message": "Session expired. Re-login required."},
        )
    section = "opac_books" if kind == "books" else "opac_journals"
    if not isinstance(scraper, AmritaAumsScraper):
        return PortalSectionResponseDto(
            section=section,
            title="OPAC Search",
            available=False,
            message="OPAC data is unavailable.",
        )
    try:
        return await scraper.fetch_portal_section(
            username=session.username,
            cookies=session.cookies,
            section=section,
            portal_url=session.portal_url,
            query_params={
                "library": library,
                "materialType": materialType,
                "searchField": searchField,
                "matchMode": matchMode,
                "query": query,
            },
        )
    except PortalAuthError as exc:
        session_store.delete(token)
        raise HTTPException(status_code=401, detail={"code": "SESSION_EXPIRED", "message": str(exc)})
    except PortalUnavailableError as exc:
        raise HTTPException(status_code=503, detail={"code": "PORTAL_UNAVAILABLE", "message": str(exc)})


class FollowRequestBody(BaseModel):
    targetKkId: str


class RespondRequestBody(BaseModel):
    accept: bool


class MapPresenceBody(BaseModel):
    campus: str
    visible: bool = False
    xFraction: float = 0.5
    yFraction: float = 0.5


# Ephemeral in-memory anonymous Spidey Tracker presence (no names/IDs stored, 5-min TTL)
_map_presence: dict[str, dict] = {}
_PRESENCE_TTL_SECONDS = 300.0


def _anon_presence_key(username: str) -> str:
    import hashlib
    return hashlib.sha256(f"spidey-presence:{username.strip().lower()}".encode()).hexdigest()[:16]


def _prune_map_presence() -> None:
    import time
    now = time.time()
    expired = [k for k, v in _map_presence.items() if now - v["ts"] > _PRESENCE_TTL_SECONDS]
    for k in expired:
        _map_presence.pop(k, None)


@app.post("/api/v1/maps/presence")
async def update_map_presence(
    body: MapPresenceBody,
    authorization: Optional[str] = Header(default=None),
) -> dict:
    import time
    session = _require_session(authorization)
    _prune_map_presence()
    key = _anon_presence_key(session.username)
    if not body.visible:
        _map_presence.pop(key, None)
        return {"ok": True, "visible": False}
    _map_presence[key] = {
        "campus": body.campus.strip(),
        "xFraction": max(0.05, min(0.95, float(body.xFraction))),
        "yFraction": max(0.05, min(0.95, float(body.yFraction))),
        "ts": time.time(),
    }
    return {"ok": True, "visible": True}


@app.get("/api/v1/maps/presence")
async def get_map_presence(
    campus: str = Query(...),
    authorization: Optional[str] = Header(default=None),
) -> list:
    session = _require_session(authorization)
    _prune_map_presence()
    my_key = _anon_presence_key(session.username)
    target_campus = campus.strip().lower()
    # Return ONLY anonymous coordinates — never usernames, names, or KK IDs.
    return [
        {"id": k[:8], "xFraction": v["xFraction"], "yFraction": v["yFraction"]}
        for k, v in _map_presence.items()
        if k != my_key and v["campus"].lower() == target_campus
    ]


@app.get("/api/v1/buzz/me")
async def buzz_me(authorization: Optional[str] = Header(default=None)) -> dict:
    session = _require_session(authorization)
    campus_name, _ = resolve_campus_url(None, session.portal_url)
    return buzz_store.ensure_user(session.username, session.username, campus_name)


class ReportPostBody(BaseModel):
    reason: str
    details: str = ""


class ReactionBody(BaseModel):
    reaction: int  # 1 = like, -1 = dislike


@app.get("/api/v1/buzz/posts")
async def buzz_list_posts(
    scope: str = Query(default="campus", pattern="^(campus|following)$"),
    campus: Optional[str] = Query(default=None),
    category: Optional[str] = Query(default=None),
    sort: str = Query(default="newest", pattern="^(newest|top|category)$"),
    authorization: Optional[str] = Header(default=None),
) -> list:
    session = _require_session(authorization)
    default_campus, _ = resolve_campus_url(None, session.portal_url)
    return buzz_store.list_posts(
        viewer_username=session.username,
        scope=scope,
        campus=campus or default_campus,
        category=category,
        sort=sort,
    )


@app.post("/api/v1/buzz/posts")
async def buzz_create_post(
    text: str = Form(default=""),
    campus: str = Form(default=""),
    category: str = Form(default="General"),
    media: Optional[UploadFile] = File(default=None),
    authorization: Optional[str] = Header(default=None),
) -> dict:
    session = _require_session(authorization)
    default_campus, _ = resolve_campus_url(None, session.portal_url)
    requested_campus = campus.strip() or default_campus
    if requested_campus.lower() != default_campus.lower():
        raise HTTPException(
            status_code=403,
            detail={
                "code": "CAMPUS_RESTRICTED",
                "message": (
                    f"You can only post to your home campus ({default_campus}). "
                    "You can still view, like, dislike, and report posts on other campuses."
                ),
            },
        )
    media_type = "NONE"
    media_filename: Optional[str] = None
    if media is not None and media.filename:
        raw = await media.read()
        try:
            media_type, media_filename = save_uploaded_media(media.filename, raw)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail={"code": "INVALID_MEDIA", "message": str(exc)})
    if not text.strip() and media_type == "NONE":
        raise HTTPException(status_code=400, detail={"code": "EMPTY_POST", "message": "Write something or attach an image/video."})
    try:
        return buzz_store.create_post(
            username=session.username,
            campus=campus.strip() or default_campus,
            category=category,
            text=text,
            media_type=media_type,
            media_filename=media_filename,
        )
    except ValueError as exc:
        raise HTTPException(status_code=400, detail={"code": "CONTENT_POLICY_VIOLATION", "message": str(exc)})


@app.get("/api/v1/buzz/media/{filename}")
async def buzz_media(filename: str):
    safe = os.path.basename(filename)
    path = UPLOAD_DIR / safe
    if not path.exists() or not path.is_file():
        raise HTTPException(status_code=404, detail="Media not found.")
    return FileResponse(str(path))


@app.post("/api/v1/buzz/posts/{post_id}/like")
async def buzz_like_post(post_id: str, authorization: Optional[str] = Header(default=None)) -> dict:
    session = _require_session(authorization)
    return buzz_store.set_reaction(post_id, session.username, 1)


@app.post("/api/v1/buzz/posts/{post_id}/dislike")
async def buzz_dislike_post(post_id: str, authorization: Optional[str] = Header(default=None)) -> dict:
    session = _require_session(authorization)
    return buzz_store.set_reaction(post_id, session.username, -1)


@app.post("/api/v1/buzz/posts/{post_id}/report")
async def buzz_report_post(
    post_id: str,
    body: ReportPostBody,
    authorization: Optional[str] = Header(default=None),
) -> dict:
    session = _require_session(authorization)
    return buzz_store.report_post(post_id, session.username, body.reason, body.details)


@app.post("/api/v1/buzz/follow")
async def buzz_follow(body: FollowRequestBody, authorization: Optional[str] = Header(default=None)) -> dict:
    session = _require_session(authorization)
    return buzz_store.send_follow_request(session.username, body.targetKkId)


@app.get("/api/v1/buzz/requests")
async def buzz_requests(authorization: Optional[str] = Header(default=None)) -> list:
    session = _require_session(authorization)
    return buzz_store.list_incoming_requests(session.username)


@app.post("/api/v1/buzz/requests/{req_id}/respond")
async def buzz_respond_request(
    req_id: str,
    body: RespondRequestBody,
    authorization: Optional[str] = Header(default=None),
) -> dict:
    session = _require_session(authorization)
    return buzz_store.respond_request(session.username, req_id, body.accept)


def _require_session(authorization: Optional[str]):
    token = _extract_bearer(authorization)
    session = session_store.get(token)
    if session is None:
        raise HTTPException(
            status_code=401,
            detail={"code": "SESSION_EXPIRED", "message": "Session expired. Re-login required."},
        )
    return session


@app.post("/api/v1/auth/logout")
async def logout(authorization: Optional[str] = Header(default=None)) -> dict:
    if authorization and authorization.lower().startswith("bearer "):
        session_store.delete(authorization.split(" ", 1)[1].strip())
    return {"status": "logged_out"}


def _extract_bearer(header: Optional[str]) -> str:
    if not header or not header.lower().startswith("bearer "):
        raise HTTPException(
            status_code=401,
            detail={"code": "UNAUTHORIZED", "message": "Missing bearer token."},
        )
    return header.split(" ", 1)[1].strip()
