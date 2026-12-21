from __future__ import annotations

import secrets
import time
from dataclasses import dataclass
from typing import Any, Dict, Optional

SESSION_TTL_SECONDS = 60 * 60 * 24  # 24 hours


@dataclass
class ActiveSession:
    token: str
    username: str
    portal_url: Optional[str]
    cookies: Any
    expires_at: float


class SessionStore:
    """In-memory session store. Never persists plaintext passwords to disk."""

    def __init__(self) -> None:
        self._sessions: Dict[str, ActiveSession] = {}

    def create(
        self,
        username: str,
        portal_url: Optional[str],
        cookies: Any,
        ttl_seconds: int = SESSION_TTL_SECONDS,
    ) -> ActiveSession:
        token = secrets.token_urlsafe(32)
        session = ActiveSession(
            token=token,
            username=username,
            portal_url=portal_url,
            cookies=cookies,
            expires_at=time.time() + ttl_seconds,
        )
        self._sessions[token] = session
        return session

    def get(self, token: str) -> Optional[ActiveSession]:
        session = self._sessions.get(token)
        if not session:
            return None
        if time.time() >= session.expires_at:
            self._sessions.pop(token, None)
            return None
        return session

    def delete(self, token: str) -> None:
        self._sessions.pop(token, None)
