package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdminMember
import com.example.data.ArrivalStatus
import com.example.data.AttendanceRecord
import com.example.data.AttendanceRepository
import com.example.data.EmployeeProfile
import com.example.data.LeaveRequest
import com.example.data.LeaveRequestStatus
import com.example.ui.AttendanceViewModel
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    viewModel: AttendanceViewModel,
    allEmployeesState: UiState<List<EmployeeProfile>>,
    allAttendancesState: UiState<List<AttendanceRecord>>,
    allLeaveRequestsState: UiState<List<LeaveRequest>>,
    allAdminsState: UiState<List<AdminMember>>,
    currentTimeMillis: Long,
    isSubmitting: Boolean,
    modifier: Modifier = Modifier,
) {
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showOnlyPendingLeaves by rememberSaveable { mutableStateOf(true) }
    var showTodayOnly by rememberSaveable { mutableStateOf(true) }

    var editingEmployee by remember { mutableStateOf<EmployeeProfile?>(null) }
    var reviewingLeave by remember { mutableStateOf<Pair<LeaveRequest, Boolean>?>(null) }

    val employees = (allEmployeesState as? UiState.Success)?.data.orEmpty()
    val attendances = (allAttendancesState as? UiState.Success)?.data.orEmpty()
    val leaveRequests = (allLeaveRequestsState as? UiState.Success)?.data.orEmpty()
    val admins = (allAdminsState as? UiState.Success)?.data.orEmpty()

    val employeeMap = remember(employees) { employees.associateBy { it.userId } }
    val adminUids = remember(admins) { admins.map { it.userId }.toSet() }
    val pendingLeaveCount = remember(leaveRequests) {
        leaveRequests.count { it.parsedRequestStatus == LeaveRequestStatus.DIAJUKAN }
    }
    val todayKey = viewModel.formatDateKey(currentTimeMillis)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_brand_logo),
                            contentDescription = stringResource(R.string.cd_brand_logo),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp),
                        )
                    }
                    Text(
                        text = "PTS_HRIS • Admin HRD",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Pantau absensi tim, setujui izin/cuti, dan atur shift karyawan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PrimaryTabRow(selectedTabIndex = selectedSubTab) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    text = { Text("Kehadiran") },
                    modifier = Modifier.testTag("admin_tab_attendance"),
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    text = {
                        Text(if (pendingLeaveCount > 0) "Izin ($pendingLeaveCount)" else "Izin")
                    },
                    modifier = Modifier.testTag("admin_tab_leaves"),
                )
                Tab(
                    selected = selectedSubTab == 2,
                    onClick = { selectedSubTab = 2 },
                    text = { Text("Karyawan (${employees.size})") },
                    modifier = Modifier.testTag("admin_tab_employees"),
                )
            }

            when (selectedSubTab) {
                0 -> AdminAttendanceTab(
                    viewModel = viewModel,
                    employees = employees,
                    employeeMap = employeeMap,
                    attendances = attendances,
                    attendancesState = allAttendancesState,
                    todayKey = todayKey,
                    showTodayOnly = showTodayOnly,
                    onToggleTodayOnly = { showTodayOnly = it },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                )
                1 -> AdminLeaveApprovalTab(
                    viewModel = viewModel,
                    employeeMap = employeeMap,
                    leaveRequests = leaveRequests,
                    leaveRequestsState = allLeaveRequestsState,
                    showOnlyPending = showOnlyPendingLeaves,
                    onTogglePending = { showOnlyPendingLeaves = it },
                    isSubmitting = isSubmitting,
                    onReviewClick = { req, approve -> reviewingLeave = req to approve },
                )
                2 -> AdminEmployeeListTab(
                    employees = employees,
                    employeesState = allEmployeesState,
                    adminUids = adminUids,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onEditClick = { editingEmployee = it },
                )
            }
        }
    }

    if (reviewingLeave != null) {
        val (req, approve) = reviewingLeave!!
        var adminNote by remember { mutableStateOf("") }
        val employeeName = employeeMap[req.userId]?.fullName ?: req.userId
        AlertDialog(
            onDismissRequest = { reviewingLeave = null },
            title = {
                Text(if (approve) "Setujui Pengajuan?" else "Tolak Pengajuan?")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$employeeName • ${req.parsedLeaveType.label} (${req.totalDays} hari)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = req.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = adminNote,
                        onValueChange = { if (it.length <= 200) adminNote = it },
                        label = { Text("Catatan admin (opsional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_review_note_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reviewLeaveRequest(
                            request = req,
                            approve = approve,
                            adminNote = adminNote,
                            onSuccess = { reviewingLeave = null },
                        )
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (approve) MaterialTheme.colorScheme.primary else StatusError,
                    ),
                    modifier = Modifier.testTag("confirm_review_button"),
                ) {
                    Text(if (approve) "Setujui" else "Tolak")
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewingLeave = null }) {
                    Text("Batal")
                }
            },
        )
    }

    if (editingEmployee != null) {
        val emp = editingEmployee!!
        BackHandler { editingEmployee = null }
        var department by remember { mutableStateOf(emp.department) }
        var jobTitle by remember { mutableStateOf(emp.jobTitle) }
        var shiftStart by remember { mutableStateOf(emp.shiftStart) }
        var shiftEnd by remember { mutableStateOf(emp.shiftEnd) }
        var quotaText by remember { mutableStateOf(emp.annualLeaveQuota.toString()) }
        val isBootstrapped = emp.email.equals(AttendanceRepository.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        val currentlyAdmin = isBootstrapped || adminUids.contains(emp.userId)
        var grantAdmin by remember { mutableStateOf(currentlyAdmin) }

        ModalBottomSheet(onDismissRequest = { editingEmployee = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Kelola: ${emp.fullName}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "${emp.employeeCode} • ${emp.email}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = department,
                        onValueChange = { if (it.length <= 50) department = it },
                        label = { Text("Divisi") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = jobTitle,
                        onValueChange = { if (it.length <= 60) jobTitle = it },
                        label = { Text("Jabatan") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = shiftStart,
                        onValueChange = { if (it.length <= 5) shiftStart = it },
                        label = { Text("Jam Masuk") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = shiftEnd,
                        onValueChange = { if (it.length <= 5) shiftEnd = it },
                        label = { Text("Jam Pulang") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = quotaText,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) quotaText = it },
                        label = { Text("Kuota Cuti") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f),
                    )
                }

                if (!isBootstrapped) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Akses Admin HRD",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Izinkan karyawan ini mengelola absensi & persetujuan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = grantAdmin,
                                onCheckedChange = { grantAdmin = it },
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val quota = quotaText.toLongOrNull()?.coerceIn(0L, 60L) ?: emp.annualLeaveQuota
                        viewModel.updateEmployeeProfile(
                            targetUserId = emp.userId,
                            fullName = emp.fullName,
                            employeeCode = emp.employeeCode,
                            department = department,
                            jobTitle = jobTitle,
                            shiftStart = shiftStart,
                            shiftEnd = shiftEnd,
                            annualLeaveQuota = quota,
                            onSuccess = {
                                if (!isBootstrapped && grantAdmin != currentlyAdmin) {
                                    viewModel.toggleAdminRole(
                                        employee = emp,
                                        grantAdmin = grantAdmin,
                                        onSuccess = { editingEmployee = null },
                                    )
                                } else {
                                    editingEmployee = null
                                }
                            },
                        )
                    },
                    enabled = !isSubmitting && department.isNotBlank() && jobTitle.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("admin_save_employee_button"),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Simpan Pengaturan Karyawan")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AdminAttendanceTab(
    viewModel: AttendanceViewModel,
    employees: List<EmployeeProfile>,
    employeeMap: Map<String, EmployeeProfile>,
    attendances: List<AttendanceRecord>,
    attendancesState: UiState<List<AttendanceRecord>>,
    todayKey: String,
    showTodayOnly: Boolean,
    onToggleTodayOnly: (Boolean) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
) {
    val todayAttendances = remember(attendances, todayKey) {
        attendances.filter { it.dateKey == todayKey }
    }
    val presentTodayCount = todayAttendances.map { it.userId }.distinct().size
    val lateTodayCount = todayAttendances.count { it.parsedArrivalStatus == ArrivalStatus.TERLAMBAT }
    val notCheckedInCount = (employees.size - presentTodayCount).coerceAtLeast(0)

    val displayedRecords = remember(attendances, showTodayOnly, todayKey, searchQuery, employeeMap) {
        val base = if (showTodayOnly) attendances.filter { it.dateKey == todayKey } else attendances
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base
        else base.filter { rec ->
            val emp = employeeMap[rec.userId]
            (emp?.fullName?.lowercase()?.contains(q) == true) ||
                (emp?.department?.lowercase()?.contains(q) == true) ||
                rec.workMode.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AdminKpiChip("Hadir", "$presentTodayCount/${employees.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                AdminKpiChip("Terlambat", "$lateTodayCount", if (lateTodayCount > 0) StatusWarning else StatusSuccess, Modifier.weight(1f))
                AdminKpiChip("Belum Absen", "$notCheckedInCount", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari nama atau divisi...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showTodayOnly,
                    onClick = { onToggleTodayOnly(true) },
                    label = { Text("Hari Ini") },
                )
                FilterChip(
                    selected = !showTodayOnly,
                    onClick = { onToggleTodayOnly(false) },
                    label = { Text("Semua Tanggal") },
                )
            }
        }

        when (attendancesState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(color = StatusErrorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Text(attendancesState.message, color = StatusError, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            is UiState.Success -> {
                if (displayedRecords.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Belum ada data absensi yang sesuai.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(displayedRecords, key = { "${it.userId}_${it.dateKey}" }) { record ->
                        val emp = employeeMap[record.userId]
                        val isLate = record.parsedArrivalStatus == ArrivalStatus.TERLAMBAT
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = emp?.fullName ?: record.userId,
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = "${emp?.department ?: "Karyawan"} • ${viewModel.formatDateKeyToReadable(record.dateKey)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isLate) StatusWarningContainer else StatusSuccessContainer,
                                    ) {
                                        Text(
                                            text = record.parsedArrivalStatus.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isLate) StatusWarning else StatusSuccess,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${record.parsedWorkMode.shortLabel} • ${record.checkInLocation}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "${record.checkInTimeText} - ${record.checkOutTimeText ?: "Aktif"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFontFamily,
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

@Composable
private fun AdminLeaveApprovalTab(
    viewModel: AttendanceViewModel,
    employeeMap: Map<String, EmployeeProfile>,
    leaveRequests: List<LeaveRequest>,
    leaveRequestsState: UiState<List<LeaveRequest>>,
    showOnlyPending: Boolean,
    onTogglePending: (Boolean) -> Unit,
    isSubmitting: Boolean,
    onReviewClick: (LeaveRequest, Boolean) -> Unit,
) {
    val displayed = remember(leaveRequests, showOnlyPending) {
        if (showOnlyPending) {
            leaveRequests.filter { it.parsedRequestStatus == LeaveRequestStatus.DIAJUKAN }
        } else {
            leaveRequests
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showOnlyPending,
                    onClick = { onTogglePending(true) },
                    label = { Text("Menunggu Persetujuan") },
                )
                FilterChip(
                    selected = !showOnlyPending,
                    onClick = { onTogglePending(false) },
                    label = { Text("Semua Pengajuan") },
                )
            }
        }

        when (leaveRequestsState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(color = StatusErrorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Text(leaveRequestsState.message, color = StatusError, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            is UiState.Success -> {
                if (displayed.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (showOnlyPending) "Tidak ada pengajuan yang menunggu persetujuan." else "Belum ada riwayat pengajuan izin.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(displayed, key = { "${it.userId}_${it.id}" }) { req ->
                        val emp = employeeMap[req.userId]
                        val status = req.parsedRequestStatus
                        val (bg, fg) = when (status) {
                            LeaveRequestStatus.DIAJUKAN -> StatusWarningContainer to StatusWarning
                            LeaveRequestStatus.DISETUJUI -> StatusSuccessContainer to StatusSuccess
                            LeaveRequestStatus.DITOLAK -> StatusErrorContainer to StatusError
                            LeaveRequestStatus.DIBATALKAN -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = emp?.fullName ?: req.userId,
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = "${emp?.department ?: "Karyawan"} • ${req.parsedLeaveType.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                                        Text(
                                            text = status.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = "${viewModel.formatDateKeyToReadable(req.startDateKey)} — ${viewModel.formatDateKeyToReadable(req.endDateKey)} (${req.totalDays} hari)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = req.reason,
                                    style = MaterialTheme.typography.bodyMedium,
                                )

                                if (status == LeaveRequestStatus.DIAJUKAN) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onReviewClick(req, false) },
                                            enabled = !isSubmitting,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.testTag("reject_leave_${req.id}"),
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Tolak")
                                        }
                                        Button(
                                            onClick = { onReviewClick(req, true) },
                                            enabled = !isSubmitting,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.testTag("approve_leave_${req.id}"),
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Setujui")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEmployeeListTab(
    employees: List<EmployeeProfile>,
    employeesState: UiState<List<EmployeeProfile>>,
    adminUids: Set<String>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onEditClick: (EmployeeProfile) -> Unit,
) {
    val filtered = remember(employees, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) employees
        else employees.filter {
            it.fullName.lowercase().contains(q) ||
                it.department.lowercase().contains(q) ||
                it.employeeCode.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari karyawan, NIP, atau divisi...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when (employeesState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(color = StatusErrorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Text(employeesState.message, color = StatusError, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            is UiState.Success -> {
                items(filtered, key = { it.userId }) { emp ->
                    val isEmpAdmin = emp.email.equals(AttendanceRepository.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) ||
                        adminUids.contains(emp.userId)

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth(),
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
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = emp.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    if (isEmpAdmin) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                text = "Admin",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${emp.employeeCode} • ${emp.department} (${emp.jobTitle})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Shift ${emp.shiftStart}-${emp.shiftEnd} • Cuti ${emp.annualLeaveQuota} hari",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            OutlinedButton(
                                onClick = { onEditClick(emp) },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.testTag("manage_emp_${emp.userId}"),
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Kelola")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiChip(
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
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
                fontFamily = JetBrainsMonoFontFamily,
                color = accent,
            )
        }
    }
}
