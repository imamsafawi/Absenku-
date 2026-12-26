package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.ui.components.AttendanceNoteDialog
import com.example.ui.components.EmptyClassroomState
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.MetricMiniChip
import com.example.ui.components.StackedAttendanceBar
import com.example.ui.components.StatusPillButton
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAttendanceColors
import com.example.util.DateAndShareUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    schoolName: String,
    classesState: UiState<List<SchoolClass>>,
    activeClassId: String?,
    selectedDateKey: String,
    studentsState: UiState<List<Student>>,
    attendanceRecordsState: UiState<List<AttendanceRecord>>,
    onSelectClass: (String) -> Unit,
    onShiftDate: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onSelectToday: () -> Unit,
    onSetStatus: (Student, AttendanceStatus, String, Boolean) -> Unit,
    onMarkAllPresent: (List<Student>, Map<String, AttendanceRecord>) -> Unit,
    onAddClass: () -> Unit,
    onOpenAddStudents: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalAttendanceColors.current
    val classes = (classesState as? UiState.Success)?.data.orEmpty()
    val activeClass = classes.firstOrNull { it.id == activeClassId }
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val allRecords = (attendanceRecordsState as? UiState.Success)?.data.orEmpty()

    val recordsByStudentId = remember(allRecords, selectedDateKey) {
        allRecords.filter { it.dateKey == selectedDateKey }.associateBy { it.studentId }
    }
    val counts = remember(recordsByStudentId) {
        DateAndShareUtils.countRecords(recordsByStudentId.values)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var noteTarget by remember { mutableStateOf<Pair<Student, AttendanceRecord?>?>(null) }

    val filteredStudents = remember(students, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) students
        else students.filter {
            it.fullName.lowercase().contains(q) || it.nis.lowercase().contains(q)
        }
    }

    val isToday = selectedDateKey == DateAndShareUtils.todayKey()

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Absensi Harian",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (activeClass != null) {
                        Text(
                            text = "${activeClass.name}${if (activeClass.subject.isNotBlank()) " • ${activeClass.subject}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (activeClass != null && students.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) searchQuery = ""
                        },
                        modifier = Modifier.testTag("attendance_search_toggle"),
                    ) {
                        Icon(
                            imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.cd_search),
                        )
                    }
                    IconButton(
                        onClick = {
                            val text = DateAndShareUtils.formatDailyShareReport(
                                schoolName = schoolName,
                                schoolClass = activeClass,
                                dateKey = selectedDateKey,
                                students = students,
                                recordsByStudentId = recordsByStudentId,
                            )
                            DateAndShareUtils.shareText(
                                context = context,
                                title = "Laporan Absensi ${activeClass.name}",
                                content = text,
                            )
                        },
                        modifier = Modifier.testTag("attendance_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (classesState is UiState.Loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Column
            }

            if (classesState is UiState.Error) {
                ErrorStateBanner(classesState.message)
                return@Column
            }

            if (classes.isEmpty()) {
                EmptyClassroomState(
                    title = "Belum Ada Kelas untuk Diabsen",
                    subtitle = "Buat kelas terlebih dahulu dan masukkan data siswa agar Anda dapat mencatat kehadiran harian.",
                    actionLabel = stringResource(R.string.btn_add_class),
                    onAction = onAddClass,
                    actionTestTag = "attendance_add_class_button",
                )
                return@Column
            }

            // Class Selector Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(classes, key = { it.id }) { sc ->
                    FilterChip(
                        selected = sc.id == activeClassId,
                        onClick = { onSelectClass(sc.id) },
                        label = {
                            Text(
                                text = sc.name,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier.testTag("attendance_class_chip_${sc.id}"),
                    )
                }
            }

            // Date Stepper Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    IconButton(
                        onClick = { onShiftDate(-1) },
                        modifier = Modifier.testTag("attendance_prev_day_button"),
                    ) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = stringResource(R.string.cd_prev_day),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f),
                    ) {
                        TextButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.testTag("attendance_date_picker_button"),
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = stringResource(R.string.cd_pick_date),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = DateAndShareUtils.formatDisplayDate(selectedDateKey),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!isToday) {
                            TextButton(
                                onClick = onSelectToday,
                                modifier = Modifier.testTag("attendance_today_button"),
                            ) {
                                Text("Hari ini", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    IconButton(
                        onClick = { onShiftDate(1) },
                        modifier = Modifier.testTag("attendance_next_day_button"),
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = stringResource(R.string.cd_next_day),
                        )
                    }
                }
            }

            // Expandable Search Field
            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama atau NIS siswa…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("attendance_search_input"),
                )
            }

            when (studentsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    ErrorStateBanner(studentsState.message)
                }
                is UiState.Success -> {
                    if (students.isEmpty() && activeClass != null) {
                        EmptyClassroomState(
                            title = "Belum Ada Siswa di ${activeClass.name}",
                            subtitle = "Tambahkan nama siswa secara satuan atau massal agar absensi bisa dimulai.",
                            actionLabel = stringResource(R.string.btn_add_student),
                            onAction = { onOpenAddStudents(activeClass.id) },
                            actionTestTag = "attendance_add_student_button",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            // Summary Strip + Mark All Present
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            MetricMiniChip("Hadir", counts.hadir, palette.hadir, Modifier.weight(1f))
                                            MetricMiniChip("Sakit", counts.sakit, palette.sakit, Modifier.weight(1f))
                                            MetricMiniChip("Izin", counts.izin, palette.izin, Modifier.weight(1f))
                                            MetricMiniChip("Alpa", counts.alpa, palette.alpa, Modifier.weight(1f))
                                        }
                                        StackedAttendanceBar(counts = counts, totalStudents = students.size)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "${counts.totalRecorded}/${students.size} siswa tercatat",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            FilledTonalButton(
                                                onClick = { onMarkAllPresent(students, recordsByStudentId) },
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("mark_all_present_button"),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DoneAll,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(stringResource(R.string.btn_mark_all_present))
                                            }
                                        }
                                    }
                                }
                            }

                            items(filteredStudents, key = { it.id }) { student ->
                                val record = recordsByStudentId[student.id]
                                val currentStatus = record?.statusEnum()
                                StudentRollCallCard(
                                    student = student,
                                    record = record,
                                    onSelectStatus = { newStatus ->
                                        onSetStatus(
                                            student,
                                            newStatus,
                                            record?.note.orEmpty(),
                                            record != null,
                                        )
                                    },
                                    onEditNote = {
                                        noteTarget = student to record
                                    },
                                )
                            }

                            if (filteredStudents.isEmpty() && searchQuery.isNotBlank()) {
                                item {
                                    Text(
                                        text = "Tidak ada siswa yang cocok dengan \"$searchQuery\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(selectedDateKey) {
            DateAndShareUtils.dateKeyToUtcMillis(selectedDateKey)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(DateAndShareUtils.utcMillisToDateKey(millis))
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    noteTarget?.let { (student, existingRecord) ->
        val statusToSave = existingRecord?.statusEnum() ?: AttendanceStatus.IZIN
        AttendanceNoteDialog(
            studentName = student.fullName,
            statusLabel = statusToSave.label,
            initialNote = existingRecord?.note.orEmpty(),
            onDismiss = { noteTarget = null },
            onSave = { note ->
                onSetStatus(student, statusToSave, note, existingRecord != null)
                noteTarget = null
            },
        )
    }
}

@Composable
private fun StudentRollCallCard(
    student: Student,
    record: AttendanceRecord?,
    onSelectStatus: (AttendanceStatus) -> Unit,
    onEditNote: () -> Unit,
) {
    val selectedStatus = record?.statusEnum()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roll_call_card_${student.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                StudentAvatar(
                    fullName = student.fullName,
                    genderCode = student.gender,
                    status = selectedStatus,
                    size = 42.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        if (student.nis.isNotBlank()) add(student.nis)
                        add(if (student.gender == "P") "Perempuan" else "Laki-laki")
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                IconButton(
                    onClick = onEditNote,
                    modifier = Modifier.testTag("note_button_${student.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = stringResource(R.string.cd_add_note),
                        tint = if (!record?.note.isNullOrBlank()) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (!record?.note.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Catatan: ${record.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AttendanceStatus.entries.forEach { st ->
                    StatusPillButton(
                        status = st,
                        selected = selectedStatus == st,
                        onClick = { onSelectStatus(st) },
                        modifier = Modifier.weight(1f),
                        testTag = "pill_${student.id}_${st.code.lowercase()}",
                    )
                }
            }
        }
    }
}
