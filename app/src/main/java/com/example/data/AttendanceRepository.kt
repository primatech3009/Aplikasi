package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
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

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses data.")
    }

    fun observeIsAdmin(userId: String, email: String?, isEmailVerified: Boolean): Flow<Boolean> {
        if (isEmailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            return flowOf(true)
        }
        return flow {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna tidak cocok." }
            val path = "admins/$uid"
            emitAll(
                db.collection("admins").document(uid)
                    .snapshots()
                    .map { it.exists() }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(exceptionToLog, OperationType.GET, path)
                        }
                        emit(false)
                    }
            )
        }
    }

    fun observeProfile(userId: String): Flow<EmployeeProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna tidak cocok." }
        val docPath = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            EmployeeProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileInitialized(
        userId: String,
        displayName: String?,
        email: String?,
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna tidak cocok." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val cleanName = (displayName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
                    ?: "Karyawan PTS_HRIS").take(80)
                val cleanEmail = (email?.trim() ?: "").take(120)
                val empCode = "EMP-${uid.take(4).uppercase()}".take(24)
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "email" to cleanEmail,
                    "employeeCode" to empCode,
                    "department" to "Operasional",
                    "jobTitle" to "Staf Karyawan",
                    "shiftStart" to "08:30",
                    "shiftEnd" to "17:30",
                    "annualLeaveQuota" to 12L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        targetUserId: String,
        fullName: String,
        employeeCode: String,
        department: String,
        jobTitle: String,
        shiftStart: String,
        shiftEnd: String,
        annualLeaveQuota: Long,
    ): Result<Unit> {
        val docPath = "users/$targetUserId"
        return try {
            requireUserId()
            val cleanName = fullName.trim()
            val cleanCode = employeeCode.trim()
            val cleanDept = department.trim()
            val cleanTitle = jobTitle.trim()
            require(cleanName.length in 1..80) { "Nama harus diisi (maks. 80 karakter)." }
            require(cleanCode.length in 2..24) { "Kode karyawan minimal 2 karakter." }
            require(cleanDept.length in 1..50) { "Divisi harus diisi." }
            require(cleanTitle.length in 1..60) { "Jabatan harus diisi." }
            require(shiftStart.matches(Regex("^[0-2][0-9]:[0-5][0-9]$"))) { "Format jam mulai tidak valid." }
            require(shiftEnd.matches(Regex("^[0-2][0-9]:[0-5][0-9]$"))) { "Format jam selesai tidak valid." }
            require(annualLeaveQuota in 0L..60L) { "Kuota cuti harus 0–60 hari." }

            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "fullName" to cleanName,
                        "employeeCode" to cleanCode,
                        "department" to cleanDept,
                        "jobTitle" to cleanTitle,
                        "shiftStart" to shiftStart,
                        "shiftEnd" to shiftEnd,
                        "annualLeaveQuota" to annualLeaveQuota,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeAttendances(userId: String): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna tidak cocok." }
        val path = "users/$uid/attendances"
        emitAll(
            db.collection("users").document(uid).collection("attendances")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun checkIn(
        userId: String,
        dateKey: String,
        workMode: WorkMode,
        arrivalStatus: ArrivalStatus,
        checkInTimeText: String,
        checkInEpochMs: Long,
        checkInLocation: String,
        checkInNote: String?,
    ): Result<Unit> {
        val docPath = "users/$userId/attendances/$dateKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna tidak cocok." }
            require(dateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Tanggal tidak valid." }
            val cleanLocation = checkInLocation.trim().ifEmpty { "Lokasi Perangkat" }.take(120)
            val cleanNote = checkInNote?.trim()?.takeIf { it.isNotEmpty() }?.take(200)

            val payload = mapOf(
                "userId" to uid,
                "dateKey" to dateKey,
                "workMode" to workMode.name,
                "arrivalStatus" to arrivalStatus.name,
                "sessionStatus" to SessionStatus.AKTIF.name,
                "checkInTimeText" to checkInTimeText,
                "checkInEpochMs" to checkInEpochMs,
                "checkInLocation" to cleanLocation,
                "checkInNote" to cleanNote,
                "workDurationMinutes" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("users").document(uid)
                .collection("attendances").document(dateKey)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkOut(
        userId: String,
        dateKey: String,
        checkOutTimeText: String,
        checkOutEpochMs: Long,
        checkOutLocation: String,
        checkOutNote: String?,
        workDurationMinutes: Long,
    ): Result<Unit> {
        val docPath = "users/$userId/attendances/$dateKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna tidak cocok." }
            val cleanLocation = checkOutLocation.trim().ifEmpty { "Lokasi Perangkat" }.take(120)
            val cleanNote = checkOutNote?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val boundedDuration = workDurationMinutes.coerceIn(0L, 1440L)

            val payload = mapOf(
                "sessionStatus" to SessionStatus.SELESAI.name,
                "checkOutTimeText" to checkOutTimeText,
                "checkOutEpochMs" to checkOutEpochMs,
                "checkOutLocation" to cleanLocation,
                "checkOutNote" to cleanNote,
                "workDurationMinutes" to boundedDuration,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("users").document(uid)
                .collection("attendances").document(dateKey)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeLeaveRequests(userId: String): Flow<List<LeaveRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna tidak cocok." }
        val path = "users/$uid/leaveRequests"
        emitAll(
            db.collection("users").document(uid).collection("leaveRequests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaveRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitLeaveRequest(
        userId: String,
        leaveType: LeaveType,
        startDateKey: String,
        endDateKey: String,
        totalDays: Long,
        reason: String,
    ): Result<Unit> {
        var docPath = "users/$userId/leaveRequests"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna tidak cocok." }
            val cleanReason = reason.trim()
            require(cleanReason.length in 3..300) { "Alasan minimal 3 karakter dan maksimal 300 karakter." }
            require(totalDays in 1L..30L) { "Durasi pengajuan antara 1 hingga 30 hari." }
            require(startDateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Tanggal mulai tidak valid." }
            require(endDateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Tanggal selesai tidak valid." }
            require(endDateKey >= startDateKey) { "Tanggal selesai tidak boleh sebelum tanggal mulai." }

            val docRef = db.collection("users").document(uid)
                .collection("leaveRequests").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "leaveType" to leaveType.name,
                "startDateKey" to startDateKey,
                "endDateKey" to endDateKey,
                "totalDays" to totalDays,
                "reason" to cleanReason,
                "requestStatus" to LeaveRequestStatus.DIAJUKAN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelLeaveRequest(
        userId: String,
        requestId: String,
    ): Result<Unit> {
        val docPath = "users/$userId/leaveRequests/$requestId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna tidak cocok." }
            require(requestId.isNotBlank()) { "ID pengajuan tidak valid." }
            db.collection("users").document(uid)
                .collection("leaveRequests").document(requestId)
                .update(
                    mapOf(
                        "requestStatus" to LeaveRequestStatus.DIBATALKAN.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN / HRD OPERATIONS ---

    fun observeAllEmployees(): Flow<List<EmployeeProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EmployeeProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.fullName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllAttendances(): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        val path = "collectionGroup/attendances"
        emitAll(
            db.collectionGroup("attendances")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.checkInEpochMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllLeaveRequests(): Flow<List<LeaveRequest>> = flow {
        val uid = requireUserId()
        val path = "collectionGroup/leaveRequests"
        emitAll(
            db.collectionGroup("leaveRequests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaveRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllAdmins(): Flow<List<AdminMember>> = flow {
        val uid = requireUserId()
        val path = "admins"
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun reviewLeaveRequest(
        targetUserId: String,
        requestId: String,
        newStatus: LeaveRequestStatus,
        adminNote: String?,
        reviewedBy: String,
    ): Result<Unit> {
        val docPath = "users/$targetUserId/leaveRequests/$requestId"
        return try {
            requireUserId()
            require(newStatus == LeaveRequestStatus.DISETUJUI || newStatus == LeaveRequestStatus.DITOLAK) {
                "Status peninjauan tidak valid."
            }
            val cleanNote = adminNote?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val cleanReviewer = reviewedBy.trim().ifEmpty { "Admin HRD" }.take(120)

            val payload = mapOf(
                "requestStatus" to newStatus.name,
                "adminNote" to cleanNote,
                "reviewedBy" to cleanReviewer,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("users").document(targetUserId)
                .collection("leaveRequests").document(requestId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setEmployeeAdminRole(
        targetUserId: String,
        targetEmail: String,
        grantAdmin: Boolean,
        addedBy: String,
    ): Result<Unit> {
        val docPath = "admins/$targetUserId"
        return try {
            requireUserId()
            val docRef = db.collection("admins").document(targetUserId)
            if (grantAdmin) {
                val cleanEmail = targetEmail.trim().ifEmpty { "$targetUserId@hadirku.app" }.take(120)
                val cleanAddedBy = addedBy.trim().ifEmpty { "Admin HRD" }.take(120)
                docRef.set(
                    mapOf(
                        "userId" to targetUserId,
                        "email" to cleanEmail,
                        "addedBy" to cleanAddedBy,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (grantAdmin) OperationType.CREATE else OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "prima.tech3009@gmail.com"
    }
}
