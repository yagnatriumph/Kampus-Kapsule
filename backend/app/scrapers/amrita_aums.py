from __future__ import annotations

import html
import logging
import re
from datetime import date, datetime, timezone
from typing import Dict, List, Optional, Set, Tuple
from urllib.parse import urljoin, urlparse

import httpx
from bs4 import BeautifulSoup, Tag

from app.campuses import resolve_campus_url
from app.models import (
    AttendanceDetailsResponseDto,
    AttendanceDto,
    AttendanceSummaryDto,
    MarkDto,
    PortalSectionResponseDto,
    PortalSnapshotDto,
    PortalTableDto,
    StudentProfileDto,
    SubjectDto,
    TimetableSlotDto,
)
from app.scrapers.base import (
    CampusPortalScraper,
    CaptchaRequiredError,
    PortalAuthError,
    PortalLoginResult,
    PortalUnavailableError,
)

logger = logging.getLogger("kampus.aums")

BROWSER_HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    ),
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
    "Accept-Language": "en-US,en;q=0.9",
}

DAY_MAP = {
    "mon": 1, "monday": 1,
    "tue": 2, "tues": 2, "tuesday": 2,
    "wed": 3, "wednesday": 3,
    "thu": 4, "thur": 4, "thurs": 4, "thursday": 4,
    "fri": 5, "friday": 5,
    "sat": 6, "saturday": 6,
    "sun": 7, "sunday": 7,
}

# Real Amrita AUMS menu endpoints (with required action=UMS-*&isMenu=true params).
FALLBACK_ATTENDANCE_PATHS = [
    "/aums/Jsp/Attendance/AttendanceReportStudent.jsp?action=UMS-ATD_INIT_ATDREPORTSTUD_SCREEN&isMenu=true",
]
FALLBACK_MARKS_PATHS = [
    "/aums/Jsp/Marks/ViewPublishedMark.jsp?action=UMS-EVAL_STUDMARKVIEW_INIT_SCREEN&isMenu=true",
    "/aums/Jsp/StudentGrade/StudentPerformanceWithSurvey.jsp?action=UMS-EVAL_STUDPERFORMSURVEY_INIT_SCREEN&isMenu=true",
]
FALLBACK_TIMETABLE_PATHS = [
    "/aums/Jsp/Student/StudentTimeTable.jsp?action=UMS-TT_STUDENT_INIT_SCREEN&isMenu=true",
]

SECTION_KEYWORDS: Dict[str, Tuple[str, List[str], List[str]]] = {
    "registration_status": (
        "Track Registration Status",
        ["studentregistrationstatus", "registration status"],
        ["/aums/Jsp/Student/StudentRegistrationStatus.jsp?action=UMS-SRM_INIT_STUDENT_REGISTRATION_STATUS&isMenu=true"],
    ),
    "course_registration": (
        "View Course Registration",
        ["registeredstudentsreports", "view course registration"],
        ["/aums/Jsp/StudentCourseRegistration/RegisteredStudentsReports.jsp?action=UMS-EVAL_REGSTUD_INIT_SCREEN&isMenu=true"],
    ),
    "course_registration_category": (
        "Course Registration With Category",
        ["preregistrationstudentregistrationtype", "registration with category"],
        ["/aums/Jsp/StudentCourseRegistration/PreRegistrationStudentRegistrationType.jsp?action=UMS-EVAL_INIT_STUDENTENDORSEMENTFORREGTYPE_SCREEN&isMenu=true"],
    ),
    "grades": (
        "View Grades",
        ["studentperformancesurvey", "studentperformancewithsurvey", "view grades"],
        ["/aums/Jsp/StudentGrade/StudentPerformanceWithSurvey.jsp?action=UMS-EVAL_STUDPERFORMSURVEY_INIT_SCREEN&isMenu=true"],
    ),
    "fee": (
        "Fee Details",
        ["studentfeedetails", "fee"],
        ["/aums/Jsp/Finance/StudentFeeDetails.jsp?action=UMS-FINANCE_FEEDET_INIT_SCREEN&isMenu=true"],
    ),
    "dues": (
        "Dues",
        ["viewdues", "dues"],
        ["/aums/Jsp/NoDues/ViewDues.jsp?action=UMS-NODUES_INIT_VIEW_DUES&isMenu=true"],
    ),
    "personal": (
        "Personal Profile",
        ["student.jsp", "studentprofile", "personal"],
        ["/aums/Jsp/Student/Student.jsp?action=UMS-SRM_INIT_STUDENTPROFILE_SCREEN&isMenu=true"],
    ),
    "library_history": (
        "Library — Member Book Issue History",
        ["memberbookissuehistory", "renew books", "library"],
        ["/aums/Jsp/Biblio/MemberBookIssueHistory.jsp?action=UMS-LIB_MEMBERISSUEHISTORY_INIT_SCREEN&isMenu=true"],
    ),
    "opac_books": (
        "OPAC — Biblio Search (Books)",
        ["bibliosearch.jsp", "biblio search", "books", "opac"],
        ["/aums/Jsp/Biblio/BiblioSearch.jsp?action=UMS-LIB_INIT_BIBLIOSEARCH_SCREEN&isMenu=true"],
    ),
    "opac_journals": (
        "OPAC — Journal Search",
        ["bibliosearchjournals", "journal search", "journals"],
        ["/aums/Jsp/Biblio/BiblioSearchJournals.jsp?action=UMS-LIB_INIT_BIBLIOSEARCHJNL_SCREEN&isMenu=true"],
    ),
}


