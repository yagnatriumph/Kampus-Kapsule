from __future__ import annotations

import os
from datetime import date, datetime, timezone
from typing import Dict, List, Optional

import httpx
from bs4 import BeautifulSoup

from app.models import (
    AttendanceDto,
    MarkDto,
    PortalSnapshotDto,
    StudentProfileDto,
    SubjectDto,
)
from app.scrapers.base import (
    CampusPortalScraper,
    CaptchaRequiredError,
    PortalAuthError,
    PortalLoginResult,
    PortalUnavailableError,
)


class GenericHtmlPortalScraper(CampusPortalScraper):
    """Template scraper using httpx + BeautifulSoup for standard HTML campus portals.

    Configure via environment variables (see backend/README.md) and update the CSS
    selectors below to match your college's official student portal markup.
    Does NOT bypass CAPTCHAs or 2FA — raises CaptchaRequiredError instead.
    """

    def __init__(self) -> None:
        self.base_url = os.getenv("PORTAL_BASE_URL", "").rstrip("/")
        self.login_path = os.getenv("PORTAL_LOGIN_PATH", "/login")
        self.attendance_path = os.getenv("PORTAL_ATTENDANCE_PATH", "/attendance")
        self.marks_path = os.getenv("PORTAL_MARKS_PATH", "/marks")
        self.username_field = os.getenv("PORTAL_USERNAME_FIELD", "username")
        self.password_field = os.getenv("PORTAL_PASSWORD_FIELD", "password")

    def _resolve_base(self, portal_url: Optional[str]) -> str:
        url = (portal_url or self.base_url).rstrip("/")
        if not url.startswith("http"):
            raise PortalUnavailableError("PORTAL_BASE_URL is not configured.")
        return url

    async def login_and_fetch(
        self,
        username: str,
        password: str,
        portal_url: Optional[str] = None,
    ) -> PortalLoginResult:
        base = self._resolve_base(portal_url)
        async with httpx.AsyncClient(follow_redirects=True, timeout=20.0) as client:
            login_page = await client.get(f"{base}{self.login_path}")
            if login_page.status_code >= 500:
                raise PortalUnavailableError("Campus portal returned a server error.")

            soup = BeautifulSoup(login_page.text, "html.parser")
            self._check_for_captcha(soup)

            payload: Dict[str, str] = {
                self.username_field: username,
                self.password_field: password,
            }
            # Forward hidden CSRF / anti-forgery inputs from the login form
            for hidden in soup.select('form input[type="hidden"][name]'):
                payload[hidden["name"]] = hidden.get("value", "")

            resp = await client.post(f"{base}{self.login_path}", data=payload)
            if resp.status_code in (401, 403):
                raise PortalAuthError("Invalid campus portal credentials.")

            post_soup = BeautifulSoup(resp.text, "html.parser")
            self._check_for_captcha(post_soup)
            if post_soup.select_one(f'input[type="password"][name="{self.password_field}"]'):
                raise PortalAuthError("Login failed — check your username and password.")

            cookies = dict(client.cookies)
            snapshot = await self._scrape_pages(client, base, username)
            return PortalLoginResult(cookies=cookies, snapshot=snapshot)

    async def fetch_with_cookies(
        self,
        username: str,
        cookies: Dict[str, str],
        portal_url: Optional[str] = None,
    ) -> PortalSnapshotDto:
        base = self._resolve_base(portal_url)
        async with httpx.AsyncClient(
            cookies=cookies,
            follow_redirects=True,
            timeout=20.0,
        ) as client:
            return await self._scrape_pages(client, base, username)

    async def _scrape_pages(
        self,
        client: httpx.AsyncClient,
        base: str,
        username: str,
    ) -> PortalSnapshotDto:
        att_resp = await client.get(f"{base}{self.attendance_path}")
        att_soup = BeautifulSoup(att_resp.text, "html.parser")
        if att_soup.select_one('input[type="password"]'):
            raise PortalAuthError("Portal session expired.")

        marks_resp = await client.get(f"{base}{self.marks_path}")
        marks_soup = BeautifulSoup(marks_resp.text, "html.parser")

        subjects = self._parse_subjects(att_soup)
        attendance = self._parse_attendance(att_soup)
        marks = self._parse_marks(marks_soup)

        return PortalSnapshotDto(
            syncedAtIso=datetime.now(timezone.utc).isoformat(),
            source=base,
            student=StudentProfileDto(
                username=username.lower(),
                displayName=username,
                semesterLabel="Current Semester",
            ),
            subjects=subjects,
            attendance=attendance,
            marks=marks,
        )

    def _check_for_captcha(self, soup: BeautifulSoup) -> None:
        html_lower = str(soup).lower()
        markers = ("g-recaptcha", "h-captcha", "cf-turnstile", "captcha-img")
        if any(marker in html_lower for marker in markers):
            raise CaptchaRequiredError(
                "This portal requires a CAPTCHA/verification check. Please sign in directly in the browser."
            )

    def _parse_subjects(self, soup: BeautifulSoup) -> List[SubjectDto]:
        # Adjust CSS selectors to match your college's attendance table columns:
        # Expected columns: [Code, Name, Credits, Faculty, Room, Present, Absent]
        subjects: List[SubjectDto] = []
        for row in soup.select("table.attendance-table tbody tr"):
            cols = [c.get_text(strip=True) for c in row.select("td")]
            if len(cols) >= 5:
                subjects.append(
                    SubjectDto(
                        code=cols[0],
                        name=cols[1],
                        credits=int(cols[2]) if cols[2].isdigit() else 3,
                        faculty=cols[3],
                        room=cols[4],
                    )
                )
        return subjects

    def _parse_attendance(self, soup: BeautifulSoup) -> List[AttendanceDto]:
        records: List[AttendanceDto] = []
        today = date.today().isoformat()
        for row in soup.select("table.attendance-table tbody tr"):
            cols = [c.get_text(strip=True) for c in row.select("td")]
            if len(cols) >= 7:
                code = cols[0]
                present = int(cols[5]) if cols[5].isdigit() else 0
                absent = int(cols[6]) if cols[6].isdigit() else 0
                for _ in range(present):
                    records.append(AttendanceDto(subjectCode=code, dateIso=today, status="PRESENT"))
                for _ in range(absent):
                    records.append(AttendanceDto(subjectCode=code, dateIso=today, status="ABSENT"))
        return records

    def _parse_marks(self, soup: BeautifulSoup) -> List[MarkDto]:
        entries: List[MarkDto] = []
        today = date.today().isoformat()
        for row in soup.select("table.marks-table tbody tr"):
            cols = [c.get_text(strip=True) for c in row.select("td")]
            if len(cols) >= 5:
                try:
                    obtained = float(cols[3])
                    maximum = float(cols[4])
                except ValueError:
                    continue
                entries.append(
                    MarkDto(
                        subjectCode=cols[0],
                        title=cols[1],
                        type=cols[2].upper() if cols[2].upper() in {"QUIZ", "MID_SEM", "ASSIGNMENT", "LAB", "FINAL"} else "QUIZ",
                        obtained=obtained,
                        maxMarks=maximum,
                        weightage=maximum,
                        dateIso=today,
                    )
                )
        return entries
