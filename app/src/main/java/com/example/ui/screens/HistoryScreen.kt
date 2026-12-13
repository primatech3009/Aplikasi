package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArrivalStatus
import com.example.data.AttendanceRecord
import com.example.data.SessionStatus
import com.example.data.WorkMode
import com.example.ui.AttendanceViewModel
import com.example.ui.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer

enum class HistoryFilter(val label: String, val tag: String) {
    ALL("Semua", "history_filter_all"),
    ON_TIME("Tepat Waktu", "history_filter_ontime"),
    LATE("Terlambat", "history_filter_late"),
    WFO("WFO", "history_filter_wfo"),
    WFH("WFH", "history_filter_wfh"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: AttendanceViewModel,
    attendancesState: UiState<List<AttendanceRecord>>,
    modifier: Modifier = Modifier,
) {
    var activeFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var selectedRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    val allRecords = (attendancesState as? UiState.Success)?.data.orEmpty()
    val filteredRecords = remember(allRecords, activeFilter) {
        when (activeFilter) {
            HistoryFilter.ALL -> allRecords
            HistoryFilter.ON_TIME -> allRecords.filter { it.parsedArrivalStatus == ArrivalStatus.TEPAT_WAKTU }
            HistoryFilter.LATE -> allRecords.filter { it.parsedArrivalStatus == ArrivalStatus.TERLAMBAT }
            HistoryFilter.WFO -> allRecords.filter { it.parsedWorkMode == WorkMode.WFO }
            HistoryFilter.WFH -> allRecords.filter { it.parsedWorkMode == WorkMode.WFH }
        }
    }

    val totalMinutes = allRecords.sumOf { it.workDurationMinutes }
    val onTimeCount = allRecords.count { it.parsedArrivalStatus == ArrivalStatus.TEPAT_WAKTU }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Riwayat Kehadiran",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SummaryStat(label = "Total Absen", value = "${allRecords.size} hari")
                        SummaryStat(label = "Tepat Waktu", value = "$onTimeCount hari")
                        SummaryStat(label = "Total Jam", value = viewModel.formatDurationMinutes(totalMinutes))
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag(filter.tag),
                        )
                    }
                }
            }

            when (attendancesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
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
                }
                is UiState.Success -> {
                    if (filteredRecords.isEmpty()) {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_empty_attendance_1797177520385),
                                        contentDescription = stringResource(R.string.cd_empty_state),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(16.dp)),
                                    )
                                    Text(
                                        text = "Belum ada riwayat pada filter ini",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Catatan absensi harian Anda akan muncul otomatis di sini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredRecords, key = { it.dateKey }) { record ->
                            AttendanceCompactCard(
                                record = record,
                                readableDate = viewModel.formatDateKeyToReadable(record.dateKey),
                                durationLabel = viewModel.formatDurationMinutes(record.workDurationMinutes),
                                onClick = { selectedRecord = record },
                                modifier = Modifier.testTag("history_item_card_${record.dateKey}"),
                            )
                        }
                    }
                }
            }
        }
    }

    if (selectedRecord != null) {
        val record = selectedRecord!!
        BackHandler { selectedRecord = null }
        ModalBottomSheet(onDismissRequest = { selectedRecord = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = viewModel.formatDateKeyToReadable(record.dateKey),
                    style = MaterialTheme.typography.titleLarge,
                )
                DetailRow("Status Kedatangan", record.parsedArrivalStatus.label)
                DetailRow("Mode Kerja", record.parsedWorkMode.label)
                DetailRow("Jam Masuk", record.checkInTimeText)
                DetailRow("Lokasi Masuk", record.checkInLocation)
                if (!record.checkInNote.isNullOrBlank()) {
                    DetailRow("Catatan Masuk", record.checkInNote)
                }
                HorizontalDivider()
                DetailRow("Jam Pulang", record.checkOutTimeText ?: "Belum absen pulang")
                if (!record.checkOutLocation.isNullOrBlank()) {
                    DetailRow("Lokasi Pulang", record.checkOutLocation)
                }
                if (!record.checkOutNote.isNullOrBlank()) {
                    DetailRow("Catatan Pulang", record.checkOutNote)
                }
                if (record.parsedSessionStatus == SessionStatus.SELESAI) {
                    DetailRow(
                        "Total Durasi Kerja",
                        viewModel.formatDurationMinutes(record.workDurationMinutes),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun Spacer(modifier: Modifier) {
    androidx.compose.foundation.layout.Spacer(modifier = modifier)
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}
