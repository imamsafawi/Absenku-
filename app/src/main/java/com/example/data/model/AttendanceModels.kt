package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AttendanceStatus(
    val code: String,
    val label: String,
    val shortLabel: String,
) {
    HADIR("HADIR", "Hadir", "H"),
    SAKIT("SAKIT", "Sakit", "S"),
    IZIN("IZIN", "Izin", "I"),
    ALPA("ALPA", "Alpa", "A");

    companion object {
        fun fromCode(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: HADIR
    }
}

enum class StudentGender(val code: String, val label: String) {
    L("L", "Laki-laki"),
    P("P", "Perempuan");

    companion object {
        fun fromCode(raw: String?): StudentGender =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: L
    }
}

enum class ReportPeriod(val label: String) {
    TODAY("Hari Ini"),
    WEEK("7 Hari"),
    MONTH("Bulan Ini"),
    ALL("Semua"),
}

@Keep
@IgnoreExtraProperties
data class TeacherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val schoolName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SchoolClass(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val subject: String = "",
    val academicYear: String = "",
    val colorIndex: Long = 0L,
    val studentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val classId: String = "",
    val nis: String = "",
    val fullName: String = "",
    val gender: String = "L",
    val guardianPhone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun genderEnum(): StudentGender = StudentGender.fromCode(gender)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val classId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val dateKey: String = "",
    val status: String = "HADIR",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): AttendanceStatus = AttendanceStatus.fromCode(status)
}

data class AttendanceCounts(
    val hadir: Int = 0,
    val sakit: Int = 0,
    val izin: Int = 0,
    val alpa: Int = 0,
) {
    val totalRecorded: Int get() = hadir + sakit + izin + alpa
    val attendanceRate: Float
        get() = if (totalRecorded == 0) 0f else hadir.toFloat() / totalRecorded.toFloat()
    val attendancePercent: Int
        get() = if (totalRecorded == 0) 0 else ((hadir * 100f) / totalRecorded).toInt()
}

data class StudentRecap(
    val student: Student,
    val counts: AttendanceCounts,
)
