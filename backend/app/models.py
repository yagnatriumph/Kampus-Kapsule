from __future__ import annotations

from typing import List, Optional
from pydantic import BaseModel, Field


class CampusInfoDto(BaseModel):
    name: str
    loginUrl: str


class LoginRequest(BaseModel):
    username: str = Field(..., min_length=1, max_length=120)
    password: str = Field(..., min_length=1, max_length=200)
    campus: Optional[str] = None
    portal_url: Optional[str] = None


class SubjectDto(BaseModel):
    code: str
    name: str
    credits: int
    faculty: str
    room: str


class AttendanceDto(BaseModel):
    subjectCode: str
    dateIso: str
    status: str  # PRESENT | ABSENT | CANCELLED
    slotLabel: str = ""


class AttendanceSummaryDto(BaseModel):
    subjectCode: str
    subjectName: str
    classesHappened: int
    classesAttended: int
    classesAbsent: int
    percentage: float
    credits: int = 3


class AttendanceDetailsResponseDto(BaseModel):
    subjectCode: str
    semester: str
    attendanceType: str
    available: bool
    message: Optional[str] = None
    summary: Optional[AttendanceSummaryDto] = None
    entries: List[AttendanceDto] = Field(default_factory=list)


class MarkDto(BaseModel):
    subjectCode: str
    title: str
    type: str  # QUIZ | MID_SEM | ASSIGNMENT | LAB | FINAL
    obtained: float
    maxMarks: float
    weightage: float
    dateIso: str


class TimetableSlotDto(BaseModel):
    subjectCode: str
    dayOfWeek: int  # 1 = Monday .. 7 = Sunday
    startTimeMinutes: int
    endTimeMinutes: int
    room: Optional[str] = None


class StudentProfileDto(BaseModel):
    username: str
    displayName: str
    semesterLabel: str


class PortalSnapshotDto(BaseModel):
    syncedAtIso: str
    source: str
    campus: str = ""
    semester: str = "1"
    attendanceType: str = "Regular"
    student: StudentProfileDto
    subjects: List[SubjectDto]
    attendance: List[AttendanceDto]
    attendanceSummary: List[AttendanceSummaryDto] = Field(default_factory=list)
    marks: List[MarkDto]
    timetable: List[TimetableSlotDto] = Field(default_factory=list)
    attendanceAvailable: bool = True
    marksAvailable: bool = True
    timetableAvailable: bool = True
    availabilityNotes: List[str] = Field(default_factory=list)


class LoginResponseDto(BaseModel):
    token: str
    expiresInSeconds: int
    snapshot: PortalSnapshotDto


class SyncRefreshRequest(BaseModel):
    username: Optional[str] = None
    password: Optional[str] = None
    campus: Optional[str] = None
    portal_url: Optional[str] = None


class PortalTableDto(BaseModel):
    title: str
    headers: List[str] = Field(default_factory=list)
    rows: List[List[str]] = Field(default_factory=list)


class PortalSectionResponseDto(BaseModel):
    section: str
    title: str
    available: bool
    message: Optional[str] = None
    fields: List[List[str]] = Field(default_factory=list)  # [label, value] pairs
    tables: List[PortalTableDto] = Field(default_factory=list)
