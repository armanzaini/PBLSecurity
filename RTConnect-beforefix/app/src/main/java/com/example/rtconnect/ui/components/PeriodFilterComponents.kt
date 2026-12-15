package com.example.rtconnect.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.rtconnect.ui.theme.*
import com.example.rtconnect.util.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodFilterControl(
    filterState: StatistikFilterState,
    onFilterChange: (StatistikFilterState) -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false
) {
    // Draft dates for Kustom mode (only applied on "Terapkan Filter")
    var draftStart by remember(filterState.customStartDate) { mutableStateOf(filterState.customStartDate) }
    var draftEnd by remember(filterState.customEndDate) { mutableStateOf(filterState.customEndDate) }

    var showDailyDatePicker by remember { mutableStateOf(false) }
    var showMonthYearDialog by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    val isCustomRangeInvalid = draftEnd.isBefore(draftStart)

    val innerContent: @Composable () -> Unit = {
        Column(modifier = if (embedded) Modifier.fillMaxWidth() else Modifier.padding(12.dp)) {
            // 1. Minimalist Segmented Control: [ Harian ] [ Bulanan ] [ Tahunan ] [ Kustom ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(RTCanvas)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                StatistikPeriodMode.entries.forEach { mode ->
                    val selected = filterState.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) RTTeal else Color.Transparent)
                            .clickable {
                                if (mode == StatistikPeriodMode.KUSTOM) {
                                    draftStart = filterState.customStartDate
                                    draftEnd = filterState.customEndDate
                                }
                                onFilterChange(filterState.copy(mode = mode))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (selected) RTWhite else RTMuted,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Mode-specific Period Selector
            when (filterState.mode) {
                StatistikPeriodMode.SEMUA -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RTCanvas)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sync,
                            contentDescription = null,
                            tint = RTTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Menampilkan seluruh data aktif dari database lingkungan RT",
                            style = MaterialTheme.typography.bodySmall.copy(color = RTNavy, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        )
                    }
                }

                StatistikPeriodMode.HARIAN -> {
                    PeriodNavigatorRow(
                        label = PeriodFilterHelper.formatDateFullId(filterState.selectedDate),
                        onPrevClick = {
                            onFilterChange(filterState.copy(selectedDate = filterState.selectedDate.minusDays(1)))
                        },
                        onCenterClick = { showDailyDatePicker = true },
                        onNextClick = {
                            onFilterChange(filterState.copy(selectedDate = filterState.selectedDate.plusDays(1)))
                        }
                    )
                }

                StatistikPeriodMode.BULANAN -> {
                    PeriodNavigatorRow(
                        label = "${PeriodFilterHelper.monthName(filterState.selectedMonth)} ${filterState.selectedYear}",
                        onPrevClick = {
                            val prevMonth = if (filterState.selectedMonth == 1) 12 else filterState.selectedMonth - 1
                            val prevYear = if (filterState.selectedMonth == 1) filterState.selectedYear - 1 else filterState.selectedYear
                            onFilterChange(filterState.copy(selectedMonth = prevMonth, selectedYear = prevYear))
                        },
                        onCenterClick = { showMonthYearDialog = true },
                        onNextClick = {
                            val nextMonth = if (filterState.selectedMonth == 12) 1 else filterState.selectedMonth + 1
                            val nextYear = if (filterState.selectedMonth == 12) filterState.selectedYear + 1 else filterState.selectedYear
                            onFilterChange(filterState.copy(selectedMonth = nextMonth, selectedYear = nextYear))
                        }
                    )
                }

                StatistikPeriodMode.TAHUNAN -> {
                    PeriodNavigatorRow(
                        label = "Tahun ${filterState.selectedYear}",
                        onPrevClick = {
                            onFilterChange(filterState.copy(selectedYear = filterState.selectedYear - 1))
                        },
                        onCenterClick = {},
                        onNextClick = {
                            onFilterChange(filterState.copy(selectedYear = filterState.selectedYear + 1))
                        }
                    )
                }

                StatistikPeriodMode.KUSTOM -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DateFieldBox(
                            label = "Tanggal Mulai",
                            value = PeriodFilterHelper.formatDateId(draftStart),
                            onClick = { showStartDatePicker = true },
                            modifier = Modifier.weight(1f)
                        )
                        DateFieldBox(
                            label = "Tanggal Akhir",
                            value = PeriodFilterHelper.formatDateId(draftEnd),
                            onClick = { showEndDatePicker = true },
                            modifier = Modifier.weight(1f),
                            isError = isCustomRangeInvalid
                        )
                    }

                    if (isCustomRangeInvalid) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(RTDanger)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = RTRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tanggal akhir tidak boleh lebih awal dari tanggal mulai.",
                                color = RTRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val def = StatistikFilterState.defaultState()
                                draftStart = def.customStartDate
                                draftEnd = def.customEndDate
                                onFilterChange(def)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, RTBorder)
                        ) {
                            Text(
                                text = "Atur Ulang",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = RTMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            )
                        }

                        Button(
                            onClick = {
                                if (!isCustomRangeInvalid) {
                                    onFilterChange(
                                        filterState.copy(
                                            mode = StatistikPeriodMode.KUSTOM,
                                            customStartDate = draftStart,
                                            customEndDate = draftEnd
                                        )
                                    )
                                }
                            },
                            enabled = !isCustomRangeInvalid,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(8.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RTTeal,
                                disabledContainerColor = RTBorder
                            )
                        ) {
                            Text(
                                text = "Terapkan",
                                color = RTWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Aktif: ${PeriodFilterHelper.formatActivePeriodLabel(filterState)}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = RTTeal,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }

    if (embedded) {
        Box(modifier = modifier.fillMaxWidth()) {
            innerContent()
        }
    } else {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = RTWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            innerContent()
        }
    }

    // Material3 DatePicker Dialogs
    if (showDailyDatePicker) {
        SingleDatePickerDialog(
            initialDate = filterState.selectedDate,
            onDismiss = { showDailyDatePicker = false },
            onConfirm = { picked ->
                showDailyDatePicker = false
                onFilterChange(filterState.copy(selectedDate = picked))
            }
        )
    }

    if (showStartDatePicker) {
        SingleDatePickerDialog(
            initialDate = draftStart,
            onDismiss = { showStartDatePicker = false },
            onConfirm = { picked ->
                showStartDatePicker = false
                draftStart = picked
            }
        )
    }

    if (showEndDatePicker) {
        SingleDatePickerDialog(
            initialDate = draftEnd,
            onDismiss = { showEndDatePicker = false },
            onConfirm = { picked ->
                showEndDatePicker = false
                draftEnd = picked
            }
        )
    }

    if (showMonthYearDialog) {
        MonthYearPickerDialog(
            initialMonth = filterState.selectedMonth,
            initialYear = filterState.selectedYear,
            onDismiss = { showMonthYearDialog = false },
            onConfirm = { m, y ->
                showMonthYearDialog = false
                onFilterChange(filterState.copy(selectedMonth = m, selectedYear = y))
            }
        )
    }
}

