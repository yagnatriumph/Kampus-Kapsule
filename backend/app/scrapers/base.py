from __future__ import annotations

from abc import ABC, abstractmethod
from dataclasses import dataclass
from typing import Any, Dict, Optional

from app.models import PortalSnapshotDto


class PortalAuthError(Exception):
    """Raised when the campus portal rejects credentials."""


class CaptchaRequiredError(Exception):
    """Raised when the portal presents a CAPTCHA or 2FA challenge.

    The app must surface this error so the student can sign in directly
    through a visible browser/WebView rather than bypassing the challenge.
    """


class PortalUnavailableError(Exception):
    """Raised when the campus portal cannot be reached or parsed."""


@dataclass
class PortalLoginResult:
    cookies: Any
    snapshot: PortalSnapshotDto


class CampusPortalScraper(ABC):
    """Clean interface to plug in any college's official portal HTML/API."""

    @abstractmethod
    async def login_and_fetch(
        self,
        username: str,
        password: str,
        portal_url: Optional[str] = None,
    ) -> PortalLoginResult:
        raise NotImplementedError

    @abstractmethod
    async def fetch_with_cookies(
        self,
        username: str,
        cookies: Dict[str, str],
        portal_url: Optional[str] = None,
    ) -> PortalSnapshotDto:
        raise NotImplementedError
