package com.example.util

import android.content.Context
import android.content.Intent
import com.example.data.model.AttendanceCounts
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ReportPeriod
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.StudentRecap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateAndShareUtils {
    private val indoLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    fun todayKey(): String = formatIsoKey(Calendar.getInstance())

    fun formatIsoKey(calendar: Calendar): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(calendar.time)
    }

    fun parseIsoKey(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            fmt.parse(dateKey)?.let { cal.time = it }
        } catch (_: Exception) {
            // fallback to today
        }
        return cal
    }

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val cal = parseIsoKey(dateKey)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatIsoKey(cal)
    }

    fun utcMillisToDateKey(utcMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(utcMillis))
    }

    fun dateKeyToUtcMillis(dateKey: String): Long {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.parse(dateKey)?.time ?: System.currentTimeMillis()
    }

    fun formatDisplayDate(dateKey: String): String {
        val cal = parseIsoKey(dateKey)
        val fmt = SimpleDateFormat("EEEE, d MMM yyyy", indoLocale)
        return fmt.format(cal.time)
    }

    fun formatShortDate(dateKey: String): String {
        val cal = parseIsoKey(dateKey)
        val fmt = SimpleDateFormat("d MMM", indoLocale)
        return fmt.format(cal.time)
    }

    fun greetingByTime(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..18 -> "Selamat sore"
            else -> "Selamat malam"
        }
    }

    fun firstName(fullName: String?): String {
        val clean = fullName?.trim().orEmpty()
        if (clean.isEmpty()) return "Guru"
        return clean.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Guru"
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(indoLocale)
            else -> "${parts[0].first()}${parts[1].first()}".uppercase(indoLocale)
        }
    }

    fun periodStartKey(period: ReportPeriod, referenceDateKey: String = todayKey()): String? {
        val cal = parseIsoKey(referenceDateKey)
        return when (period) {
            ReportPeriod.TODAY -> referenceDateKey
            ReportPeriod.WEEK -> {
                cal.add(Calendar.DAY_OF_MONTH, -6)
                formatIsoKey(cal)
            }
            ReportPeriod.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                formatIsoKey(cal)
            }
            ReportPeriod.ALL -> null
        }
    }

    fun formatDailyShareReport(
        schoolName: String,
        schoolClass: SchoolClass,
        dateKey: String,
        students: List<Student>,
        recordsByStudentId: Map<String, AttendanceRecord>,
    ): String {
        val counts = countRecords(recordsByStudentId.values)
        val header = buildString {
            appendLine("LAPORAN ABSENSI HARIAN")
            if (schoolName.isNotBlank()) appendLine(schoolName)
            appendLine("Kelas: ${schoolClass.name}${if (schoolClass.subject.isNotBlank()) " • ${schoolClass.subject}" else ""}")
            appendLine("Tanggal: ${formatDisplayDate(dateKey)}")
            appendLine("────────────────────────")
            appendLine("Hadir : ${counts.hadir}")
            appendLine("Sakit : ${counts.sakit}")
            appendLine("Izin  : ${counts.izin}")
            appendLine("Alpa  : ${counts.alpa}")
            appendLine("Total Tercatat: ${counts.totalRecorded}/${students.size} siswa")
            if (counts.totalRecorded > 0) {
                appendLine("Persentase Hadir: ${counts.attendancePercent}%")
            }
        }

        val absentLines = students.mapNotNull { student ->
            val rec = recordsByStudentId[student.id] ?: return@mapNotNull null
            val st = rec.statusEnum()
            if (st == AttendanceStatus.HADIR) null
            else {
                val noteSuffix = if (rec.note.isNotBlank()) " (${rec.note})" else ""
                "• ${student.fullName} — ${st.label}$noteSuffix"
            }
        }

        return buildString {
            append(header)
            if (absentLines.isNotEmpty()) {
                appendLine()
                appendLine("Daftar Tidak Hadir:")
                absentLines.forEach { appendLine(it) }
            } else if (counts.totalRecorded > 0) {
                appendLine()
                appendLine("Semua siswa tercatat Hadir.")
            }
            appendLine()
            append("Dibuat dengan AbsenKu")
        }
    }

    fun formatRecapShareReport(
        schoolName: String,
        schoolClass: SchoolClass,
        period: ReportPeriod,
        recaps: List<StudentRecap>,
        overallCounts: AttendanceCounts,
    ): String = buildString {
        appendLine("REKAP ABSENSI SISWA (${period.label.uppercase(indoLocale)})")
        if (schoolName.isNotBlank()) appendLine(schoolName)
        appendLine("Kelas: ${schoolClass.name}${if (schoolClass.subject.isNotBlank()) " • ${schoolClass.subject}" else ""}")
        appendLine("────────────────────────")
        appendLine("Hadir: ${overallCounts.hadir} | Sakit: ${overallCounts.sakit} | Izin: ${overallCounts.izin} | Alpa: ${overallCounts.alpa}")
        appendLine("Rata-rata Kehadiran: ${overallCounts.attendancePercent}%")
        appendLine()
        appendLine("Rincian Per Siswa:")
        recaps.forEachIndexed { index, r ->
            appendLine(
                "${index + 1}. ${r.student.fullName} — H:${r.counts.hadir} S:${r.counts.sakit} I:${r.counts.izin} A:${r.counts.alpa} (${r.counts.attendancePercent}%)"
            )
        }
        appendLine()
        append("Dibuat dengan AbsenKu")
    }

    fun formatRecapCsv(
        schoolClass: SchoolClass,
        recaps: List<StudentRecap>,
    ): String = buildString {
        appendLine("No,NIS,Nama Lengkap,L/P,Hadir,Sakit,Izin,Alpa,Persentase")
        recaps.forEachIndexed { idx, r ->
            val safeName = "\"${r.student.fullName.replace("\"", "\"\"")}\""
            val safeNis = "\"${r.student.nis.replace("\"", "\"\"")}\""
            appendLine(
                "${idx + 1},$safeNis,$safeName,${r.student.gender},${r.counts.hadir},${r.counts.sakit},${r.counts.izin},${r.counts.alpa},${r.counts.attendancePercent}%"
            )
        }
        append("# Kelas: ${schoolClass.name}")
    }

    fun shareText(context: Context, title: String, content: String) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
            type = "text/plain"
        }
        val chooser = Intent.createChooser(sendIntent, title)
        context.startActivity(chooser)
    }

    fun countRecords(records: Collection<AttendanceRecord>): AttendanceCounts {
        var h = 0
        var s = 0
        var i = 0
        var a = 0
        records.forEach { rec ->
            when (rec.statusEnum()) {
                AttendanceStatus.HADIR -> h++
                AttendanceStatus.SAKIT -> s++
                AttendanceStatus.IZIN -> i++
                AttendanceStatus.ALPA -> a++
            }
        }
        return AttendanceCounts(hadir = h, sakit = s, izin = i, alpa = a)
    }
}
