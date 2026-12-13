package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WorkMode(val label: String, val shortLabel: String) {
    WFO("Kantor (WFO)", "WFO"),
    WFH("Rumah (WFH)", "WFH"),
    DINAS("Dinas Luar", "Dinas"),
}

enum class ArrivalStatus(val label: String) {
    TEPAT_WAKTU("Tepat Waktu"),
    TERLAMBAT("Terlambat"),
}

enum class SessionStatus(val label: String) {
    AKTIF("Sedang Bekerja"),
    SELESAI("Selesai"),
}

enum class LeaveType(val label: String) {
    CUTI_TAHUNAN("Cuti Tahunan"),
    SAKIT("Sakit"),
    IZIN("Izin Keperluan"),
}

enum class LeaveRequestStatus(val label: String) {
    DIAJUKAN("Diajukan"),
    DISETUJUI("Disetujui"),
    DITOLAK("Ditolak"),
    DIBATALKAN("Dibatalkan"),
}

inline fun <reified T : Enum<T>> safeEnumOf(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name == raw } ?: default
}

@Keep
@IgnoreExtraProperties
data class EmployeeProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val employeeCode: String = "EMP-001",
    val department: String = "Operasional",
    val jobTitle: String = "Karyawan",
    val shiftStart: String = "08:30",
    val shiftEnd: String = "17:30",
    val annualLeaveQuota: Long = 12L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val workMode: String = WorkMode.WFO.name,
    val arrivalStatus: String = ArrivalStatus.TEPAT_WAKTU.name,
    val sessionStatus: String = SessionStatus.AKTIF.name,
    val checkInTimeText: String = "",
    val checkInEpochMs: Long = 0L,
    val checkInLocation: String = "",
    val checkInNote: String? = null,
    val checkOutTimeText: String? = null,
    val checkOutEpochMs: Long? = null,
    val checkOutLocation: String? = null,
    val checkOutNote: String? = null,
    val workDurationMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedWorkMode: WorkMode
        get() = safeEnumOf(workMode, WorkMode.WFO)

    val parsedArrivalStatus: ArrivalStatus
        get() = safeEnumOf(arrivalStatus, ArrivalStatus.TEPAT_WAKTU)

    val parsedSessionStatus: SessionStatus
        get() = safeEnumOf(sessionStatus, SessionStatus.AKTIF)
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val leaveType: String = LeaveType.IZIN.name,
    val startDateKey: String = "",
    val endDateKey: String = "",
    val totalDays: Long = 1L,
    val reason: String = "",
    val requestStatus: String = LeaveRequestStatus.DIAJUKAN.name,
    val adminNote: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedLeaveType: LeaveType
        get() = safeEnumOf(leaveType, LeaveType.IZIN)

    val parsedRequestStatus: LeaveRequestStatus
        get() = safeEnumOf(requestStatus, LeaveRequestStatus.DIAJUKAN)
}

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)
