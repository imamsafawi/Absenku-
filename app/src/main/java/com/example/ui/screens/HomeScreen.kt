package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceCounts
import com.example.data.model.SchoolClass
import com.example.data.model.TeacherProfile
import com.example.data.model.UiState
import com.example.ui.components.EmptyClassroomState
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.MetricMiniChip
import com.example.ui.components.StackedAttendanceBar
import com.example.ui.components.classAccentColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAttendanceColors
import com.example.util.DateAndShareUtils

@Composable
fun HomeScreen(
    profile: TeacherProfile?,
    fallbackName: String,
    classesState: UiState<List<SchoolClass>>,
    todaySummaryByClass: Map<String, AttendanceCounts>,
    onOpenProfile: () -> Unit,
    onAddClass: () -> Unit,
    onOpenAttendanceForClass: (String) -> Unit,
    onOpenClassDetail: (String) -> Unit,
    onSeeAllClasses: () -> Unit,
) {
    val todayKey = remember { DateAndShareUtils.todayKey() }
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName
    val schoolName = profile?.schoolName.orEmpty()
    val palette = LocalAttendanceColors.current

    val classes = (classesState as? UiState.Success)?.data.orEmpty()
    val totalStudents = remember(classes) { classes.sumOf { it.studentCount.toInt() } }
    val overallToday = remember(todaySummaryByClass) {
        var h = 0
        var s = 0
        var i = 0
        var a = 0
        todaySummaryByClass.values.forEach {
            h += it.hadir
            s += it.sakit
            i += it.izin
            a += it.alpa
        }
        AttendanceCounts(hadir = h, sakit = s, izin = i, alpa = a)
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Greeting Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${DateAndShareUtils.greetingByTime()}, ${DateAndShareUtils.firstName(displayName)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = DateAndShareUtils.formatDisplayDate(todayKey) +
                                    if (schoolName.isNotBlank()) " • $schoolName" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("home_profile_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = stringResource(R.string.cd_profile),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }

            // Hero Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                                    ),
                                ),
                            )
                            .padding(20.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Kehadiran Hari Ini",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = if (overallToday.totalRecorded == 0) "—"
                                            else "${overallToday.attendancePercent}%",
                                            style = MaterialTheme.typography.displaySmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "${overallToday.totalRecorded}/$totalStudents tercatat",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(bottom = 6.dp),
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Class,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${classes.size} kelas",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                MetricMiniChip("Hadir", overallToday.hadir, palette.hadir, Modifier.weight(1f))
                                MetricMiniChip("Sakit", overallToday.sakit, palette.sakit, Modifier.weight(1f))
                                MetricMiniChip("Izin", overallToday.izin, palette.izin, Modifier.weight(1f))
                                MetricMiniChip("Alpa", overallToday.alpa, palette.alpa, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Section Title
            if (classes.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Daftar Kelas",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onSeeAllClasses,
                            modifier = Modifier.testTag("home_see_all_classes_button"),
                        ) {
                            Text("Kelola")
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            when (classesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        ErrorStateBanner(message = classesState.message)
                    }
                }
                is UiState.Success -> {
                    if (classes.isEmpty()) {
                        item {
                            EmptyClassroomState(
                                title = "Belum Ada Kelas",
                                subtitle = "Buat kelas pertama Anda dan tambahkan daftar siswa untuk mulai mencatat absensi harian.",
                                actionLabel = stringResource(R.string.btn_add_class),
                                onAction = onAddClass,
                                actionTestTag = "home_add_first_class_button",
                            )
                        }
                    } else {
                        items(classes, key = { it.id }) { schoolClass ->
                            val counts = todaySummaryByClass[schoolClass.id] ?: AttendanceCounts()
                            HomeClassCard(
                                schoolClass = schoolClass,
                                todayCounts = counts,
                                onStartAttendance = { onOpenAttendanceForClass(schoolClass.id) },
                                onOpenDetail = { onOpenClassDetail(schoolClass.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeClassCard(
    schoolClass: SchoolClass,
    todayCounts: AttendanceCounts,
    onStartAttendance: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val accent = classAccentColor(schoolClass.colorIndex)
    val totalStudents = schoolClass.studentCount.toInt()
    val isDone = totalStudents > 0 && todayCounts.totalRecorded >= totalStudents

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_class_card_${schoolClass.id}")
            .clickable(onClick = onStartAttendance),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                ) {
                    Text(
                        text = schoolClass.name.take(3).uppercase(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = accent,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schoolClass.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildList {
                        if (schoolClass.subject.isNotBlank()) add(schoolClass.subject)
                        add("$totalStudents siswa")
                    }.joinToString(" • ")
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = if (isDone) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(99.dp),
                ) {
                    Text(
                        text = when {
                            totalStudents == 0 -> "Kosong"
                            todayCounts.totalRecorded == 0 -> "Belum absen"
                            isDone -> "Selesai"
                            else -> "${todayCounts.totalRecorded}/$totalStudents"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isDone) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            if (totalStudents > 0) {
                Spacer(Modifier.height(14.dp))
                StackedAttendanceBar(counts = todayCounts, totalStudents = totalStudents)
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (todayCounts.totalRecorded == 0) "Ketuk untuk mulai absensi"
                        else "H:${todayCounts.hadir}  S:${todayCounts.sakit}  I:${todayCounts.izin}  A:${todayCounts.alpa}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = if (todayCounts.totalRecorded == 0) MaterialTheme.typography.labelMedium.fontFamily
                            else JetBrainsMonoFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = onOpenDetail,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Siswa", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Tambahkan siswa agar kelas siap diabsen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenDetail) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Siswa")
                    }
                }
            }
        }
    }
}