@Composable
private fun PeriodNavigatorRow(
    label: String,
    onPrevClick: () -> Unit,
    onCenterClick: () -> Unit,
    onNextClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(RTCanvas)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onPrevClick,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronLeft,
                contentDescription = "Sebelumnya",
                tint = RTNavy,
                modifier = Modifier.size(18.dp)
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .clickable { onCenterClick() }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = RTTeal,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = RTNavy,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            )
        }

        IconButton(
            onClick = onNextClick,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Berikutnya",
                tint = RTNavy,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DateFieldBox(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = RTMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(RTCanvas)
                .border(1.dp, if (isError) RTRed else RTBorder, RoundedCornerShape(10.dp))
                .clickable { onClick() }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = if (isError) RTRed else RTTeal,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = RTText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                val picked = if (millis != null) {
                    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                } else {
                    initialDate
                }
                onConfirm(picked)
            }) {
                Text("Pilih", color = RTTeal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = RTMuted)
            }
        }
    ) {
        DatePicker(state = state)
    }
}

@Composable
private fun MonthYearPickerDialog(
    initialMonth: Int,
    initialYear: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var selectedYear by remember { mutableIntStateOf(initialYear) }
    var selectedMonth by remember { mutableIntStateOf(initialMonth) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = RTWhite)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Pilih Bulan & Tahun",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = RTNavy,
                        fontSize = 17.sp
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Year selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedYear -= 1 }) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "Tahun sebelumnya", tint = RTNavy)
                    }
                    Text(
                        text = "$selectedYear",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = RTNavy,
                            fontSize = 18.sp
                        )
                    )
                    IconButton(onClick = { selectedYear += 1 }) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Tahun berikutnya", tint = RTNavy)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3x4 Month Grid
                val months = (1..12).chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    months.forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowMonths.forEach { m ->
                                val isSel = m == selectedMonth
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) RTTeal else RTCanvas)
                                        .border(1.dp, if (isSel) RTTeal else RTBorder, RoundedCornerShape(10.dp))
                                        .clickable { selectedMonth = m },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = PeriodFilterHelper.monthShortName(m),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (isSel) RTWhite else RTText,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal", color = RTMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedMonth, selectedYear) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RTTeal)
                    ) {
                        Text("Terapkan", color = RTWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DynamicPeriodBarChart(
    title: String,
    subtitle: String,
    badgeText: String,
    points: List<ChartBarPoint>,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
    headerContent: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = RTWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (headerContent != null) {
                headerContent()
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = RTBorder.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(14.dp))
            }
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = RTText,
                    fontSize = 15.sp
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 11.sp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(RTMint)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = RTTeal,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = RTTeal, modifier = Modifier.size(28.dp))
                    }
                }
                points.isEmpty() -> {
                    EmptyStateView(
                        title = "Tidak Ada Data pada Periode Ini",
                        message = "Belum ada catatan iuran atau laporan yang tercatat pada rentang waktu yang dipilih.",
                        icon = Icons.Outlined.BarChart
                    )
                }
                else -> {
                    val barWidth = if (points.size >= 10) 14.dp else 28.dp
                    val labelSize = if (points.size >= 10) 9.sp else 10.sp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        points.forEachIndexed { index, point ->
                            val barHeightDp = (point.ratio.coerceIn(0f, 1f) * 80f).coerceAtLeast(4f).dp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = point.valueLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = labelSize,
                                        fontWeight = FontWeight.Bold,
                                        color = RTNavy
                                    )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(barWidth)
                                        .height(barHeightDp)
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                        .background(if (index == points.lastIndex) RTTeal else RTNavy)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = point.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = RTMuted,
                                        fontSize = labelSize,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
