from __future__ import annotations

from datetime import date, datetime, timedelta, timezone
from typing import Dict, Optional

from app.models import (
    AttendanceDto,
    MarkDto,
    PortalSnapshotDto,
    StudentProfileDto,
    SubjectDto,
)
from app.scrapers.base import (
    CampusPortalScraper,
    PortalAuthError,
    PortalLoginResult,
)


class DemoPortalScraper(CampusPortalScraper):
    """Default local adapter so Kampus Kapsule's login + refresh flow works out of the box.

    Set PORTAL_MODE=html and configure selectors in `generic_html.py` when connecting
    to a real campus portal URL.
    """

    def __init__(self) -> None:
        self._sync_counter: Dict[str, int] = {}

    async def login_and_fetch(
        self,
        username: str,
        password: str,
        portal_url: Optional[str] = None,
    ) -> PortalLoginResult:
        clean_user = username.strip()
        if not clean_user or len(password) < 4:
            raise PortalAuthError("Invalid credentials. Password must be at least 4 characters.")

        cookies = {"demo_session": f"sess_{clean_user.lower()}"}
        snapshot = self._build_snapshot(clean_user)
        return PortalLoginResult(cookies=cookies, snapshot=snapshot)

    async def fetch_with_cookies(
        self,
        username: str,
        cookies: Dict[str, str],
        portal_url: Optional[str] = None,
    ) -> PortalSnapshotDto:
        if not cookies.get("demo_session"):
            raise PortalAuthError("Portal session expired. Please sign in again.")
        return self._build_snapshot(username)

    def _build_snapshot(self, username: str) -> PortalSnapshotDto:
        count = self._sync_counter.get(username, 0) + 1
        self._sync_counter[username] = count
        today = date.today()
        display = username.split("@")[0].replace(".", " ").replace("_", " ").title()

        subjects = [
            SubjectDto(code="CS301", name="Data Structures & Algorithms", credits=4, faculty="Dr. A. Nair", room="AB-201"),
            SubjectDto(code="CS302", name="Operating Systems", credits=4, faculty="Prof. R. Menon", room="AB-104"),
            SubjectDto(code="CS303", name="Database Systems", credits=3, faculty="Dr. S. Kulkarni", room="CS-302"),
            SubjectDto(code="CS304", name="Computer Networks", credits=3, faculty="Prof. K. Verma", room="CS-205"),
            SubjectDto(code="MA301", name="Discrete Mathematics", credits=3, faculty="Dr. P. Rao", room="LH-108"),
        ]

        attendance = []

        def add_records(code: str, present: int, absent: int, cancelled: int = 0) -> None:
            offset = 1
            for _ in range(present):
                attendance.append(AttendanceDto(subjectCode=code, dateIso=(today - timedelta(days=offset)).isoformat(), status="PRESENT"))
                offset += 1
            for _ in range(absent):
                attendance.append(AttendanceDto(subjectCode=code, dateIso=(today - timedelta(days=offset)).isoformat(), status="ABSENT"))
                offset += 1
            for _ in range(cancelled):
                attendance.append(AttendanceDto(subjectCode=code, dateIso=(today - timedelta(days=offset)).isoformat(), status="CANCELLED"))
                offset += 1

        # Add 1 extra present class on subsequent refreshes so live updates are visible
        bonus = min(count - 1, 3)
        add_records("CS301", 19 + bonus, 3, 1)
        add_records("CS302", 15, 5)
        add_records("CS303", 12 + (1 if count >= 2 else 0), 6, 1)
        add_records("CS304", 16, 4)
        add_records("MA301", 17, 2, 1)

        marks = [
            MarkDto(subjectCode="CS301", title="Quiz 1", type="QUIZ", obtained=8.5, maxMarks=10.0, weightage=10.0, dateIso=(today - timedelta(days=50)).isoformat()),
            MarkDto(subjectCode="CS301", title="Mid-Sem", type="MID_SEM", obtained=26.0, maxMarks=30.0, weightage=30.0, dateIso=(today - timedelta(days=20)).isoformat()),
            MarkDto(subjectCode="CS302", title="OS Quiz 1", type="QUIZ", obtained=7.5 if count >= 2 else 7.0, maxMarks=10.0, weightage=10.0, dateIso=(today - timedelta(days=44)).isoformat()),
            MarkDto(subjectCode="CS302", title="Mid-Sem", type="MID_SEM", obtained=23.0, maxMarks=30.0, weightage=30.0, dateIso=(today - timedelta(days=14)).isoformat()),
            MarkDto(subjectCode="CS303", title="ER Diagram", type="ASSIGNMENT", obtained=16.0, maxMarks=20.0, weightage=15.0, dateIso=(today - timedelta(days=36)).isoformat()),
            MarkDto(subjectCode="CS303", title="SQL Lab", type="LAB", obtained=18.0, maxMarks=20.0, weightage=15.0, dateIso=(today - timedelta(days=7)).isoformat()),
            MarkDto(subjectCode="CS304", title="Mid-Sem", type="MID_SEM", obtained=21.0, maxMarks=30.0, weightage=30.0, dateIso=(today - timedelta(days=28)).isoformat()),
            MarkDto(subjectCode="MA301", title="Mid-Sem", type="MID_SEM", obtained=25.5, maxMarks=30.0, weightage=30.0, dateIso=(today - timedelta(days=24)).isoformat()),
        ]

        return PortalSnapshotDto(
            syncedAtIso=datetime.now(timezone.utc).isoformat(),
            source="demo-portal-backend",
            student=StudentProfileDto(
                username=username.lower().replace(" ", "_"),
                displayName=display,
                semesterLabel="Semester 5",
            ),
            subjects=subjects,
            attendance=attendance,
            marks=marks,
        )