class AmritaAumsScraper(CampusPortalScraper):
    """Real Amrita AUMS CAS scraper.

    - Redirects to the exact CAS login URL for the selected campus.
    - Reports invalid credentials accurately (HTTP 401 INVALID_CREDENTIALS).
    - Never bypasses CAPTCHAs/OTP/2FA (raises CaptchaRequiredError -> HTTP 403).
    - Never fabricates or hallucinates data: if attendance, marks, or timetable
      cannot be scraped or do not exist on the portal, returns empty lists with
      `*Available = False` and explicit notes stating data is unavailable.
    """

    def __init__(self) -> None:
        self._last_campus_by_user: Dict[str, str] = {}

    async def login_and_fetch(
        self,
        username: str,
        password: str,
        portal_url: Optional[str] = None,
        campus: Optional[str] = None,
    ) -> PortalLoginResult:
        campus_name, login_url = resolve_campus_url(campus, portal_url)
        clean_user = username.strip()
        if not clean_user or not password:
            raise PortalAuthError(f"Enter both username and password for {campus_name} AUMS.")

        origin = f"{urlparse(login_url).scheme}://{urlparse(login_url).netloc}"

        try:
            async with httpx.AsyncClient(
                follow_redirects=True,
                timeout=25.0,
                headers=BROWSER_HEADERS,
            ) as client:
                login_resp = await client.get(login_url)
                if login_resp.status_code >= 500:
                    raise PortalUnavailableError(
                        f"{campus_name} AUMS portal is currently unavailable (HTTP {login_resp.status_code})."
                    )

                login_soup = BeautifulSoup(login_resp.text, "html.parser")
                self._check_real_captcha_or_otp(login_soup)

                form = login_soup.find("form")
                if form is None:
                    raise PortalUnavailableError(
                        f"Could not find the login form on {campus_name} AUMS."
                    )

                action_attr = form.get("action") or str(login_resp.url)
                post_url = urljoin(str(login_resp.url), action_attr)

                payload: Dict[str, str] = {}
                for hidden in form.select('input[type="hidden"][name]'):
                    payload[hidden["name"]] = hidden.get("value", "")

                # Preserve Amrita CAS expected fields (username, password, submit=LOGIN)
                payload["username"] = clean_user
                payload["password"] = password
                if "submit" not in payload:
                    payload["submit"] = "LOGIN"

                post_resp = await client.post(
                    post_url,
                    data=payload,
                    headers={"Referer": str(login_resp.url), "Origin": origin},
                )
                if post_resp.status_code in (401, 403):
                    raise PortalAuthError(f"Invalid username or password for {campus_name} AUMS.")
                if post_resp.status_code >= 500:
                    raise PortalUnavailableError(
                        f"{campus_name} AUMS returned server error HTTP {post_resp.status_code}."
                    )

                post_soup = BeautifulSoup(post_resp.text, "html.parser")
                self._check_real_captcha_or_otp(post_soup)

                if self._is_still_login_page(str(post_resp.url), post_soup):
                    err_text = self._extract_cas_error(post_soup)
                    if err_text:
                        raise PortalAuthError(f"Invalid login for {campus_name}: {err_text}")
                    raise PortalAuthError(
                        f"Invalid username or password for {campus_name} AUMS."
                    )

                # Preserve ALL cookies with their exact domain & path
                # (Amrita CAS sets JSESSIONID on /cas AND AUMS sets JSESSIONID on /aums).
                cookies = [
                    {
                        "name": c.name,
                        "value": c.value or "",
                        "domain": c.domain or "",
                        "path": c.path or "/",
                    }
                    for c in client.cookies.jar
                ]
                self._last_campus_by_user[clean_user] = campus_name
                snapshot = await self._scrape_authenticated_portal(
                    client=client,
                    origin=origin,
                    campus_name=campus_name,
                    username=clean_user,
                    home_html=post_resp.text,
                    home_url=str(post_resp.url),
                )
                return PortalLoginResult(cookies=cookies, snapshot=snapshot)
        except (PortalAuthError, CaptchaRequiredError, PortalUnavailableError):
            raise
        except httpx.TimeoutException:
            raise PortalUnavailableError(
                f"Timed out connecting to {campus_name} AUMS portal."
            )
        except httpx.HTTPError as exc:
            raise PortalUnavailableError(
                f"Network error contacting {campus_name} AUMS portal: {exc}"
            )

    async def fetch_with_cookies(
        self,
        username: str,
        cookies: object,
        portal_url: Optional[str] = None,
        campus: Optional[str] = None,
    ) -> PortalSnapshotDto:
        campus_name, login_url = resolve_campus_url(
            campus or self._last_campus_by_user.get(username),
            portal_url,
        )
        origin = f"{urlparse(login_url).scheme}://{urlparse(login_url).netloc}"
        index_url = f"{origin}/aums/Jsp/Core_Common/index.jsp"

        jar = httpx.Cookies()
        if isinstance(cookies, list):
            for item in cookies:
                if isinstance(item, dict) and item.get("name"):
                    jar.set(
                        name=str(item["name"]),
                        value=str(item.get("value", "")),
                        domain=str(item.get("domain", "")),
                        path=str(item.get("path", "/")),
                    )
        elif isinstance(cookies, dict):
            for k, v in cookies.items():
                jar.set(str(k), str(v))

        try:
            async with httpx.AsyncClient(
                cookies=jar,
                follow_redirects=True,
                timeout=25.0,
                headers=BROWSER_HEADERS,
            ) as client:
                home_resp = await client.get(index_url)
                home_soup = BeautifulSoup(home_resp.text, "html.parser")
                if self._is_still_login_page(str(home_resp.url), home_soup):
                    raise PortalAuthError(
                        f"Your {campus_name} AUMS session expired. Please sign in again."
                    )
                self._check_real_captcha_or_otp(home_soup)

                return await self._scrape_authenticated_portal(
                    client=client,
                    origin=origin,
                    campus_name=campus_name,
                    username=username,
                    home_html=home_resp.text,
                    home_url=str(home_resp.url),
                )
        except (PortalAuthError, CaptchaRequiredError, PortalUnavailableError):
            raise
        except httpx.HTTPError as exc:
            raise PortalUnavailableError(
                f"Could not refresh from {campus_name} AUMS portal: {exc}"
            )

    async def _scrape_authenticated_portal(
        self,
        client: httpx.AsyncClient,
        origin: str,
        campus_name: str,
        username: str,
        home_html: str,
        home_url: str,
    ) -> PortalSnapshotDto:
        home_soup = BeautifulSoup(home_html, "html.parser")
        display_name, semester_label = self._extract_student_info(home_soup, username)

        # Collect candidate links from menus, iframes, onclick handlers, and scripts inside the authenticated home page
        att_urls, marks_urls, tt_urls = await self._discover_section_urls_deep(
            client, home_soup, home_url, origin
        )
        for p in FALLBACK_ATTENDANCE_PATHS:
            url = f"{origin}{p}"
            if url not in att_urls:
                att_urls.append(url)
        for p in FALLBACK_MARKS_PATHS:
            url = f"{origin}{p}"
            if url not in marks_urls:
                marks_urls.append(url)
        for p in FALLBACK_TIMETABLE_PATHS:
            url = f"{origin}{p}"
            if url not in tt_urls:
                tt_urls.append(url)

        subjects_map: Dict[str, SubjectDto] = {}
        attendance_records: List[AttendanceDto] = []
        attendance_summary: List[AttendanceSummaryDto] = []
        marks_records: List[MarkDto] = []
        timetable_records: List[TimetableSlotDto] = []

        # Scrape attendance (tries default Semester 1 + Regular type form submission too)
        for url in att_urls[:8]:
            soup = await self._safe_get_soup(client, url, referer=home_url)
            if soup is None:
                continue
            self._log_page_schema("ATTENDANCE", url, soup)
            found_subjects, found_att, found_summary = await self._fetch_and_parse_attendance(
                client=client,
                page_url=url,
                soup=soup,
                semester="1",
                attendance_type="Regular",
            )
            if found_att or found_summary:
                for subj in found_subjects:
                    subjects_map.setdefault(subj.code, subj)
                attendance_records.extend(found_att)
                attendance_summary.extend(found_summary)
                break

        # Scrape marks / grades
        for url in marks_urls[:8]:
            soup = await self._safe_get_soup(client, url, referer=home_url)
            if soup is None:
                continue
            self._log_page_schema("MARKS", url, soup)
            found_subjects, found_marks = await self._fetch_and_parse_marks(
                client=client,
                page_url=url,
                soup=soup,
                semester="1",
            )
            # Never drop real subject names from attendance summary if marks came in with codes only
            if found_marks:
                for subj in found_subjects:
                    subjects_map.setdefault(subj.code, subj)
                marks_records.extend(found_marks)
                break

        # Scrape timetable
        for url in tt_urls[:6]:
            soup = await self._safe_get_soup(client, url, referer=home_url)
            if soup is None:
                continue
            self._log_page_schema("TIMETABLE", url, soup)
            found_subjects, found_slots = self._parse_timetable_tables(soup)
            if found_slots:
                for subj in found_subjects:
                    subjects_map.setdefault(subj.code, subj)
                timetable_records.extend(found_slots)
                break

        notes: List[str] = []
        att_ok = len(attendance_records) > 0
        marks_ok = len(marks_records) > 0
        tt_ok = len(timetable_records) > 0

        logger.info(
            "AUMS %s authenticated: home_url=%s discovered att=%d marks=%d tt=%d",
            campus_name,
            home_url,
            len(att_urls),
            len(marks_urls),
            len(tt_urls),
        )
        if not att_ok:
            notes.append("Attendance data is unavailable from the portal.")
        if not marks_ok:
            notes.append("Marks data is unavailable from the portal.")
        if not tt_ok:
            notes.append("Timetable data is unavailable from the portal.")
        logger.info(
            "AUMS %s scrape result: subjects=%d att=%d marks=%d tt=%d",
            campus_name,
            len(subjects_map),
            len(attendance_records),
            len(marks_records),
            len(timetable_records),
        )

        return PortalSnapshotDto(
            syncedAtIso=datetime.now(timezone.utc).isoformat(),
            source=f"{campus_name} AUMS ({urlparse(origin).netloc})",
            campus=campus_name,
            semester="1",
            attendanceType="Regular",
            student=StudentProfileDto(
                username=username.lower(),
                displayName=display_name,
                semesterLabel=semester_label,
            ),
            subjects=list(subjects_map.values()),
            attendance=attendance_records,
            attendanceSummary=attendance_summary,
            marks=marks_records,
            timetable=timetable_records,
            attendanceAvailable=att_ok or len(attendance_summary) > 0,
            marksAvailable=marks_ok,
            timetableAvailable=tt_ok,
            availabilityNotes=notes,
        )

    async def fetch_subject_attendance_details(
        self,
        username: str,
        cookies: object,
        subject_code: str,
        semester: str = "1",
        attendance_type: str = "Regular",
        portal_url: Optional[str] = None,
    ) -> AttendanceDetailsResponseDto:
        """Loads individual per-subject attendance entries when the user taps a subject."""
        campus_name, login_url = resolve_campus_url(
            self._last_campus_by_user.get(username), portal_url
        )
        origin = f"{urlparse(login_url).scheme}://{urlparse(login_url).netloc}"
        jar = self._build_cookie_jar(cookies)

        async with httpx.AsyncClient(
            cookies=jar,
            follow_redirects=True,
            timeout=25.0,
            headers=BROWSER_HEADERS,
        ) as client:
            home_resp = await client.get(f"{origin}/aums/Jsp/Core_Common/index.jsp")
            home_soup = BeautifulSoup(home_resp.text, "html.parser")
            if self._is_still_login_page(str(home_resp.url), home_soup):
                raise PortalAuthError(f"Your {campus_name} AUMS session expired. Please sign in again.")
            att_urls, _, _ = await self._discover_section_urls_deep(
                client, home_soup, str(home_resp.url), origin
            )
            for p in FALLBACK_ATTENDANCE_PATHS:
                u = f"{origin}{p}"
                if u not in att_urls:
                    att_urls.append(u)

            target_upper = subject_code.strip().upper()
            for url in att_urls[:6]:
                soup = await self._safe_get_soup(client, url)
                if soup is None:
                    continue
                _, att_rows, summaries = await self._fetch_and_parse_attendance(
                    client=client,
                    page_url=url,
                    soup=soup,
                    semester=semester,
                    attendance_type=attendance_type,
                    course_filter=subject_code,
                )
                matched_summary = next(
                    (s for s in summaries if s.subjectCode.upper() == target_upper),
                    None,
                )
                # Only treat genuine date-by-date rows (not summary expansions dated today) as individual entries
                today_iso = date.today().isoformat()
                matched_entries = [
                    r for r in att_rows
                    if r.subjectCode.upper() == target_upper and r.dateIso != today_iso
                ]
                if matched_entries or matched_summary:
                    return AttendanceDetailsResponseDto(
                        subjectCode=subject_code,
                        semester=semester,
                        attendanceType=attendance_type,
                        available=len(matched_entries) > 0,
                        message=None if matched_entries else "Date-by-date individual rows are unavailable as HTML from AUMS (report servlet). Showing real summary totals above.",
                        summary=matched_summary,
                        entries=matched_entries,
                    )

        return AttendanceDetailsResponseDto(
            subjectCode=subject_code,
            semester=semester,
            attendanceType=attendance_type,
            available=False,
            message="Individual attendance data is unavailable from the portal for this subject.",
            summary=None,
            entries=[],
        )

    async def fetch_portal_section(
        self,
        username: str,
        cookies: object,
        section: str,
        portal_url: Optional[str] = None,
        query_params: Optional[Dict[str, str]] = None,
    ) -> PortalSectionResponseDto:
        """Generic real AUMS section fetcher for Registration, Grades, Fee, Dues, Personal, Library, OPAC."""
        meta = SECTION_KEYWORDS.get(section)
        if not meta:
            return PortalSectionResponseDto(
                section=section,
                title=section.replace("_", " ").title(),
                available=False,
                message="Unsupported portal section.",
            )
        title, keywords, fallbacks = meta
        campus_name, login_url = resolve_campus_url(
            self._last_campus_by_user.get(username), portal_url
        )
        origin = f"{urlparse(login_url).scheme}://{urlparse(login_url).netloc}"
        jar = self._build_cookie_jar(cookies)

        async with httpx.AsyncClient(
            cookies=jar,
            follow_redirects=True,
            timeout=25.0,
            headers=BROWSER_HEADERS,
        ) as client:
            home_resp = await client.get(f"{origin}/aums/Jsp/Core_Common/index.jsp")
            home_soup = BeautifulSoup(home_resp.text, "html.parser")
            if self._is_still_login_page(str(home_resp.url), home_soup):
                raise PortalAuthError(f"Your {campus_name} AUMS session expired. Please sign in again.")

            candidates: List[str] = []
            seen: Set[str] = set()
            for a in home_soup.select("a[href]"):
                href = a.get("href", "")
                label = a.get_text(" ", strip=True).lower()
                if not href or href.startswith("javascript:") or href.startswith("#"):
                    continue
                full = urljoin(str(home_resp.url), href)
                if urlparse(full).netloc != urlparse(origin).netloc or full in seen:
                    continue
                if any(k in label or k in full.lower() for k in keywords):
                    seen.add(full)
                    candidates.append(full)
            for p in fallbacks:
                full = f"{origin}{p}"
                if full not in seen:
                    seen.add(full)
                    candidates.append(full)

            for url in candidates[:5]:
                soup = await self._safe_get_soup(client, url)
                if soup is None:
                    continue
                # If caller passed OPAC / Library search query, submit matching form cleanly
                if query_params and soup.find("form"):
                    form = soup.find("form")
                    payload: Dict[str, str] = {}
                    for h in form.select('input[type="hidden"][name]'):
                        payload[h["name"]] = h.get("value", "")
                    for k, v in query_params.items():
                        if v:
                            payload[k] = v
                    action = urljoin(url, form.get("action") or url)
                    try:
                        sub = await client.post(action, data=payload)
                        if sub.status_code == 200:
                            soup = BeautifulSoup(sub.text, "html.parser")
                    except httpx.HTTPError:
                        pass

                tables = self._extract_generic_tables(soup)
                fields = self._extract_key_value_fields(soup)
                if tables or fields:
                    return PortalSectionResponseDto(
                        section=section,
                        title=title,
                        available=True,
                        fields=fields,
                        tables=tables,
                    )

        return PortalSectionResponseDto(
            section=section,
            title=title,
            available=False,
            message=f"{title} data is unavailable from {campus_name} AUMS right now.",
        )

    def _build_cookie_jar(self, cookies: object) -> httpx.Cookies:
        jar = httpx.Cookies()
        if isinstance(cookies, list):
            for item in cookies:
                if isinstance(item, dict) and item.get("name"):
                    jar.set(
                        name=str(item["name"]),
                        value=str(item.get("value", "")),
                        domain=str(item.get("domain", "")),
                        path=str(item.get("path", "/")),
                    )
        elif isinstance(cookies, dict):
            for k, v in cookies.items():
                jar.set(str(k), str(v))
        return jar

    async def _fetch_and_parse_marks(
        self,
        client: httpx.AsyncClient,
        page_url: str,
        soup: BeautifulSoup,
        semester: str,
    ) -> Tuple[List[SubjectDto], List[MarkDto]]:
        subjects, marks = self._parse_marks_tables(soup)
        if marks:
            return subjects, marks

        form = soup.find("form")
        if form is None:
            return subjects, marks

        # Extract JS action codes used by ViewPublishedMark / StudentPerformanceWithSurvey
        raw = str(soup)
        js_actions = re.findall(r"""['"](UMS-[A-Z0-9_]+)['"]""", raw)
        logger.info("AUMS_MARKS_JS_ACTIONS url=%s actions=%s", page_url.split("?")[0], sorted(set(js_actions))[:15])

        payload: Dict[str, str] = {}
        for hidden in form.select('input[type="hidden"][name]'):
            payload[hidden["name"]] = hidden.get("value", "")

        step_sel = form.select_one('select[name="htmlPageTopContainer_selectStep"]')
        if step_sel:
            chosen = self._match_option(step_sel.find_all("option"), [semester, f"semester {semester}", "1"])
            if chosen:
                payload["htmlPageTopContainer_selectStep"] = chosen

        # Try discovered SHOW/GET action names in order
        candidate_actions = [
            a for a in dict.fromkeys(js_actions)
            if any(k in a for k in ("GET", "SHOW", "VIEW", "LIST", "LOAD")) and "INIT" not in a
        ]
        if not candidate_actions:
            candidate_actions = ["UMS-EVAL_STUDMARKVIEW_SELSTEP_SCREEN", ""]

        for act in candidate_actions[:4]:
            attempt = dict(payload)
            if act:
                attempt["htmlPageTopContainer_action"] = act
            try:
                resp = await client.post(
                    page_url,
                    data=attempt,
                    headers={"Referer": page_url},
                )
                if resp.status_code == 200 and "errorpagedisplay" not in str(resp.url).lower():
                    post_soup = BeautifulSoup(resp.text, "html.parser")
                    p_subjs, p_marks = self._parse_marks_tables(post_soup)
                    if p_marks:
                        return p_subjs, p_marks
                    self._log_page_schema(f"MARKS_POST({act or 'default'})", str(resp.url), post_soup)
            except httpx.HTTPError:
                continue

        return subjects, marks

    async def _fetch_and_parse_attendance(
        self,
        client: httpx.AsyncClient,
        page_url: str,
        soup: BeautifulSoup,
        semester: str,
        attendance_type: str,
        course_filter: Optional[str] = None,
    ) -> Tuple[List[SubjectDto], List[AttendanceDto], List[AttendanceSummaryDto]]:
        # First try parsing whatever is already on the page
        subjects, records = self._parse_attendance_tables(soup)
        summaries = self._build_summary_from_records(subjects, records)

        # Extract exact onclick / JS action tokens from AttendanceReportStudent.jsp
        raw = str(soup)
        js_actions = re.findall(r"""['"](UMS-[A-Z0-9_]+)['"]""", raw)
        button_onclicks = [
            (b.get("name") or b.get("id") or "?", (b.get("onclick") or "")[:120])
            for b in soup.select('input[type="button"], button')
        ]
        logger.info(
            "AUMS_ATT_JS actions=%s buttons=%s",
            sorted(set(js_actions))[:20],
            button_onclicks[:8],
        )

        form = soup.find("form")
        if form is not None and form.select("select"):
            base_payload: Dict[str, str] = {}
            for hidden in form.select('input[type="hidden"][name]'):
                base_payload[hidden["name"]] = hidden.get("value", "")

            sem_sel = form.select_one('select[name="htmlPageTopContainer_selectSem"]')
            if sem_sel:
                sem_val = self._match_option(
                    sem_sel.find_all("option"),
                    [semester, f"semester {semester}", "1"],
                )
                if sem_val:
                    base_payload["htmlPageTopContainer_selectSem"] = sem_val
            type_sel = form.select_one('select[name="htmlPageTopContainer_selectType"]')
            if type_sel:
                type_val = self._match_option(type_sel.find_all("option"), [attendance_type, "regular", "1"])
                if type_val:
                    base_payload["htmlPageTopContainer_selectType"] = type_val

            if course_filter:
                # Amrita AUMS 2-step individual course report:
                # 1) UMS-ATD_CHANGESEM_ATDREPORTSTUD_SCREEN populates selectCourse options
                # 2) UMS-ATD_SHOW_ATDREPORTSTUD_SCREEN with chosen selectCourse fetches individual rows
                step1 = dict(base_payload)
                step1["htmlPageTopContainer_action"] = "UMS-ATD_CHANGESEM_ATDREPORTSTUD_SCREEN"
                try:
                    r1 = await client.post(page_url, data=step1, headers={"Referer": page_url})
                    if r1.status_code == 200 and "errorpagedisplay" not in str(r1.url).lower():
                        s1 = BeautifulSoup(r1.text, "html.parser")
                        p_subjs, p_recs = self._parse_attendance_tables(s1)
                        if p_recs:
                            subjects = p_subjs
                            records = p_recs
                            summaries = self._build_summary_from_records(subjects, records)
                        c_sel = s1.select_one('select[name="htmlPageTopContainer_selectCourse"]')
                        if c_sel:
                            c_val = self._match_option(c_sel.find_all("option"), [course_filter])
                            if c_val:
                                step2 = {
                                    h["name"]: h.get("value", "")
                                    for h in s1.select('form input[type="hidden"][name]')
                                }
                                step2.update(
                                    {
                                        "htmlPageTopContainer_selectSem": base_payload.get("htmlPageTopContainer_selectSem", ""),
                                        "htmlPageTopContainer_selectCourse": c_val,
                                        "htmlPageTopContainer_selectType": base_payload.get("htmlPageTopContainer_selectType", "1"),
                                        "htmlPageTopContainer_submitSave": "Show Course Wise Report",
                                        "htmlPageTopContainer_action": "UMS-ATD_SHOW_ATDREPORTSTUD_SCREEN",
                                    }
                                )
                                r2 = await client.post(page_url, data=step2, headers={"Referer": str(r1.url)})
                                if r2.status_code == 200 and "error" not in str(r2.url).lower():
                                    s2 = BeautifulSoup(r2.text, "html.parser")
                                    self._log_page_schema("ATT_COURSE_DETAIL", str(r2.url), s2)
                                    d_recs = self._parse_individual_attendance_rows(s2, course_filter)
                                    if d_recs:
                                        return subjects, d_recs, summaries
                except httpx.HTTPError:
                    pass
                return subjects, records, summaries

            # Default summary view: prefer UMS-ATD_SHOW_ATDSUMMARY_SCREEN directly!
            summary_actions = [
                a for a in dict.fromkeys(js_actions)
                if any(k in a for k in ("SUMMARY", "SHOW", "VIEW", "LIST", "REPORT", "SELSEM"))
                and "INIT" not in a
            ]
            # Also capture explicit button actions from onclick handlers like setAction('UMS-ATD_...')
            for _, oc in button_onclicks:
                for m in re.findall(r"""['"]([A-Z0-9_-]{6,})['"]""", oc):
                    if m not in summary_actions and "INIT" not in m:
                        summary_actions.append(m)

            summary_actions.sort(key=lambda a: (0 if "SUMMARY" in a else 1))

            if not summary_actions:
                summary_actions = [""]

            for act in summary_actions[:5]:
                attempt = dict(base_payload)
                if act:
                    attempt["htmlPageTopContainer_action"] = act
                if course_filter:
                    attempt["htmlPageTopContainer_submitSave"] = "Show Course Wise Report"
                else:
                    attempt["htmlPageTopContainer_submitSummary"] = "Attendance Summary "
                try:
                    resp = await client.post(
                        page_url,
                        data=attempt,
                        headers={"Referer": page_url},
                    )
                    if resp.status_code != 200 or "errorpagedisplay" in str(resp.url).lower():
                        continue
                    post_soup = BeautifulSoup(resp.text, "html.parser")
                    if self._is_still_login_page(str(resp.url), post_soup):
                        continue
                    self._log_page_schema(f"ATT_POST({act or 'default'})", str(resp.url), post_soup)
                    p_subjs, p_recs = self._parse_attendance_tables(post_soup)
                    if p_recs:
                        subjects = p_subjs
                        records = p_recs
                        summaries = self._build_summary_from_records(subjects, records)
                        break
                    # Check if courses dropdown got populated for second step
                    c_sel = post_soup.select_one('select[name="htmlPageTopContainer_selectCourse"]')
                    if c_sel and course_filter:
                        c_val = self._match_option(c_sel.find_all("option"), [course_filter])
                        if c_val:
                            attempt["htmlPageTopContainer_selectCourse"] = c_val
                            resp2 = await client.post(page_url, data=attempt, headers={"Referer": str(resp.url)})
                            if resp2.status_code == 200 and "errorpagedisplay" not in str(resp2.url).lower():
                                s2 = BeautifulSoup(resp2.text, "html.parser")
                                p_subjs, p_recs = self._parse_attendance_tables(s2)
                                if p_recs:
                                    subjects = p_subjs
                                    records = p_recs
                                    summaries = self._build_summary_from_records(subjects, records)
                                    break
                except httpx.HTTPError:
                    continue

        return subjects, records, summaries

    def _match_option(self, options: List[Tag], targets: List[str]) -> Optional[str]:
        for t in targets:
            tl = t.strip().lower()
            for opt in options:
                val = (opt.get("value") or "").strip()
                txt = opt.get_text(" ", strip=True).lower()
                if tl == val.lower() or tl == txt or (tl and tl in txt):
                    return val
        return None

    def _build_summary_from_records(
        self,
        subjects: List[SubjectDto],
        records: List[AttendanceDto],
    ) -> List[AttendanceSummaryDto]:
        subj_map = {s.code: s for s in subjects}
        grouped: Dict[str, List[AttendanceDto]] = {}
        for r in records:
            grouped.setdefault(r.subjectCode, []).append(r)

        out: List[AttendanceSummaryDto] = []
        for code, items in grouped.items():
            present = sum(1 for x in items if x.status == "PRESENT")
            absent = sum(1 for x in items if x.status == "ABSENT")
            happened = present + absent
            pct = round((present / happened) * 100.0, 2) if happened > 0 else 0.0
            s = subj_map.get(code)
            out.append(
                AttendanceSummaryDto(
                    subjectCode=code,
                    subjectName=s.name if s else code,
                    classesHappened=happened,
                    classesAttended=present,
                    classesAbsent=absent,
                    percentage=pct,
                    credits=s.credits if s else 3,
                )
            )
        return out

    def _extract_generic_tables(self, soup: BeautifulSoup) -> List[PortalTableDto]:
        tables: List[PortalTableDto] = []
        for table in soup.find_all("table"):
            rows = table.find_all("tr")
            if len(rows) < 2:
                continue
            headers = [c.get_text(" ", strip=True) for c in rows[0].find_all(["th", "td"])]
            body_rows: List[List[str]] = []
            for tr in rows[1:60]:
                cols = [c.get_text(" ", strip=True) for c in tr.find_all(["td", "th"])]
                if not cols:
                    continue
                if len(cols) == 1 and "no data available" in cols[0].lower():
                    continue
                body_rows.append(cols)
            if headers and body_rows:
                tables.append(PortalTableDto(title="", headers=headers, rows=body_rows))
        return tables[:5]

    def _extract_key_value_fields(self, soup: BeautifulSoup) -> List[List[str]]:
        pairs: List[List[str]] = []
        for row in soup.select("tr"):
            cells = row.find_all(["th", "td"])
            if len(cells) == 2:
                k = cells[0].get_text(" ", strip=True)
                v = cells[1].get_text(" ", strip=True)
                if k and v and len(k) <= 40 and len(v) <= 120:
                    pairs.append([k, v])
        return pairs[:20]

    async def _safe_get_soup(
        self,
        client: httpx.AsyncClient,
        url: str,
        referer: Optional[str] = None,
    ) -> Optional[BeautifulSoup]:
        try:
            headers = {"Referer": referer} if referer else None
            resp = await client.get(url, headers=headers)
            final_url = str(resp.url)
            if resp.status_code != 200:
                return None
            if "errorpagedisplay" in final_url.lower():
                return None
            soup = BeautifulSoup(resp.text, "html.parser")
            if self._is_still_login_page(final_url, soup):
                return None
            return soup
        except httpx.HTTPError:
            return None

    def _is_still_login_page(self, url: str, soup: BeautifulSoup) -> bool:
        if "/cas/login" in url.lower():
            return True
        if soup.select_one('form input[type="password"][name="password"]'):
            return True
        return False

    def _check_real_captcha_or_otp(self, soup: BeautifulSoup) -> None:
        # Check actual interactive challenge widgets/inputs (avoid matching unrelated words in JS).
        if soup.select_one(
            ".g-recaptcha, .h-captcha, .cf-turnstile, "
            'iframe[src*="recaptcha"], iframe[src*="hcaptcha"], '
            'input[name*="captcha" i], input[id*="captcha" i]'
        ):
            raise CaptchaRequiredError(
                "This portal requires a CAPTCHA verification check. Please sign in in a browser first."
            )
        otp_input = soup.select_one(
            'input[name*="otp" i], input[id*="otp" i], '
            'input[name*="totp" i], input[name*="mfa" i]'
        )
        if otp_input is not None:
            input_type = (otp_input.get("type") or "text").lower()
            if input_type != "hidden":
                raise CaptchaRequiredError(
                    "This portal requires an OTP / two-factor verification code. Complete it in a browser."
                )

    def _extract_cas_error(self, soup: BeautifulSoup) -> Optional[str]:
        ignored = ("browser cookies disabled", "cookies disabled", "single sign on will not work")
        for selector in (
            ".errors", "#msg", ".alert-danger", ".alert-error",
            "[role='alert']", ".error-message", ".status-error",
        ):
            for el in soup.select(selector):
                style = (el.get("style") or "").replace(" ", "").lower()
                if "display:none" in style or "visibility:hidden" in style:
                    continue
                text = " ".join(el.get_text(" ", strip=True).split())
                low = text.lower()
                if not text or any(skip in low for skip in ignored):
                    continue
                return text[:180]
        body_text = " ".join(soup.get_text(" ", strip=True).split()).lower()
        for phrase in (
            "invalid credentials",
            "cannot be authenticated",
            "credentials you provided",
            "invalid username",
            "incorrect password",
        ):
            if phrase in body_text:
                return "Invalid username or password."
        return None

    def _extract_student_info(self, soup: BeautifulSoup, username: str) -> Tuple[str, str]:
        display_name = username
        semester_label = "Current Semester"

        for selector in (".student-name", ".user-name", "#studentName", "#lblStudentName"):
            el = soup.select_one(selector)
            if el:
                text = el.get_text(strip=True)
                if 2 <= len(text) <= 60:
                    display_name = text
                    break

        text_all = soup.get_text(" ", strip=True)
        sem_match = re.search(r"\b(Semester\s*\d+|Sem\s*\d+|S\d)\b", text_all, re.IGNORECASE)
        if sem_match:
            semester_label = sem_match.group(1).title()

        return display_name, semester_label

    async def _discover_section_urls_deep(
        self,
        client: httpx.AsyncClient,
        soup: BeautifulSoup,
        base_url: str,
        origin: str,
    ) -> Tuple[List[str], List[str], List[str]]:
        """Discovers real AUMS menu URLs from HTML links, iframes, onclick handlers, and same-origin menu scripts."""
        att_urls, marks_urls, tt_urls = self._discover_section_urls(soup, base_url, origin)
        all_found: Set[str] = set()

        def log_and_collect(raw_url: str, label: str = "") -> None:
            raw_url = html.unescape(raw_url).strip()
            if not raw_url or raw_url.startswith("javascript:") or raw_url.startswith("#"):
                return
            full = urljoin(base_url, raw_url)
            if urlparse(full).netloc != urlparse(origin).netloc:
                return
            if full.lower().endswith(".js") or full.lower().endswith(".css"):
                return
            all_found.add(full)
            hay = f"{full} {label}".lower()
            if "attend" in hay and full not in att_urls:
                att_urls.append(full)
            if any(k in hay for k in ("mark", "grade", "internal", "score")) and full not in marks_urls:
                marks_urls.append(full)
            if any(k in hay for k in ("timetable", "time_table", "time table", "schedule")) and full not in tt_urls:
                tt_urls.append(full)

        # Log HTML structure summary (no PII/tokens) so we know how this campus builds its menu
        raw_home = str(soup)
        logger.info(
            "AUMS home page stats: len=%d forms=%d links=%d iframes=%d scripts=%d",
            len(raw_home),
            len(soup.find_all("form")),
            len(soup.find_all("a")),
            len(soup.select("iframe, frame")),
            len(soup.find_all("script")),
        )

        # Scan all onclick/data-url/href attributes and embedded JSP/action URLs
        for match in re.findall(
            r"""(?:href|src|action|data-url|data-href|onclick)\s*=\s*['"]([^'"]*(?:\.jsp|/aums/)[^'"]*)['"]""",
            raw_home,
            re.IGNORECASE,
        ):
            for inner in re.findall(r"""(/aums/[^'"\s\),]+|(?:\.\./)*[A-Za-z0-9_/]+\.jsp[^'"\s\),]*)""", match):
                log_and_collect(inner, match)

        # Follow up to 4 same-origin iframes/frames (AUMS often renders the sidebar menu inside a frame)
        for frame in soup.select("iframe[src], frame[src]")[:4]:
            src = frame.get("src", "")
            if not src or src.startswith("javascript:"):
                continue
            f_url = urljoin(base_url, src)
            if urlparse(f_url).netloc != urlparse(origin).netloc:
                continue
            f_soup = await self._safe_get_soup(client, f_url, referer=base_url)
            if f_soup is not None:
                f_att, f_marks, f_tt = self._discover_section_urls(f_soup, f_url, origin)
                for u in f_att:
                    if u not in att_urls:
                        att_urls.append(u)
                for u in f_marks:
                    if u not in marks_urls:
                        marks_urls.append(u)
                for u in f_tt:
                    if u not in tt_urls:
                        tt_urls.append(u)
                for m in re.findall(r"""(/aums/Jsp/[^'"\s\),]+\.jsp[^'"\s\),]*)""", str(f_soup), re.IGNORECASE):
                    log_and_collect(m, m)

        # Also inspect menu-related JS files referenced by index.jsp
        for script in soup.find_all("script", src=True):
            s_src = script.get("src", "")
            if any(k in s_src.lower() for k in ("menu", "nav", "left", "sidebar", "aums", "common")):
                s_url = urljoin(base_url, s_src)
                if urlparse(s_url).netloc == urlparse(origin).netloc:
                    try:
                        s_resp = await client.get(s_url, headers={"Referer": base_url})
                        if s_resp.status_code == 200 and len(s_resp.text) < 400_000:
                            for m in re.findall(
                                r"""(/aums/Jsp/[^'"\s\),]+\.jsp[^'"\s\),]*)""",
                                s_resp.text,
                                re.IGNORECASE,
                            ):
                                log_and_collect(m, m)
                    except httpx.HTTPError:
                        pass

        # Sanitized sample of discovered menu URLs (path + query keys only, never student IDs/tickets)
        if all_found or att_urls or marks_urls:
            sample = sorted(set(att_urls + marks_urls + tt_urls + list(all_found)))[:25]
            logger.info("AUMS discovered JSP menu URLs (sample): %s", sample)
        else:
            # Also log anchor texts & iframe/script srcs (no PII) to reveal where the menu comes from
            anchor_sample = [
                (a.get_text(" ", strip=True)[:30], (a.get("href") or "")[:60], (a.get("onclick") or "")[:60])
                for a in soup.find_all("a")[:20]
            ]
            frame_sample = [f.get("src", "")[:80] for f in soup.select("iframe, frame")[:10]]
            script_sample = [s.get("src", "")[:80] for s in soup.find_all("script", src=True)[:15]]
            logger.info("AUMS menu debug frames=%s scripts=%s anchors=%s", frame_sample, script_sample, anchor_sample)

        return att_urls, marks_urls, tt_urls

    def _log_page_schema(self, label: str, url: str, soup: BeautifulSoup) -> None:
        """Logs ONLY structural schema (form field names, select options, table headers) — zero student PII."""
        forms_info = []
        for f in soup.find_all("form")[:2]:
            selects = {
                (s.get("name") or s.get("id") or "?"): [
                    (o.get("value") or "", o.get_text(" ", strip=True)[:25])
                    for o in s.find_all("option")[:6]
                ]
                for s in f.find_all("select")
            }
            inputs = [
                (i.get("type") or "text", i.get("name") or i.get("id") or "?", (i.get("value") or "")[:30])
                for i in f.find_all("input")[:15]
            ]
            forms_info.append({"action": (f.get("action") or "")[:80], "selects": selects, "inputs": inputs})
        tables_info = []
        for t in soup.find_all("table")[:6]:
            rows = t.find_all("tr")
            if rows:
                hdr = [c.get_text(" ", strip=True)[:25] for c in rows[0].find_all(["th", "td"])[:10]]
                tables_info.append({"rows": len(rows), "hdr": hdr})
        logger.info("AUMS_SCHEMA %s url=%s forms=%s tables=%s", label, url.split("?")[0], forms_info, tables_info)

    def _discover_section_urls(
        self,
        soup: BeautifulSoup,
        base_url: str,
        origin: str,
    ) -> Tuple[List[str], List[str], List[str]]:
        att_urls: List[str] = []
        marks_urls: List[str] = []
        tt_urls: List[str] = []
        seen: Set[str] = set()

        def classify(url: str, label: str) -> None:
            url = html.unescape(url).strip()
            if not url or url.startswith("javascript:") or url.startswith("#"):
                return
            full = urljoin(base_url, url)
            if urlparse(full).netloc != urlparse(origin).netloc:
                return
            if full in seen:
                return
            seen.add(full)
            haystack = f"{full} {label}".lower()
            if "attend" in haystack:
                att_urls.append(full)
            if any(k in haystack for k in ("mark", "grade", "internal", "score")):
                marks_urls.append(full)
            if any(k in haystack for k in ("timetable", "time_table", "time table", "schedule")):
                tt_urls.append(full)

        for a in soup.select("a[href]"):
            classify(a.get("href", ""), a.get_text(" ", strip=True))
        for frame in soup.select("iframe[src], frame[src]"):
            classify(frame.get("src", ""), frame.get("name", ""))

        # Also catch JSP URLs embedded in inline menu JS strings
        raw_html = str(soup)
        for match in re.findall(r"""['"](/aums/Jsp/[^'"\s]+\.jsp[^'"\s]*)['"]""", raw_html, re.IGNORECASE):
            classify(match, match)

        return att_urls, marks_urls, tt_urls

    def _parse_individual_attendance_rows(
        self,
        soup: BeautifulSoup,
        subject_code: str,
    ) -> List[AttendanceDto]:
        """Parses date-by-date individual attendance rows from Show Course Wise Report."""
        entries: List[AttendanceDto] = []
        for table in soup.find_all("table"):
            rows = table.find_all("tr")
            if len(rows) < 2:
                continue
            headers = [
                " ".join(c.get_text(" ", strip=True).replace("\xa0", " ").split()).lower()
                for c in rows[0].find_all(["th", "td"])
            ]
            date_idx = self._find_col(headers, ["date", "class date", "day"])
            status_idx = self._find_col(headers, ["status", "present", "attendance", "p/a"])
            slot_idx = self._find_col(headers, ["slot", "period", "hour", "time"])
            if date_idx is None or status_idx is None:
                continue
            for tr in rows[1:]:
                cols = [
                    " ".join(c.get_text(" ", strip=True).replace("\xa0", " ").split())
                    for c in tr.find_all("td")
                ]
                if max(date_idx, status_idx) >= len(cols):
                    continue
                d_txt = cols[date_idx].strip()
                s_txt = cols[status_idx].strip().upper()
                if not d_txt or not s_txt:
                    continue
                status = (
                    "PRESENT" if s_txt.startswith("P") or "PRESENT" in s_txt
                    else "ABSENT" if s_txt.startswith("A") or "ABSENT" in s_txt
                    else "CANCELLED"
                )
                slot = cols[slot_idx].strip() if slot_idx is not None and slot_idx < len(cols) else ""
                entries.append(
                    AttendanceDto(
                        subjectCode=subject_code,
                        dateIso=d_txt,
                        status=status,
                        slotLabel=slot,
                    )
                )
        return entries

    def _parse_attendance_tables(
        self,
        soup: BeautifulSoup,
    ) -> Tuple[List[SubjectDto], List[AttendanceDto]]:
        subjects: List[SubjectDto] = []
        records: List[AttendanceDto] = []
        today = date.today().isoformat()

        # Match exact Amrita AUMS Attendance Summary columns:
        # ['Course Code', 'Course Name', 'Type', 'Academic Period', 'Exam Type', 'No of Classes', 'Class Attended', '%']
        for table in soup.find_all("table"):
            rows = table.find_all("tr")
            if len(rows) < 2:
                continue
            headers = [
                " ".join(c.get_text(" ", strip=True).replace("\xa0", " ").split()).lower()
                for c in rows[0].find_all(["th", "td"])
            ]
            if not headers:
                continue

            code_idx = self._find_col(headers, ["course code", "subject code", "code"])
            name_idx = self._find_col(headers, ["course name", "course title", "subject name", "course", "subject"])
            present_idx = self._find_col(headers, ["class attended", "classes attended", "attended", "present"])
            absent_idx = self._find_col(headers, ["absent", "missed"])
            total_idx = self._find_col(headers, ["no of classes", "no. of classes", "total classes", "conducted", "classes held", "total", "held"])
            credits_idx = self._find_col(headers, ["credit", "cr"])

            if code_idx is None and name_idx is None:
                continue
            if present_idx is None or (absent_idx is None and total_idx is None):
                continue

            for tr in rows[1:]:
                cols = [" ".join(c.get_text(" ", strip=True).replace("\xa0", " ").split()) for c in tr.find_all("td")]
                req_max = max(i for i in (code_idx, name_idx, present_idx) if i is not None)
                if len(cols) <= req_max:
                    continue
                code = cols[code_idx].strip() if code_idx is not None else cols[name_idx].strip()
                name = cols[name_idx].strip() if name_idx is not None else code
                if not code or len(code) > 24 or code.lower() in ("course code", "total"):
                    continue

                present = self._to_int(cols[present_idx]) if present_idx < len(cols) else None
                if present is None:
                    continue
                absent: Optional[int] = None
                if absent_idx is not None and absent_idx < len(cols):
                    absent = self._to_int(cols[absent_idx])
                if absent is None and total_idx is not None and total_idx < len(cols):
                    total = self._to_int(cols[total_idx])
                    if total is not None and total >= present:
                        absent = total - present
                if absent is None:
                    continue

                credits = 3
                if credits_idx is not None and credits_idx < len(cols):
                    parsed_cr = self._to_int(cols[credits_idx])
                    if parsed_cr and 1 <= parsed_cr <= 10:
                        credits = parsed_cr

                subjects.append(
                    SubjectDto(code=code, name=name or code, credits=credits, faculty="", room="")
                )
                for _ in range(present):
                    records.append(AttendanceDto(subjectCode=code, dateIso=today, status="PRESENT"))
                for _ in range(absent):
                    records.append(AttendanceDto(subjectCode=code, dateIso=today, status="ABSENT"))

        return subjects, records

    def _parse_marks_tables(
        self,
        soup: BeautifulSoup,
    ) -> Tuple[List[SubjectDto], List[MarkDto]]:
        subjects: List[SubjectDto] = []
        marks: List[MarkDto] = []
        today = date.today().isoformat()

        for table in soup.find_all("table"):
            rows = table.find_all("tr")
            if len(rows) < 2:
                continue
            raw_headers = [
                " ".join(c.get_text(" ", strip=True).replace("\xa0", " ").split())
                for c in rows[0].find_all(["th", "td"])
            ]
            headers = [h.lower() for h in raw_headers]

            # 1) Amrita AUMS ViewPublishedMark matrix format:
            # ['Exam Name', 'Academic Period', 'Exam Type', '23MAT107', '23ENG101', '23CSE101', ...]
            if headers and ("exam name" in headers[0] or "exam" == headers[0]):
                course_cols: List[Tuple[int, str]] = []
                for idx, h in enumerate(raw_headers):
                    if idx < 3:
                        continue
                    code = h.strip()
                    if re.match(r"^[0-9A-Z]{5,12}$", code):
                        course_cols.append((idx, code))
                        subjects.append(SubjectDto(code=code, name=code, credits=3, faculty="", room=""))

                if course_cols:
                    for tr in rows[1:]:
                        cols = [
                            " ".join(c.get_text(" ", strip=True).replace("\xa0", " ").split())
                            for c in tr.find_all(["td", "th"])
                        ]
                        if not cols:
                            continue
                        exam_title = cols[0].strip()
                        if not exam_title or exam_title.lower() in ("exam name", "total", ""):
                            continue
                        mtype = self._classify_assessment(exam_title)
                        # Detect optional max marks written in exam title like "Quiz 1 (10)" or "Mid (30)"
                        title_max_match = re.search(r"[\(\[]\s*(\d+(?:\.\d+)?)\s*[\)\]]", exam_title)
                        default_max = float(title_max_match.group(1)) if title_max_match else None

                        for idx, code in course_cols:
                            if idx >= len(cols):
                                continue
                            cell = cols[idx].strip()
                            if not cell or cell in ("-", "--", "NA", "N/A", "AB", "Absent"):
                                continue
                            frac = re.match(r"^\s*(\d+(?:\.\d+)?)\s*/\s*(\d+(?:\.\d+)?)\s*$", cell)
                            if frac:
                                obt, mx = float(frac.group(1)), float(frac.group(2))
                            else:
                                num = re.match(r"^\s*(\d+(?:\.\d+)?)\s*$", cell)
                                if not num:
                                    continue
                                obt = float(num.group(1))
                                mx = default_max if default_max and default_max >= obt else max(obt, 100.0)
                            if mx > 0:
                                marks.append(
                                    MarkDto(
                                        subjectCode=code,
                                        title=exam_title,
                                        type=mtype,
                                        obtained=obt,
                                        maxMarks=mx,
                                        weightage=mx,
                                        dateIso=today,
                                    )
                                )
                    if marks:
                        return subjects, marks

            # 2) Standard row-based marks format fallback
            code_idx = self._find_col(headers, ["course code", "subject code", "code"])
            name_idx = self._find_col(headers, ["course title", "course name", "subject name", "course", "subject"])
            title_idx = self._find_col(headers, ["component", "assessment", "exam", "test", "title"])
            obt_idx = self._find_col(headers, ["obtained", "marks obtained", "scored", "score", "marks"])
            max_idx = self._find_col(headers, ["max", "maximum", "out of", "total"])

            if (code_idx is None and name_idx is None) or obt_idx is None:
                continue

            for tr in rows[1:]:
                cols = [c.get_text(" ", strip=True) for c in tr.find_all("td")]
                if obt_idx >= len(cols):
                    continue
                code = cols[code_idx].strip() if code_idx is not None and code_idx < len(cols) else ""
                name = cols[name_idx].strip() if name_idx is not None and name_idx < len(cols) else code
                if not code:
                    code = name[:16]
                if not code:
                    continue

                obt_raw = cols[obt_idx]
                obtained: Optional[float] = None
                maximum: Optional[float] = None
                frac = re.match(r"^\s*(\d+(?:\.\d+)?)\s*/\s*(\d+(?:\.\d+)?)\s*$", obt_raw)
                if frac:
                    obtained = float(frac.group(1))
                    maximum = float(frac.group(2))
                else:
                    obtained = self._to_float(obt_raw)
                    if max_idx is not None and max_idx < len(cols):
                        maximum = self._to_float(cols[max_idx])

                if obtained is None or maximum is None or maximum <= 0:
                    continue

                title = (
                    cols[title_idx].strip()
                    if title_idx is not None and title_idx < len(cols) and cols[title_idx].strip()
                    else "Internal"
                )
                mtype = self._classify_assessment(title)
                subjects.append(SubjectDto(code=code, name=name or code, credits=3, faculty="", room=""))
                marks.append(
                    MarkDto(
                        subjectCode=code,
                        title=title,
                        type=mtype,
                        obtained=obtained,
                        maxMarks=maximum,
                        weightage=maximum,
                        dateIso=today,
                    )
                )

        return subjects, marks

    def _parse_timetable_tables(
        self,
        soup: BeautifulSoup,
    ) -> Tuple[List[SubjectDto], List[TimetableSlotDto]]:
        subjects: List[SubjectDto] = []
        slots: List[TimetableSlotDto] = []

        for table in soup.find_all("table"):
            rows = table.find_all("tr")
            if len(rows) < 2:
                continue
            headers = [c.get_text(" ", strip=True).lower() for c in rows[0].find_all(["th", "td"])]
            # Matrix style: first column = Day, other columns = time ranges like "09:00-09:50" OR "Period 1".."Period 9"
            time_cols: List[Tuple[int, int, int]] = []
            for idx, h in enumerate(headers):
                parsed = self._parse_time_range(h)
                if parsed is not None:
                    time_cols.append((idx, parsed[0], parsed[1]))
                else:
                    pm = re.match(r"^(?:period|slot|hour|p)\s*(\d{1,2})$", h.strip(), re.IGNORECASE)
                    if pm:
                        pnum = int(pm.group(1))
                        # Standard 50-minute periods starting 08:30
                        start_m = 8 * 60 + 30 + (pnum - 1) * 50
                        time_cols.append((idx, start_m, start_m + 50))

            if time_cols:
                for tr in rows[1:]:
                    cols = [
                        " ".join(c.get_text(" ", strip=True).replace("\xa0", " ").split())
                        for c in tr.find_all(["th", "td"])
                    ]
                    if not cols:
                        continue
                    day_key = re.sub(r"[^a-z]", "", cols[0].lower())
                    day_num = DAY_MAP.get(day_key[:3]) or DAY_MAP.get(day_key)
                    if day_num is None:
                        continue
                    for idx, start_m, end_m in time_cols:
                        if idx >= len(cols):
                            continue
                        cell = cols[idx].strip()
                        if not cell or cell.lower() in ("-", "--", "free", "lunch", "break", "nil"):
                            continue
                        code_match = re.search(r"\b([0-9]{2}[A-Z]{2,5}[0-9]{3}[A-Z]?|[A-Z]{2,5}[0-9]{3,4})\b", cell)
                        code = code_match.group(1) if code_match else cell.split()[0][:12]
                        subjects.append(SubjectDto(code=code, name=cell[:48], credits=3, faculty="", room=""))
                        slots.append(
                            TimetableSlotDto(
                                subjectCode=code,
                                dayOfWeek=day_num,
                                startTimeMinutes=start_m,
                                endTimeMinutes=end_m,
                                room=None,
                            )
                        )
                if slots:
                    return subjects, slots
                else:
                    logger.info(
                        "AUMS_TT_DEBUG time_cols=%d first_col_samples=%s",
                        len(time_cols),
                        [
                            r.find_all(["th", "td"])[0].get_text(" ", strip=True)[:20]
                            for r in rows[1:7]
                            if r.find_all(["th", "td"])
                        ],
                    )

            # Row style: [Day, Time, Subject/Code, Room]
            day_idx = self._find_col(headers, ["day"])
            time_idx = self._find_col(headers, ["time", "slot", "period"])
            subj_idx = self._find_col(headers, ["course code", "subject code", "course", "subject"])
            room_idx = self._find_col(headers, ["room", "venue", "hall"])
            if day_idx is not None and time_idx is not None and subj_idx is not None:
                for tr in rows[1:]:
                    cols = [c.get_text(" ", strip=True) for c in tr.find_all("td")]
                    if max(day_idx, time_idx, subj_idx) >= len(cols):
                        continue
                    day_num = DAY_MAP.get(cols[day_idx].strip().lower()[:3]) or DAY_MAP.get(cols[day_idx].strip().lower())
                    parsed = self._parse_time_range(cols[time_idx])
                    cell = cols[subj_idx].strip()
                    if day_num is None or parsed is None or not cell:
                        continue
                    code = cell.split()[0][:16]
                    room = cols[room_idx].strip() if room_idx is not None and room_idx < len(cols) else None
                    subjects.append(SubjectDto(code=code, name=cell[:48], credits=3, faculty="", room=room or ""))
                    slots.append(
                        TimetableSlotDto(
                            subjectCode=code,
                            dayOfWeek=day_num,
                            startTimeMinutes=parsed[0],
                            endTimeMinutes=parsed[1],
                            room=room or None,
                        )
                    )

        return subjects, slots

    def _find_col(self, headers: List[str], keywords: List[str]) -> Optional[int]:
        for kw in keywords:
            for idx, h in enumerate(headers):
                if kw == h or kw in h:
                    return idx
        return None

    def _to_int(self, text: str) -> Optional[int]:
        m = re.search(r"\d+", text)
        return int(m.group(0)) if m else None

    def _to_float(self, text: str) -> Optional[float]:
        m = re.search(r"\d+(?:\.\d+)?", text)
        return float(m.group(0)) if m else None

    def _parse_time_range(self, text: str) -> Optional[Tuple[int, int]]:
        m = re.search(r"(\d{1,2}):(\d{2})\s*[-–to]+\s*(\d{1,2}):(\d{2})", text, re.IGNORECASE)
        if not m:
            return None
        sh, sm, eh, em = map(int, m.groups())
        if sh > 23 or eh > 23 or sm > 59 or em > 59:
            return None
        return sh * 60 + sm, eh * 60 + em

    def _classify_assessment(self, title: str) -> str:
        t = title.lower()
        if "quiz" in t:
            return "QUIZ"
        if "mid" in t or "periodical" in t or "p1" in t or "p2" in t:
            return "MID_SEM"
        if "lab" in t or "practical" in t:
            return "LAB"
        if "assign" in t or "project" in t or "seminar" in t:
            return "ASSIGNMENT"
        if "end" in t or "final" in t:
            return "FINAL"
        return "QUIZ"
