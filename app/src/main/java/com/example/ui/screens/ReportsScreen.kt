package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.ReportPeriod
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.StudentRecap
import com.example.data.model.UiState
import com.example.ui.components.AttendanceDonutChart
import com.example.ui.components.EmptyClassroomState
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAttendanceColors
import com.example.util.DateAndShareUtils

@Composable
fun ReportsScreen(
    schoolName: String,
    classesState: UiState<List<SchoolClass>>,
    activeClassId: String?,
    selectedPeriod: ReportPeriod,
    studentsState: UiState<List<Student>>,
    attendanceRecordsState: UiState<List<AttendanceRecord>>,
    onSelectClass: (String) -> Unit,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onAddClass: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalAttendanceColors.current
    val classes = (classesState as? UiState.Success)?.data.orEmpty()
    val activeClass = classes.firstOrNull { it.id == activeClassId }
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val allRecords = (attendanceRecordsState as? UiState.Success)?.data.orEmpty()

    var onlyLowAttendance by remember { mutableStateOf(false) }

    val startKey = remember(selectedPeriod) {
        DateAndShareUtils.periodStartKey(selectedPeriod)
    }

    val filteredRecords = remember(allRecords, startKey) {
        if (startKey == null) allRecords
        else allRecords.filter { it.dateKey >= startKey }
    }

    val overallCounts = remember(filteredRecords) {
        DateAndShareUtils.countRecords(filteredRecords)
    }

    val recaps = remember(students, filteredRecords) {
        val grouped = filteredRecords.groupBy { it.studentId }
        students.map { student ->
            val logs = grouped[student.id].orEmpty()
            StudentRecap(student = student, counts = DateAndShareUtils.countRecords(logs))
        }
    }

    val displayedRecaps = remember(recaps, onlyLowAttendance) {
        if (onlyLowAttendance) {
            recaps.filter { it.counts.totalRecorded > 0 && it.counts.attendancePercent < 85 }
                .sortedBy { it.counts.attendancePercent }
        } else {
            recaps
        }
    }

    val recordedDaysCount = remember(filteredRecords) {
        filteredRecords.map { it.dateKey }.distinct().size
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "Rekap & Laporan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Analisis persentase kehadiran dan bagikan laporan kelas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (classesState is UiState.Loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                return@LazyColumn
            }

            if (classesState is UiState.Error) {
                item { ErrorStateBanner(classesState.message) }
                return@LazyColumn
            }

            if (classes.isEmpty()) {
                item {
                    EmptyClassroomState(
                        title = "Belum Ada Data Laporan",
                        subtitle = "Tambahkan kelas dan catat absensi harian agar statistik kehadiran muncul di sini.",
                        actionLabel = stringResource(R.string.btn_add_class),
                        onAction = onAddClass,
                        actionTestTag = "reports_add_class_button",
                    )
                }
                return@LazyColumn
            }

            // Class selector chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(classes, key = { it.id }) { sc ->
                        FilterChip(
                            selected = sc.id == activeClassId,
                            onClick = { onSelectClass(sc.id) },
                            label = { Text(sc.name, maxLines = 1) },
                            modifier = Modifier.testTag("reports_class_chip_${sc.id}"),
                        )
                    }
                }
            }

            // Period selector chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(ReportPeriod.entries) { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { onSelectPeriod(period) },
                            label = { Text(period.label) },
                            modifier = Modifier.testTag("reports_period_${period.name.lowercase()}"),
                        )
                    }
                }
            }

            // Donut Chart Summary Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 1.dp,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AttendanceDonutChart(
                                counts = overallCounts,
                                size = 148.dp,
                                strokeWidth = 18.dp,
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = activeClass?.name.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "$recordedDaysCount hari tercatat",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LegendRow("Hadir", overallCounts.hadir, palette.hadir)
                                LegendRow("Sakit", overallCounts.sakit, palette.sakit)
                                LegendRow("Izin", overallCounts.izin, palette.izin)
                                LegendRow("Alpa", overallCounts.alpa, palette.alpa)
                            }
                        }

                        if (activeClass != null && students.isNotEmpty()) {
                            Spacer(Modifier.height(16.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = {
                                        val report = DateAndShareUtils.formatRecapShareReport(
                                            schoolName = schoolName,
                                            schoolClass = activeClass,
                                            period = selectedPeriod,
                                            recaps = recaps,
                                            overallCounts = overallCounts,
                                        )
                                        DateAndShareUtils.shareText(
                                            context = context,
                                            title = "Rekap Absensi ${activeClass.name}",
                                            content = report,
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("reports_share_text_button"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Bagikan Teks")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val csv = DateAndShareUtils.formatRecapCsv(activeClass, recaps)
                                        DateAndShareUtils.shareText(
                                            context = context,
                                            title = "CSV Absensi ${activeClass.name}",
                                            content = csv,
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("reports_share_csv_button"),
                                ) {
                                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ekspor CSV")
                                }
                            }
                        }
                    }
                }
            }

            if (students.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Rincian Per Siswa",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = onlyLowAttendance,
                            onClick = { onlyLowAttendance = !onlyLowAttendance },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("< 85%") },
                            modifier = Modifier.testTag("reports_filter_low_attendance"),
                        )
                    }
                }

                if (displayedRecaps.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (onlyLowAttendance) "Semua siswa memiliki tingkat kehadiran baik (≥ 85%)."
                                else "Belum ada catatan absensi pada periode ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(displayedRecaps, key = { it.student.id }) { recap ->
                        StudentRecapRow(recap)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendRow(label: String, value: Int, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun StudentRecapRow(recap: StudentRecap) {
    val palette = LocalAttendanceColors.current
    val pct = recap.counts.attendancePercent
    val hasData = recap.counts.totalRecorded > 0
    val (badgeBg, badgeFg) = when {
        !hasData -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        pct >= 90 -> palette.hadirContainer to palette.onHadirContainer
        pct >= 75 -> palette.izinContainer to palette.onIzinContainer
        else -> palette.alpaContainer to palette.onAlpaContainer
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recap_row_${recap.student.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            StudentAvatar(
                fullName = recap.student.fullName,
                genderCode = recap.student.gender,
                size = 40.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recap.student.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "H:${recap.counts.hadir}  S:${recap.counts.sakit}  I:${recap.counts.izin}  A:${recap.counts.alpa}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(99.dp),
            ) {
                Text(
                    text = if (hasData) "$pct%" else "—",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}
