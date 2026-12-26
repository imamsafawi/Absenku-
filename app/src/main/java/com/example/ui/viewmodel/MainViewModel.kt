package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.AttendanceCounts
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ReportPeriod
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.data.model.TeacherProfile
import com.example.data.model.UiState
import com.example.data.repository.AttendanceRepository
import com.example.util.DateAndShareUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppEvent {
    data class ShowMessage(val message: String) : AppEvent
    data class ShowError(val message: String) : AppEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: AttendanceRepository,
    val currentUserId: String,
    defaultDisplayName: String,
) : ViewModel() {

    private val _events = Channel<AppEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _selectedClassId = MutableStateFlow<String?>(null)
    val selectedClassId: StateFlow<String?> = _selectedClassId.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(DateAndShareUtils.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedPeriod = MutableStateFlow(ReportPeriod.MONTH)
    val selectedPeriod: StateFlow<ReportPeriod> = _selectedPeriod.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val teacherProfileState: StateFlow<UiState<TeacherProfile?>> =
        repository.observeTeacherProfile(currentUserId)
            .toUiState("Gagal memuat profil guru")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val classesState: StateFlow<UiState<List<SchoolClass>>> =
        repository.observeClasses(currentUserId)
            .toUiState("Gagal memuat daftar kelas")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val activeClassId: StateFlow<String?> = combine(
        classesState,
        _selectedClassId,
    ) { state, selected ->
        val classes = (state as? UiState.Success)?.data.orEmpty()
        when {
            selected != null && classes.any { it.id == selected } -> selected
            else -> classes.firstOrNull()?.id
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
    )

    val studentsState: StateFlow<UiState<List<Student>>> = activeClassId
        .flatMapLatest { classId ->
            if (classId.isNullOrBlank()) {
                flowOf<UiState<List<Student>>>(UiState.Success(emptyList()))
            } else {
                repository.observeStudents(currentUserId, classId)
                    .toUiState("Gagal memuat daftar siswa")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val attendanceRecordsState: StateFlow<UiState<List<AttendanceRecord>>> = activeClassId
        .flatMapLatest { classId ->
            if (classId.isNullOrBlank()) {
                flowOf<UiState<List<AttendanceRecord>>>(UiState.Success(emptyList()))
            } else {
                repository.observeClassAttendance(currentUserId, classId)
                    .toUiState("Gagal memuat catatan absensi")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    // Today's live attendance counts per class for Beranda dashboard
    val todaySummaryByClass: StateFlow<Map<String, AttendanceCounts>> = classesState
        .flatMapLatest { state ->
            val classes = (state as? UiState.Success)?.data.orEmpty()
            if (classes.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val today = DateAndShareUtils.todayKey()
                val flows = classes.map { schoolClass ->
                    repository.observeClassAttendanceForDate(currentUserId, schoolClass.id, today)
                        .map { records -> schoolClass.id to DateAndShareUtils.countRecords(records) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing today summary for ${schoolClass.id}", firestoreError ?: error)
                            emit(schoolClass.id to AttendanceCounts())
                        }
                }
                combine(flows) { pairs -> pairs.toMap() }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap(),
        )

    init {
        viewModelScope.launch {
            repository.ensureTeacherProfile(defaultDisplayName)
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(friendlyErrorMessage(rootError, fallbackError)))
            }

    fun selectClass(classId: String) {
        _selectedClassId.value = classId
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun shiftDate(deltaDays: Int) {
        _selectedDateKey.value = DateAndShareUtils.shiftDateKey(_selectedDateKey.value, deltaDays)
    }

    fun selectToday() {
        _selectedDateKey.value = DateAndShareUtils.todayKey()
    }

    fun selectPeriod(period: ReportPeriod) {
        _selectedPeriod.value = period
    }

    fun updateProfile(displayName: String, schoolName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateTeacherProfile(displayName, schoolName)
            _isBusy.value = false
            result.onSuccess {
                _events.send(AppEvent.ShowMessage("Profil berhasil diperbarui"))
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menyimpan profil")))
            }
        }
    }

    fun createClass(
        name: String,
        subject: String,
        academicYear: String,
        colorIndex: Int,
        onSuccess: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addClass(name, subject, academicYear, colorIndex)
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedClassId.value = id
                _events.send(AppEvent.ShowMessage("Kelas $name berhasil ditambahkan"))
                onSuccess(id)
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menambah kelas")))
            }
        }
    }

    fun updateClass(
        classId: String,
        name: String,
        subject: String,
        academicYear: String,
        colorIndex: Int,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateClass(classId, name, subject, academicYear, colorIndex)
            _isBusy.value = false
            result.onSuccess {
                _events.send(AppEvent.ShowMessage("Kelas berhasil diperbarui"))
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal memperbarui kelas")))
            }
        }
    }

    fun deleteClass(classId: String, className: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteClass(classId)
            _isBusy.value = false
            result.onSuccess {
                if (_selectedClassId.value == classId) _selectedClassId.value = null
                _events.send(AppEvent.ShowMessage("Kelas $className dihapus"))
                onDeleted()
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menghapus kelas")))
            }
        }
    }

    fun addStudent(
        classId: String,
        fullName: String,
        nis: String,
        gender: StudentGender,
        guardianPhone: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addStudent(classId, fullName, nis, gender, guardianPhone)
            _isBusy.value = false
            result.onSuccess {
                _events.send(AppEvent.ShowMessage("$fullName ditambahkan"))
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menambah siswa")))
            }
        }
    }

    fun addStudentsBulk(
        classId: String,
        rawText: String,
        defaultGender: StudentGender,
        currentCount: Int,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val lines = rawText.lines()
            val result = repository.addStudentsBulk(classId, lines, defaultGender, currentCount)
            _isBusy.value = false
            result.onSuccess { added ->
                _events.send(AppEvent.ShowMessage("$added siswa berhasil ditambahkan"))
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menambah daftar siswa")))
            }
        }
    }

    fun updateStudent(
        classId: String,
        studentId: String,
        fullName: String,
        nis: String,
        gender: StudentGender,
        guardianPhone: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateStudent(classId, studentId, fullName, nis, gender, guardianPhone)
            _isBusy.value = false
            result.onSuccess {
                _events.send(AppEvent.ShowMessage("Data siswa diperbarui"))
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal memperbarui data siswa")))
            }
        }
    }

    fun deleteStudent(classId: String, student: Student) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteStudent(classId, student.id)
            _isBusy.value = false
            result.onSuccess {
                _events.send(AppEvent.ShowMessage("${student.fullName} dihapus"))
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menghapus siswa")))
            }
        }
    }

    fun setAttendanceStatus(
        classId: String,
        student: Student,
        dateKey: String,
        status: AttendanceStatus,
        note: String,
        existsAlready: Boolean,
    ) {
        viewModelScope.launch {
            val result = repository.saveAttendance(
                classId = classId,
                student = student,
                dateKey = dateKey,
                status = status,
                note = note,
                existsAlready = existsAlready,
            )
            result.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menyimpan absensi")))
            }
        }
    }

    fun markAllPresent(
        classId: String,
        students: List<Student>,
        dateKey: String,
        existingByStudentId: Map<String, AttendanceRecord>,
    ) {
        if (students.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.markAllPresent(classId, students, dateKey, existingByStudentId)
            _isBusy.value = false
            result.onSuccess {
                _events.send(AppEvent.ShowMessage("Semua siswa ditandai Hadir"))
            }.onFailure { e ->
                _events.send(AppEvent.ShowError(friendlyErrorMessage(e, "Gagal menandai semua hadir")))
            }
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
