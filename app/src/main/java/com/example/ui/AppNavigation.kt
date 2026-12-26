package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.model.SchoolClass
import com.example.data.model.UiState
import com.example.data.repository.AttendanceRepository
import com.example.ui.components.AddEditClassDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.TeacherProfileDialog
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClassDetailScreen
import com.example.ui.screens.ClassesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.viewmodel.AppEvent
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    ATTENDANCE("attendance", R.string.nav_attendance, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck, "nav_attendance"),
    CLASSES("classes", R.string.nav_classes, Icons.Rounded.Class, Icons.Outlined.Class, "nav_classes"),
    REPORTS("reports", R.string.nav_reports, Icons.Rounded.Assessment, Icons.Outlined.Assessment, "nav_reports"),
}

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        // Key composition AND ViewModel by uid so switching accounts cleanly disposes old listeners
        key(user.uid) {
            AuthenticatedAppShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userDisplayName = user.displayName.orEmpty().ifBlank { "Guru" },
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = AttendanceRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = userDisplayName,
                )
            }
        },
    )

    val teacherProfileState by viewModel.teacherProfileState.collectAsStateWithLifecycle()
    val classesState by viewModel.classesState.collectAsStateWithLifecycle()
    val activeClassId by viewModel.activeClassId.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val attendanceRecordsState by viewModel.attendanceRecordsState.collectAsStateWithLifecycle()
    val todaySummaryByClass by viewModel.todaySummaryByClass.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AppEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is AppEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var openedClassDetailId by remember { mutableStateOf<String?>(null) }

    var showProfileDialog by remember { mutableStateOf(false) }
    var showAddClassDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<SchoolClass?>(null) }
    var deletingClass by remember { mutableStateOf<SchoolClass?>(null) }

    val profile = (teacherProfileState as? UiState.Success)?.data
    val classes = (classesState as? UiState.Success)?.data.orEmpty()
    val detailClass = openedClassDetailId?.let { id -> classes.firstOrNull { it.id == id } }
    val allRecords = (attendanceRecordsState as? UiState.Success)?.data.orEmpty()

    val showAddClassFab = detailClass == null && (currentTab == MainTab.HOME || currentTab == MainTab.CLASSES)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding(),
                )
            },
            contentWindowInsets = WindowInsets.safeDrawing,
            floatingActionButton = {
                if (showAddClassFab) {
                    FloatingActionButton(
                        onClick = { showAddClassDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_class"),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.btn_add_class),
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && detailClass == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    openedClassDetailId = null
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && detailClass == null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    openedClassDetailId = null
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.testTag}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (detailClass != null) {
                        ClassDetailScreen(
                            schoolClass = detailClass,
                            studentsState = studentsState,
                            attendanceRecords = allRecords,
                            onBack = { openedClassDetailId = null },
                            onOpenAttendance = {
                                viewModel.selectClass(detailClass.id)
                                openedClassDetailId = null
                                currentTab = MainTab.ATTENDANCE
                            },
                            onAddStudent = { name, nis, gender, phone ->
                                viewModel.addStudent(detailClass.id, name, nis, gender, phone)
                            },
                            onBulkAddStudents = { raw, gender, currentCount ->
                                viewModel.addStudentsBulk(detailClass.id, raw, gender, currentCount)
                            },
                            onUpdateStudent = { studentId, name, nis, gender, phone ->
                                viewModel.updateStudent(detailClass.id, studentId, name, nis, gender, phone)
                            },
                            onDeleteStudent = { student ->
                                viewModel.deleteStudent(detailClass.id, student)
                            },
                        )
                    } else {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                profile = profile,
                                fallbackName = userDisplayName,
                                classesState = classesState,
                                todaySummaryByClass = todaySummaryByClass,
                                onOpenProfile = { showProfileDialog = true },
                                onAddClass = { showAddClassDialog = true },
                                onOpenAttendanceForClass = { classId ->
                                    viewModel.selectClass(classId)
                                    currentTab = MainTab.ATTENDANCE
                                },
                                onOpenClassDetail = { classId ->
                                    viewModel.selectClass(classId)
                                    openedClassDetailId = classId
                                },
                                onSeeAllClasses = { currentTab = MainTab.CLASSES },
                            )

                            MainTab.ATTENDANCE -> AttendanceScreen(
                                schoolName = profile?.schoolName.orEmpty(),
                                classesState = classesState,
                                activeClassId = activeClassId,
                                selectedDateKey = selectedDateKey,
                                studentsState = studentsState,
                                attendanceRecordsState = attendanceRecordsState,
                                onSelectClass = viewModel::selectClass,
                                onShiftDate = viewModel::shiftDate,
                                onSelectDate = viewModel::selectDate,
                                onSelectToday = viewModel::selectToday,
                                onSetStatus = { student, status, note, exists ->
                                    activeClassId?.let { classId ->
                                        viewModel.setAttendanceStatus(
                                            classId = classId,
                                            student = student,
                                            dateKey = selectedDateKey,
                                            status = status,
                                            note = note,
                                            existsAlready = exists,
                                        )
                                    }
                                },
                                onMarkAllPresent = { students, existingMap ->
                                    activeClassId?.let { classId ->
                                        viewModel.markAllPresent(
                                            classId = classId,
                                            students = students,
                                            dateKey = selectedDateKey,
                                            existingByStudentId = existingMap,
                                        )
                                    }
                                },
                                onAddClass = { showAddClassDialog = true },
                                onOpenAddStudents = { classId ->
                                    viewModel.selectClass(classId)
                                    openedClassDetailId = classId
                                },
                            )

                            MainTab.CLASSES -> ClassesScreen(
                                classesState = classesState,
                                onAddClass = { showAddClassDialog = true },
                                onEditClass = { editingClass = it },
                                onDeleteClass = { deletingClass = it },
                                onOpenClassDetail = { sc ->
                                    viewModel.selectClass(sc.id)
                                    openedClassDetailId = sc.id
                                },
                            )

                            MainTab.REPORTS -> ReportsScreen(
                                schoolName = profile?.schoolName.orEmpty(),
                                classesState = classesState,
                                activeClassId = activeClassId,
                                selectedPeriod = selectedPeriod,
                                studentsState = studentsState,
                                attendanceRecordsState = attendanceRecordsState,
                                onSelectClass = viewModel::selectClass,
                                onSelectPeriod = viewModel::selectPeriod,
                                onAddClass = { showAddClassDialog = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddClassDialog) {
        AddEditClassDialog(
            onDismiss = { showAddClassDialog = false },
            onConfirm = { name, subject, year, colorIndex ->
                viewModel.createClass(name, subject, year, colorIndex)
                showAddClassDialog = false
            },
        )
    }

    editingClass?.let { sc ->
        AddEditClassDialog(
            initialClass = sc,
            onDismiss = { editingClass = null },
            onConfirm = { name, subject, year, colorIndex ->
                viewModel.updateClass(sc.id, name, subject, year, colorIndex)
                editingClass = null
            },
        )
    }

    deletingClass?.let { sc ->
        DeleteConfirmDialog(
            title = "Hapus Kelas ${sc.name}?",
            message = "Semua data siswa dan riwayat absensi di dalam kelas ini akan ikut terhapus secara permanen.",
            onDismiss = { deletingClass = null },
            onConfirm = {
                viewModel.deleteClass(sc.id, sc.name) {
                    if (openedClassDetailId == sc.id) openedClassDetailId = null
                }
                deletingClass = null
            },
        )
    }

    if (showProfileDialog) {
        TeacherProfileDialog(
            displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: userDisplayName,
            schoolName = profile?.schoolName.orEmpty(),
            email = userEmail,
            onDismiss = { showProfileDialog = false },
            onSave = { name, school ->
                viewModel.updateProfile(name, school)
                showProfileDialog = false
            },
            onSignOut = {
                showProfileDialog = false
                signOut(credentialManager = credentialManager, scope = scope)
            },
        )
    }
}
