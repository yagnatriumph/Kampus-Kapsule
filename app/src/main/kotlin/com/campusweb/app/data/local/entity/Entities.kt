package com.campusweb.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.campusweb.app.domain.model.AssessmentType
import com.campusweb.app.domain.model.AttendanceRecord
import com.campusweb.app.domain.model.AttendanceStatus
import com.campusweb.app.domain.model.CampusEvent
import com.campusweb.app.domain.model.Holiday
import com.campusweb.app.domain.model.MarkEntry
import com.campusweb.app.domain.model.Subject
import com.campusweb.app.domain.model.TimetableSlot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "user_profiles",
    indices = [Index(value = ["username"], unique = true)]
)
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val displayName: String,
    val semesterLabel: String,
    val avatarUri: String?,
    val avatarPresetIndex: Int,
    val isCurrentUser: Boolean
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val credits: Int,
    val faculty: String,
    val room: String,
    val colorHex: Long
)

@Entity(
    tableName = "timetable_slots",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId"), Index("dayOfWeek")]
)
data class TimetableSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val dayOfWeek: Int,
    val startTimeMinutes: Int,
    val endTimeMinutes: Int,
    val roomOverride: String?
)

@Entity(
    tableName = "attendance_records",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId"), Index("dateEpochDay")]
)
data class AttendanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val dateEpochDay: Long,
    val status: String,
    val slotId: Long?,
    val note: String
)

@Entity(
    tableName = "marks",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId"), Index("dateEpochDay")]
)
data class MarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val type: String,
    val obtained: Double,
    val maxMarks: Double,
    val weightage: Double,
    val dateEpochDay: Long
)

@Entity(
    tableName = "holidays",
    indices = [Index(value = ["dateEpochDay"], unique = true)]
)
data class HolidayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val name: String,
    val isExamDay: Boolean
)

@Entity(
    tableName = "campus_events",
    indices = [Index("dateEpochDay")]
)
data class CampusEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val title: String,
    val description: String,
    val location: String
)

// Mappers
fun SubjectEntity.toDomain() = Subject(
    id = id,
    code = code,
    name = name,
    credits = credits,
    faculty = faculty,
    room = room,
    colorHex = colorHex
)

fun Subject.toEntity() = SubjectEntity(
    id = id,
    code = code,
    name = name,
    credits = credits,
    faculty = faculty,
    room = room,
    colorHex = colorHex
)

fun TimetableSlotEntity.toDomain() = TimetableSlot(
    id = id,
    subjectId = subjectId,
    dayOfWeek = DayOfWeek.of(dayOfWeek),
    startTime = LocalTime.of(startTimeMinutes / 60, startTimeMinutes % 60),
    endTime = LocalTime.of(endTimeMinutes / 60, endTimeMinutes % 60),
    roomOverride = roomOverride
)

fun TimetableSlot.toEntity() = TimetableSlotEntity(
    id = id,
    subjectId = subjectId,
    dayOfWeek = dayOfWeek.value,
    startTimeMinutes = startTime.hour * 60 + startTime.minute,
    endTimeMinutes = endTime.hour * 60 + endTime.minute,
    roomOverride = roomOverride
)

fun AttendanceRecordEntity.toDomain() = AttendanceRecord(
    id = id,
    subjectId = subjectId,
    date = LocalDate.ofEpochDay(dateEpochDay),
    status = AttendanceStatus.valueOf(status),
    slotId = slotId,
    note = note
)

fun AttendanceRecord.toEntity() = AttendanceRecordEntity(
    id = id,
    subjectId = subjectId,
    dateEpochDay = date.toEpochDay(),
    status = status.name,
    slotId = slotId,
    note = note
)

fun MarkEntity.toDomain() = MarkEntry(
    id = id,
    subjectId = subjectId,
    title = title,
    type = AssessmentType.valueOf(type),
    obtained = obtained,
    maxMarks = maxMarks,
    weightage = weightage,
    date = LocalDate.ofEpochDay(dateEpochDay)
)

fun MarkEntry.toEntity() = MarkEntity(
    id = id,
    subjectId = subjectId,
    title = title,
    type = type.name,
    obtained = obtained,
    maxMarks = maxMarks,
    weightage = weightage,
    dateEpochDay = date.toEpochDay()
)

fun HolidayEntity.toDomain() = Holiday(
    id = id,
    date = LocalDate.ofEpochDay(dateEpochDay),
    name = name,
    isExamDay = isExamDay
)

fun Holiday.toEntity() = HolidayEntity(
    id = id,
    dateEpochDay = date.toEpochDay(),
    name = name,
    isExamDay = isExamDay
)

fun CampusEventEntity.toDomain() = CampusEvent(
    id = id,
    date = LocalDate.ofEpochDay(dateEpochDay),
    title = title,
    description = description,
    location = location
)

fun CampusEvent.toEntity() = CampusEventEntity(
    id = id,
    dateEpochDay = date.toEpochDay(),
    title = title,
    description = description,
    location = location
)
