package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminMember
import com.example.data.ArrivalStatus
import com.example.data.AttendanceRecord
import com.example.data.AttendanceRepository
import com.example.data.EmployeeProfile
import com.example.data.LeaveRequest
import com.example.data.LeaveRequestStatus
import com.example.data.LeaveType
import com.example.data.LocationHelper
import com.example.data.WorkMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActionBanner(
    val message: String,
    val isError: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val currentUserId: String,
    private val userDisplayName: String?,
    private val userEmail: String?,
    private val isEmailVerified: Boolean,
) : ViewModel() {

    private val localeId = Locale.forLanguageTag("id-ID")

    private val _currentTimeMillis = MutableStateFlow(System.currentTimeMillis())
    val currentTimeMillis: StateFlow<Long> = _currentTimeMillis.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _actionBanner = MutableStateFlow<ActionBanner?>(null)
    val actionBanner: StateFlow<ActionBanner?> = _actionBanner.asStateFlow()

    val isAdmin: StateFlow<Boolean> = repository.observeIsAdmin(
        userId = currentUserId,
        email = userEmail,
        isEmailVerified = isEmailVerified,
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = isEmailVerified && userEmail.equals(
            AttendanceRepository.BOOTSTRAPPED_ADMIN_EMAIL,
            ignoreCase = true,
        ),
    )

    val profileState: StateFlow<UiState<EmployeeProfile?>> = repository.observeProfile(currentUserId)
        .map<EmployeeProfile?, UiState<EmployeeProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat profil karyawan"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val attendancesState: StateFlow<UiState<List<AttendanceRecord>>> = repository.observeAttendances(currentUserId)
        .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing attendances", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat riwayat absensi"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val leaveRequestsState: StateFlow<UiState<List<LeaveRequest>>> = repository.observeLeaveRequests(currentUserId)
        .map<List<LeaveRequest>, UiState<List<LeaveRequest>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing leave requests", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat pengajuan izin"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    // Admin-gated StateFlows (listeners attach ONLY when isAdmin == true)
    val allEmployeesState: StateFlow<UiState<List<EmployeeProfile>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllEmployees()
                .map<List<EmployeeProfile>, UiState<List<EmployeeProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Gagal memuat data karyawan"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val allAttendancesState: StateFlow<UiState<List<AttendanceRecord>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllAttendances()
                .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Gagal memuat rekap absensi"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val allLeaveRequestsState: StateFlow<UiState<List<LeaveRequest>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllLeaveRequests()
                .map<List<LeaveRequest>, UiState<List<LeaveRequest>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Gagal memuat daftar pengajuan"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val allAdminsState: StateFlow<UiState<List<AdminMember>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllAdmins()
                .map<List<AdminMember>, UiState<List<AdminMember>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Gagal memuat daftar admin"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(currentUserId, userDisplayName, userEmail)
        }
        viewModelScope.launch {
            while (true) {
                _currentTimeMillis.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    fun dismissBanner() {
        _actionBanner.value = null
    }

    fun todayDateKey(): String = formatDateKey(_currentTimeMillis.value)

    fun formatDateKey(epochMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatDisplayDate(epochMs: Long): String {
        val fmt = SimpleDateFormat("EEEE, dd MMMM yyyy", localeId)
        return fmt.format(Date(epochMs))
    }

    fun formatDateKeyToReadable(dateKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = parser.parse(dateKey) ?: return dateKey
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy", localeId)
            fmt.format(parsed)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatLiveClock(epochMs: Long): String {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatShortTime(epochMs: Long): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatGreeting(epochMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> "Selamat Pagi"
            in 11..14 -> "Selamat Siang"
            in 15..17 -> "Selamat Sore"
            else -> "Selamat Malam"
        }
    }

    fun formatDurationMinutes(minutes: Long): String {
        val hours = minutes / 60
        val mins = minutes % 60
        return if (hours > 0) "${hours}j ${mins}m" else "${mins}m"
    }

    fun computeArrivalStatus(checkInEpochMs: Long, shiftStart: String): ArrivalStatus {
        val parts = shiftStart.split(":")
        val shiftHour = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val shiftMin = parts.getOrNull(1)?.toIntOrNull() ?: 30
        val shiftMinutesOfDay = shiftHour * 60 + shiftMin + 15

        val cal = Calendar.getInstance().apply { timeInMillis = checkInEpochMs }
        val currentMinutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return if (currentMinutesOfDay <= shiftMinutesOfDay) {
            ArrivalStatus.TEPAT_WAKTU
        } else {
            ArrivalStatus.TERLAMBAT
        }
    }

    fun performCheckIn(
        context: Context,
        workMode: WorkMode,
        note: String,
        shiftStart: String,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val nowMs = System.currentTimeMillis()
            val dateKey = formatDateKey(nowMs)
            val timeText = formatShortTime(nowMs)
            val arrivalStatus = computeArrivalStatus(nowMs, shiftStart)
            val locationText = LocationHelper.resolveAttendanceLocation(context, workMode)

            val result = repository.checkIn(
                userId = currentUserId,
                dateKey = dateKey,
                workMode = workMode,
                arrivalStatus = arrivalStatus,
                checkInTimeText = timeText,
                checkInEpochMs = nowMs,
                checkInLocation = locationText,
                checkInNote = note,
            )
            _isSubmitting.value = false
            _actionBanner.value = if (result.isSuccess) {
                ActionBanner("Absen masuk tercatat pada $timeText (${arrivalStatus.label}).", false)
            } else {
                ActionBanner(
                    result.exceptionOrNull()?.localizedMessage ?: "Gagal mencatat absen masuk.",
                    true,
                )
            }
        }
    }

    fun performCheckOut(
        context: Context,
        todayRecord: AttendanceRecord,
        note: String,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val nowMs = System.currentTimeMillis()
            val timeText = formatShortTime(nowMs)
            val locationText = LocationHelper.resolveAttendanceLocation(context, todayRecord.parsedWorkMode)
            val durationMinutes = ((nowMs - todayRecord.checkInEpochMs) / 60_000L).coerceIn(0L, 1440L)

            val result = repository.checkOut(
                userId = currentUserId,
                dateKey = todayRecord.dateKey,
                checkOutTimeText = timeText,
                checkOutEpochMs = nowMs,
                checkOutLocation = locationText,
                checkOutNote = note,
                workDurationMinutes = durationMinutes,
            )
            _isSubmitting.value = false
            _actionBanner.value = if (result.isSuccess) {
                ActionBanner(
                    "Absen pulang tercatat pada $timeText (${formatDurationMinutes(durationMinutes)}).",
                    false,
                )
            } else {
                ActionBanner(
                    result.exceptionOrNull()?.localizedMessage ?: "Gagal mencatat absen pulang.",
                    true,
                )
            }
        }
    }

    fun submitLeaveRequest(
        leaveType: LeaveType,
        startDateKey: String,
        totalDays: Long,
        reason: String,
        onSuccess: () -> Unit,
    ) {
        if (_isSubmitting.value) return
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            _actionBanner.value = ActionBanner("Alasan izin minimal 3 karakter.", true)
            return
        }
        val endDateKey = computeEndDateKey(startDateKey, totalDays)
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitLeaveRequest(
                userId = currentUserId,
                leaveType = leaveType,
                startDateKey = startDateKey,
                endDateKey = endDateKey,
                totalDays = totalDays,
                reason = cleanReason,
            )
            _isSubmitting.value = false
            if (result.isSuccess) {
                _actionBanner.value = ActionBanner("Pengajuan ${leaveType.label} berhasil dikirim.", false)
                onSuccess()
            } else {
                _actionBanner.value = ActionBanner(
                    result.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim pengajuan izin.",
                    true,
                )
            }
        }
    }

    fun cancelLeaveRequest(request: LeaveRequest) {
        if (_isSubmitting.value || request.parsedRequestStatus != LeaveRequestStatus.DIAJUKAN) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.cancelLeaveRequest(currentUserId, request.id)
            _isSubmitting.value = false
            _actionBanner.value = if (result.isSuccess) {
                ActionBanner("Pengajuan telah dibatalkan.", false)
            } else {
                ActionBanner(
                    result.exceptionOrNull()?.localizedMessage ?: "Gagal membatalkan pengajuan.",
                    true,
                )
            }
        }
    }

    fun updateEmployeeProfile(
        targetUserId: String = currentUserId,
        fullName: String,
        employeeCode: String,
        department: String,
        jobTitle: String,
        shiftStart: String,
        shiftEnd: String,
        annualLeaveQuota: Long,
        onSuccess: () -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateProfile(
                targetUserId = targetUserId,
                fullName = fullName,
                employeeCode = employeeCode,
                department = department,
                jobTitle = jobTitle,
                shiftStart = shiftStart,
                shiftEnd = shiftEnd,
                annualLeaveQuota = annualLeaveQuota,
            )
            _isSubmitting.value = false
            if (result.isSuccess) {
                _actionBanner.value = ActionBanner("Data karyawan berhasil diperbarui.", false)
                onSuccess()
            } else {
                _actionBanner.value = ActionBanner(
                    result.exceptionOrNull()?.localizedMessage ?: "Gagal memperbarui data karyawan.",
                    true,
                )
            }
        }
    }

    fun reviewLeaveRequest(
        request: LeaveRequest,
        approve: Boolean,
        adminNote: String,
        onSuccess: () -> Unit,
    ) {
        if (_isSubmitting.value) return
        val newStatus = if (approve) LeaveRequestStatus.DISETUJUI else LeaveRequestStatus.DITOLAK
        val reviewer = userEmail ?: userDisplayName ?: "Admin HRD"
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.reviewLeaveRequest(
                targetUserId = request.userId,
                requestId = request.id,
                newStatus = newStatus,
                adminNote = adminNote,
                reviewedBy = reviewer,
            )
            _isSubmitting.value = false
            if (result.isSuccess) {
                _actionBanner.value = ActionBanner(
                    "Pengajuan telah ${newStatus.label.lowercase()}.",
                    false,
                )
                onSuccess()
            } else {
                _actionBanner.value = ActionBanner(
                    result.exceptionOrNull()?.localizedMessage ?: "Gagal memproses persetujuan.",
                    true,
                )
            }
        }
    }

    fun toggleAdminRole(
        employee: EmployeeProfile,
        grantAdmin: Boolean,
        onSuccess: () -> Unit,
    ) {
        if (_isSubmitting.value) return
        val actor = userEmail ?: userDisplayName ?: "Admin HRD"
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.setEmployeeAdminRole(
                targetUserId = employee.userId,
                targetEmail = employee.email,
                grantAdmin = grantAdmin,
                addedBy = actor,
            )
            _isSubmitting.value = false
            if (result.isSuccess) {
                val msg = if (grantAdmin) {
                    "${employee.fullName} ditambahkan sebagai Admin."
                } else {
                    "Akses Admin ${employee.fullName} dicabut."
                }
                _actionBanner.value = ActionBanner(msg, false)
                onSuccess()
            } else {
                _actionBanner.value = ActionBanner(
                    result.exceptionOrNull()?.localizedMessage ?: "Gagal mengubah akses admin.",
                    true,
                )
            }
        }
    }

    private fun computeEndDateKey(startDateKey: String, totalDays: Long): String {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val start = fmt.parse(startDateKey) ?: return startDateKey
            val cal = Calendar.getInstance().apply {
                time = start
                add(Calendar.DAY_OF_MONTH, (totalDays - 1).coerceAtLeast(0L).toInt())
            }
            fmt.format(cal.time)
        } catch (_: Exception) {
            startDateKey
        }
    }

    private companion object {
        const val TAG = "AttendanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
