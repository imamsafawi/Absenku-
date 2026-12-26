package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.data.model.TeacherProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun classesRef(uid: String) =
        db.collection("users").document(uid).collection("classes")

    private fun studentsRef(uid: String, classId: String) =
        classesRef(uid).document(classId).collection("students")

    private fun attendanceRef(uid: String, classId: String) =
        classesRef(uid).document(classId).collection("attendance")

    private fun <T> Flow<T>.logStreamErrors(
        uid: String,
        operationType: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // region Teacher Profile

    fun observeTeacherProfile(userId: String): Flow<TeacherProfile?> = flow {
        if (userId.isBlank()) return@flow
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        TeacherProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logStreamErrors(userId, OperationType.GET, path)
        )
    }

    suspend fun ensureTeacherProfile(defaultDisplayName: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val safeName = defaultDisplayName.trim().take(100).ifBlank { "Guru" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTeacherProfile(displayName: String, schoolName: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(100)
            val cleanSchool = schoolName.trim().take(120)
            require(cleanName.isNotEmpty()) { "Nama guru tidak boleh kosong." }
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanSchool.isNotEmpty()) payload["schoolName"] = cleanSchool
                ref.set(payload).await()
            } else {
                ref.update(
                    mapOf(
                        "displayName" to cleanName,
                        "schoolName" to cleanSchool,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // endregion

    // region Classes

    fun observeClasses(userId: String): Flow<List<SchoolClass>> = flow {
        if (userId.isBlank()) return@flow
        val path = "users/$userId/classes"
        emitAll(
            classesRef(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SchoolClass::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.name.lowercase() }
                }
                .logStreamErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun addClass(
        name: String,
        subject: String,
        academicYear: String,
        colorIndex: Int,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            val cleanSubject = subject.trim().take(80)
            val cleanYear = academicYear.trim().take(30)
            require(cleanName.isNotEmpty()) { "Nama kelas wajib diisi." }
            val ref = classesRef(uid).document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "colorIndex" to colorIndex.coerceIn(0, 5),
                "studentCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanSubject.isNotEmpty()) payload["subject"] = cleanSubject
            if (cleanYear.isNotEmpty()) payload["academicYear"] = cleanYear
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateClass(
        classId: String,
        name: String,
        subject: String,
        academicYear: String,
        colorIndex: Int,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank()) { "ID kelas tidak valid." }
            val cleanName = name.trim().take(60)
            val cleanSubject = subject.trim().take(80)
            val cleanYear = academicYear.trim().take(30)
            require(cleanName.isNotEmpty()) { "Nama kelas wajib diisi." }
            val ref = classesRef(uid).document(classId)
            path = ref.path
            ref.update(
                mapOf(
                    "name" to cleanName,
                    "subject" to cleanSubject,
                    "academicYear" to cleanYear,
                    "colorIndex" to colorIndex.coerceIn(0, 5),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClass(classId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank()) { "ID kelas tidak valid." }
            val classDoc = classesRef(uid).document(classId)
            path = classDoc.path

            // Clean up subcollections in safe chunks (<= 400 docs per batch)
            val studentDocs = studentsRef(uid, classId).get().await().documents
            val attendanceDocs = attendanceRef(uid, classId).get().await().documents
            val allRefs = studentDocs.map { it.reference } + attendanceDocs.map { it.reference }
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            classDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // endregion

    // region Students

    fun observeStudents(userId: String, classId: String): Flow<List<Student>> = flow {
        if (userId.isBlank() || classId.isBlank()) return@flow
        val path = "users/$userId/classes/$classId/students"
        emitAll(
            studentsRef(userId, classId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Student::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.fullName.lowercase() }
                }
                .logStreamErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun addStudent(
        classId: String,
        fullName: String,
        nis: String,
        gender: StudentGender,
        guardianPhone: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId/students"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank()) { "ID kelas tidak valid." }
            val cleanName = fullName.trim().take(100)
            val cleanNis = nis.trim().take(30)
            val cleanPhone = guardianPhone.trim().take(25)
            require(cleanName.isNotEmpty()) { "Nama siswa wajib diisi." }

            val classDoc = classesRef(uid).document(classId)
            val studentDoc = studentsRef(uid, classId).document()
            path = studentDoc.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "classId" to classId,
                "fullName" to cleanName,
                "gender" to gender.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanNis.isNotEmpty()) payload["nis"] = cleanNis
            if (cleanPhone.isNotEmpty()) payload["guardianPhone"] = cleanPhone

            val batch = db.batch()
            batch.set(studentDoc, payload)
            batch.update(
                classDoc,
                mapOf(
                    "studentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addStudentsBulk(
        classId: String,
        rawLines: List<String>,
        defaultGender: StudentGender,
        currentCount: Int,
    ): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId/students"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank()) { "ID kelas tidak valid." }
            val allowedRemaining = (200 - currentCount).coerceAtLeast(0)
            val parsed = rawLines
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(allowedRemaining)
                .map { line ->
                    // Support optional "NIS, Nama" or "NIS - Nama" or just "Nama"
                    val commaParts = line.split(",").map { it.trim() }
                    if (commaParts.size >= 2 && commaParts[0].length <= 30 && commaParts[0].any { it.isDigit() }) {
                        commaParts[0] to commaParts[1].take(100)
                    } else {
                        "" to line.take(100)
                    }
                }
                .filter { it.second.isNotEmpty() }

            require(parsed.isNotEmpty()) { "Tidak ada nama siswa yang valid untuk ditambahkan." }

            val classDoc = classesRef(uid).document(classId)
            val batch = db.batch()
            parsed.forEach { (nis, name) ->
                val studentDoc = studentsRef(uid, classId).document()
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "classId" to classId,
                    "fullName" to name,
                    "gender" to defaultGender.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (nis.isNotEmpty()) payload["nis"] = nis
                batch.set(studentDoc, payload)
            }
            batch.update(
                classDoc,
                mapOf(
                    "studentCount" to FieldValue.increment(parsed.size.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(parsed.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudent(
        classId: String,
        studentId: String,
        fullName: String,
        nis: String,
        gender: StudentGender,
        guardianPhone: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId/students/$studentId"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank() && studentId.isNotBlank()) { "Data siswa tidak valid." }
            val cleanName = fullName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Nama siswa wajib diisi." }
            val ref = studentsRef(uid, classId).document(studentId)
            path = ref.path
            ref.update(
                mapOf(
                    "fullName" to cleanName,
                    "nis" to nis.trim().take(30),
                    "gender" to gender.code,
                    "guardianPhone" to guardianPhone.trim().take(25),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(classId: String, studentId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId/students/$studentId"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank() && studentId.isNotBlank()) { "Data siswa tidak valid." }
            val classDoc = classesRef(uid).document(classId)
            val studentDoc = studentsRef(uid, classId).document(studentId)
            path = studentDoc.path

            val currentClassSnap = classDoc.get().await()
            val currentCount = currentClassSnap.getLong("studentCount") ?: 0L
            val nextCount = (currentCount - 1L).coerceAtLeast(0L)

            val batch = db.batch()
            batch.delete(studentDoc)
            batch.update(
                classDoc,
                mapOf(
                    "studentCount" to nextCount,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // endregion

    // region Attendance Records

    fun observeClassAttendance(userId: String, classId: String): Flow<List<AttendanceRecord>> = flow {
        if (userId.isBlank() || classId.isBlank()) return@flow
        val path = "users/$userId/classes/$classId/attendance"
        emitAll(
            attendanceRef(userId, classId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logStreamErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeClassAttendanceForDate(
        userId: String,
        classId: String,
        dateKey: String,
    ): Flow<List<AttendanceRecord>> = flow {
        if (userId.isBlank() || classId.isBlank() || dateKey.isBlank()) return@flow
        val path = "users/$userId/classes/$classId/attendance"
        emitAll(
            attendanceRef(userId, classId)
                .whereEqualTo("dateKey", dateKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logStreamErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveAttendance(
        classId: String,
        student: Student,
        dateKey: String,
        status: AttendanceStatus,
        note: String,
        existsAlready: Boolean,
    ): Result<Unit> {
        val recordId = recordIdFor(dateKey, student.id)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId/attendance/$recordId"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank() && student.id.isNotBlank()) { "Data kelas atau siswa tidak valid." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Format tanggal tidak valid." }
            val cleanNote = note.trim().take(200)
            val cleanStudentName = student.fullName.trim().take(100).ifBlank { "Siswa" }
            val docRef = attendanceRef(uid, classId).document(recordId)
            path = docRef.path

            if (existsAlready) {
                docRef.update(
                    mapOf(
                        "studentName" to cleanStudentName,
                        "status" to status.code,
                        "note" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "classId" to classId,
                    "studentId" to student.id,
                    "studentName" to cleanStudentName,
                    "dateKey" to dateKey,
                    "status" to status.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanNote.isNotEmpty()) payload["note"] = cleanNote
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existsAlready) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllPresent(
        classId: String,
        students: List<Student>,
        dateKey: String,
        existingByStudentId: Map<String, AttendanceRecord>,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/classes/$classId/attendance"
        return try {
            val uid = requireUserId()
            require(classId.isNotBlank() && students.isNotEmpty()) { "Belum ada siswa di kelas ini." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Format tanggal tidak valid." }

            students.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { student ->
                    val recordId = recordIdFor(dateKey, student.id)
                    val docRef = attendanceRef(uid, classId).document(recordId)
                    val cleanName = student.fullName.trim().take(100).ifBlank { "Siswa" }
                    val existing = existingByStudentId[student.id]
                    if (existing != null) {
                        batch.update(
                            docRef,
                            mapOf(
                                "studentName" to cleanName,
                                "status" to AttendanceStatus.HADIR.code,
                                "note" to "",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    } else {
                        batch.set(
                            docRef,
                            mapOf(
                                "userId" to uid,
                                "classId" to classId,
                                "studentId" to student.id,
                                "studentName" to cleanName,
                                "dateKey" to dateKey,
                                "status" to AttendanceStatus.HADIR.code,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // endregion

    companion object {
        private val DATE_KEY_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

        fun recordIdFor(dateKey: String, studentId: String): String =
            "${dateKey.replace("-", "")}_$studentId"
    }
}
