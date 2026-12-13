package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArrivalStatus
import com.example.data.AttendanceRecord
import com.example.data.EmployeeProfile
import com.example.data.LeaveRequest
import com.example.data.LeaveRequestStatus
import com.example.data.LocationHelper
import com.example.data.SessionStatus
import com.example.data.WorkMode
import com.example.ui.AttendanceViewModel
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@Composable
fun HomeScreen(
    viewModel: AttendanceViewModel,
    profileState: UiState<EmployeeProfile?>,
    attendancesState: UiState<List<AttendanceRecord>>,
    leaveRequestsState: UiState<List<LeaveRequest>>,
    currentTimeMillis: Long,
    isSubmitting: Boolean,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedMode by rememberSaveable { mutableStateOf(WorkMode.WFO) }
    var noteText by rememberSaveable { mutableStateOf("") }
    var hasLocationPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasLocationPermission = grants.values.any { it }
    }

    val profile = (profileState as? UiState.Success)?.data
    val attendances = (attendancesState as? UiState.Success)?.data.orEmpty()
    val leaveRequests = (leaveRequestsState as? UiState.Success)?.data.orEmpty()

    val todayKey = viewModel.formatDateKey(currentTimeMillis)
    val todayRecord = attendances.firstOrNull { it.dateKey == todayKey }
    val monthPrefix = todayKey.take(7)
    val monthlyAttendances = attendances.filter { it.dateKey.startsWith(monthPrefix) }
    val monthlyPresentCount = monthlyAttendances.size
    val monthlyLateCount = monthlyAttendances.count { it.parsedArrivalStatus == ArrivalStatus.TERLAMBAT }
    val usedAnnualLeaveDays = leaveRequests
        .filter {
            (it.parsedRequestStatus == LeaveRequestStatus.DIAJUKAN ||
                it.parsedRequestStatus == LeaveRequestStatus.DISETUJUI) &&
                it.leaveType == "CUTI_TAHUNAN"
        }
        .sumOf { it.totalDays }
    val remainingLeaveQuota = ((profile?.annualLeaveQuota ?: 12L) - usedAnnualLeaveDays).coerceAtLeast(0L)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            shadowElevation = 1.dp,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_brand_logo),
                                contentDescription = stringResource(R.string.cd_brand_logo),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(5.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${viewModel.formatGreeting(currentTimeMillis)},",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = profile?.fullName ?: "Karyawan PTS_HRIS",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${profile?.shiftStart ?: "08:30"} - ${profile?.shiftEnd ?: "17:30"}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            // Live Clock & Check-In / Check-Out Hero Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                        MaterialTheme.colorScheme.surface,
                                    )
                                )
                            )
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = viewModel.formatDisplayDate(currentTimeMillis),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            AttendanceStatusBadge(todayRecord = todayRecord)
                        }

                        Text(
                            text = viewModel.formatLiveClock(currentTimeMillis),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (todayRecord == null) {
                            Text(
                                text = "Pilih mode kerja sebelum absen masuk:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WorkMode.entries.forEach { mode ->
                                    val selected = selectedMode == mode
                                    val tag = when (mode) {
                                        WorkMode.WFO -> "work_mode_wfo"
                                        WorkMode.WFH -> "work_mode_wfh"
                                        WorkMode.DINAS -> "work_mode_dinas"
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedMode = mode },
                                        label = { Text(mode.shortLabel) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = when (mode) {
                                                    WorkMode.WFO -> Icons.Filled.Apartment
                                                    WorkMode.WFH -> Icons.Filled.HomeWork
                                                    WorkMode.DINAS -> Icons.Filled.DirectionsCar
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                        modifier = Modifier.testTag(tag),
                                    )
                                }
                            }
                        } else {
                            TodaySessionSummaryBox(
                                todayRecord = todayRecord,
                                currentTimeMillis = currentTimeMillis,
                                viewModel = viewModel,
                            )
                        }

                        AnimatedVisibility(
                            visible = todayRecord == null || todayRecord.parsedSessionStatus == SessionStatus.AKTIF
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                AssistChip(
                                    onClick = {
                                        if (!hasLocationPermission) {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                                )
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (hasLocationPermission) {
                                                "GPS Aktif — Lokasi dicatat otomatis"
                                            } else {
                                                "Aktifkan izin GPS (opsional)"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (hasLocationPermission) {
                                                Icons.Filled.LocationOn
                                            } else {
                                                Icons.Outlined.LocationOff
                                            },
                                            contentDescription = null,
                                            tint = if (hasLocationPermission) StatusSuccess else MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("location_permission_chip"),
                                )

                                OutlinedTextField(
                                    value = noteText,
                                    onValueChange = { if (it.length <= 200) noteText = it },
                                    label = {
                                        Text(
                                            if (todayRecord == null) "Catatan masuk (opsional)"
                                            else "Ringkasan pekerjaan / catatan pulang (opsional)"
                                        )
                                    },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("attendance_note_input"),
                                )
                            }
                        }

                        when {
                            todayRecord == null -> {
                                Button(
                                    onClick = {
                                        val noteToSave = noteText
                                        noteText = ""
                                        viewModel.performCheckIn(
                                            context = context,
                                            workMode = selectedMode,
                                            note = noteToSave,
                                            shiftStart = profile?.shiftStart ?: "08:30",
                                        )
                                    },
                                    enabled = !isSubmitting,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .testTag("check_in_button"),
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.5.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Login,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.action_check_in),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                    }
                                }
                            }

                            todayRecord.parsedSessionStatus == SessionStatus.AKTIF -> {
                                Button(
                                    onClick = {
                                        val noteToSave = noteText
                                        noteText = ""
                                        viewModel.performCheckOut(
                                            context = context,
                                            todayRecord = todayRecord,
                                            note = noteToSave,
                                        )
                                    },
                                    enabled = !isSubmitting,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .testTag("check_out_button"),
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = MaterialTheme.colorScheme.onTertiary,
                                            strokeWidth = 2.5.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.action_check_out),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                    }
                                }
                            }

                            else -> {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = StatusSuccessContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = StatusSuccess,
                                        )
                                        Text(
                                            text = "Absensi hari ini sudah lengkap. Terima kasih atas kerja keras Anda!",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusSuccess,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Monthly KPI Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiMiniCard(
                        label = "Hadir Bulan Ini",
                        value = "$monthlyPresentCount hari",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMiniCard(
                        label = "Terlambat",
                        value = "$monthlyLateCount kali",
                        accent = if (monthlyLateCount > 0) StatusWarning else StatusSuccess,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMiniCard(
                        label = "Sisa Cuti",
                        value = "$remainingLeaveQuota hari",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Recent Attendance Preview
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Aktivitas Terbaru",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (attendances.isNotEmpty()) {
                        androidx.compose.material3.TextButton(onClick = onNavigateToHistory) {
                            Text("Lihat Semua")
                        }
                    }
                }
            }

            if (attendancesState is UiState.Loading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (attendancesState is UiState.Error) {
                item {
                    Surface(
                        color = StatusErrorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = attendancesState.message,
                            color = StatusError,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else if (attendances.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Belum Ada Catatan Absensi",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Tekan tombol Absen Masuk di atas untuk mulai mencatat kehadiran hari ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(attendances.take(3), key = { it.dateKey }) { record ->
                    AttendanceCompactCard(
                        record = record,
                        readableDate = viewModel.formatDateKeyToReadable(record.dateKey),
                        durationLabel = viewModel.formatDurationMinutes(record.workDurationMinutes),
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceStatusBadge(todayRecord: AttendanceRecord?) {
    val (label, bgColor, fgColor) = when {
        todayRecord == null -> Triple(
            "Belum Absen",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        todayRecord.parsedSessionStatus == SessionStatus.AKTIF -> Triple(
            "Sedang Bekerja",
            StatusWarningContainer,
            StatusWarning,
        )
        else -> Triple(
            "Selesai Hari Ini",
            StatusSuccessContainer,
            StatusSuccess,
        )
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(fgColor, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun TodaySessionSummaryBox(
    todayRecord: AttendanceRecord,
    currentTimeMillis: Long,
    viewModel: AttendanceViewModel,
) {
    val liveElapsedMinutes = if (todayRecord.parsedSessionStatus == SessionStatus.AKTIF) {
        ((currentTimeMillis - todayRecord.checkInEpochMs) / 60_000L).coerceAtLeast(0L)
    } else {
        todayRecord.workDurationMinutes
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Masuk (${todayRecord.parsedWorkMode.shortLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = todayRecord.checkInTimeText,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Pulang",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = todayRecord.checkOutTimeText ?: "--:--",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Durasi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = viewModel.formatDurationMinutes(liveElapsedMinutes),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
fun AttendanceCompactCard(
    record: AttendanceRecord,
    readableDate: String,
    durationLabel: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val arrivalIsLate = record.parsedArrivalStatus == ArrivalStatus.TERLAMBAT
    val badgeBg = if (arrivalIsLate) StatusWarningContainer else StatusSuccessContainer
    val badgeFg = if (arrivalIsLate) StatusWarning else StatusSuccess

    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = readableDate,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${record.parsedWorkMode.shortLabel} • ${record.checkInLocation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg,
                ) {
                    Text(
                        text = record.parsedArrivalStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "${record.checkInTimeText} - ${record.checkOutTimeText ?: "Aktif"}",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (record.parsedSessionStatus == SessionStatus.SELESAI) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
