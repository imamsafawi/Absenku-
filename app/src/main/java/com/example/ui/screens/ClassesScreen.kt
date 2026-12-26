package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.data.model.UiState
import com.example.ui.components.AddEditStudentDialog
import com.example.ui.components.BulkAddStudentsDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.EmptyClassroomState
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudentDetailBottomSheet
import com.example.ui.components.classAccentColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.DateAndShareUtils

@Composable
fun ClassesScreen(
    classesState: UiState<List<SchoolClass>>,
    onAddClass: () -> Unit,
    onEditClass: (SchoolClass) -> Unit,
    onDeleteClass: (SchoolClass) -> Unit,
    onOpenClassDetail: (SchoolClass) -> Unit,
) {
    val classes = (classesState as? UiState.Success)?.data.orEmpty()

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            item {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    Text(
                        text = "Daftar Kelas",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Kelola kelas dan daftar siswa Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                    item { ErrorStateBanner(classesState.message) }
                }
                is UiState.Success -> {
                    if (classes.isEmpty()) {
                        item {
                            EmptyClassroomState(
                                title = "Belum Ada Kelas",
                                subtitle = "Tambahkan kelas seperti VII-A atau X IPA 1 untuk mulai menyusun daftar siswa.",
                                actionLabel = stringResource(R.string.btn_add_class),
                                onAction = onAddClass,
                                actionTestTag = "classes_empty_add_button",
                            )
                        }
                    } else {
                        items(classes, key = { it.id }) { sc ->
                            ClassListRowCard(
                                schoolClass = sc,
                                onClick = { onOpenClassDetail(sc) },
                                onEdit = { onEditClass(sc) },
                                onDelete = { onDeleteClass(sc) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassListRowCard(
    schoolClass: SchoolClass,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = classAccentColor(schoolClass.colorIndex)
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("class_row_${schoolClass.id}")
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
        ) {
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
                val meta = buildList {
                    if (schoolClass.subject.isNotBlank()) add(schoolClass.subject)
                    if (schoolClass.academicYear.isNotBlank()) add(schoolClass.academicYear)
                }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${schoolClass.studentCount} siswa terdaftar",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = accent,
                )
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("class_menu_${schoolClass.id}"),
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Kelas") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus Kelas", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun ClassDetailScreen(
    schoolClass: SchoolClass,
    studentsState: UiState<List<Student>>,
    attendanceRecords: List<AttendanceRecord>,
    onBack: () -> Unit,
    onOpenAttendance: () -> Unit,
    onAddStudent: (fullName: String, nis: String, gender: StudentGender, phone: String) -> Unit,
    onBulkAddStudents: (rawText: String, defaultGender: StudentGender, currentCount: Int) -> Unit,
    onUpdateStudent: (studentId: String, fullName: String, nis: String, gender: StudentGender, phone: String) -> Unit,
    onDeleteStudent: (Student) -> Unit,
) {
    BackHandler(onBack = onBack)

    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val accent = classAccentColor(schoolClass.colorIndex)

    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var detailStudent by remember { mutableStateOf<Student?>(null) }
    var deletingStudent by remember { mutableStateOf<Student?>(null) }

    val filteredStudents = remember(students, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) students
        else students.filter {
            it.fullName.lowercase().contains(q) || it.nis.lowercase().contains(q)
        }
    }

    val countsByStudentId = remember(attendanceRecords) {
        attendanceRecords.groupBy { it.studentId }
            .mapValues { (_, list) -> DateAndShareUtils.countRecords(list) }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("class_detail_back_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schoolClass.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        if (schoolClass.subject.isNotBlank()) add(schoolClass.subject)
                        add("${students.size} siswa")
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = onOpenAttendance,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("class_detail_start_attendance_button"),
                ) {
                    Icon(Icons.Rounded.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Absen")
                }
                Spacer(Modifier.width(8.dp))
            }

            // Quick Actions Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_student_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_add_student))
                }
                OutlinedButton(
                    onClick = { showBulkDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("bulk_add_students_button"),
                ) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_bulk_add))
                }
            }

            if (students.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama atau NIS…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("class_detail_search_input"),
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
                    if (students.isEmpty()) {
                        EmptyClassroomState(
                            title = "Daftar Siswa Masih Kosong",
                            subtitle = "Tambahkan siswa satu per satu atau tempel banyak nama sekaligus untuk mempercepat persiapan kelas.",
                            actionLabel = stringResource(R.string.btn_bulk_add),
                            onAction = { showBulkDialog = true },
                            actionTestTag = "class_detail_empty_bulk_button",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filteredStudents, key = { it.id }) { student ->
                                val stCounts = countsByStudentId[student.id]
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("student_item_${student.id}")
                                        .clickable { detailStudent = student },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp),
                                    ) {
                                        StudentAvatar(
                                            fullName = student.fullName,
                                            genderCode = student.gender,
                                            size = 42.dp,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = student.fullName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = buildList {
                                                if (student.nis.isNotBlank()) add("NIS ${student.nis}")
                                                add(student.gender)
                                            }.joinToString(" • ")
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (stCounts != null && stCounts.totalRecorded > 0) {
                                            Surface(
                                                color = accent.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(99.dp),
                                            ) {
                                                Text(
                                                    text = "${stCounts.attendancePercent}%",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditStudentDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, nis, gender, phone ->
                onAddStudent(name, nis, gender, phone)
                showAddDialog = false
            },
        )
    }

    if (showBulkDialog) {
        BulkAddStudentsDialog(
            onDismiss = { showBulkDialog = false },
            onConfirm = { rawText, gender ->
                onBulkAddStudents(rawText, gender, students.size)
                showBulkDialog = false
            },
        )
    }

    editingStudent?.let { student ->
        AddEditStudentDialog(
            initialStudent = student,
            onDismiss = { editingStudent = null },
            onConfirm = { name, nis, gender, phone ->
                onUpdateStudent(student.id, name, nis, gender, phone)
                editingStudent = null
            },
        )
    }

    detailStudent?.let { student ->
        val logs = attendanceRecords.filter { it.studentId == student.id }
        StudentDetailBottomSheet(
            student = student,
            records = logs,
            onDismiss = { detailStudent = null },
            onEdit = { editingStudent = student },
            onDelete = { deletingStudent = student },
        )
    }

    deletingStudent?.let { student ->
        DeleteConfirmDialog(
            title = "Hapus Siswa?",
            message = "Apakah Anda yakin ingin menghapus ${student.fullName} dari kelas ${schoolClass.name}?",
            onDismiss = { deletingStudent = null },
            onConfirm = {
                onDeleteStudent(student)
                deletingStudent = null
            },
        )
    }
}
