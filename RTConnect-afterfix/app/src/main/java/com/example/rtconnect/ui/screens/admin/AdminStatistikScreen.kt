package com.example.rtconnect.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.ui.components.AdminTopAppBar
import com.example.rtconnect.ui.components.DynamicPeriodBarChart
import com.example.rtconnect.ui.components.EmptyStateView
import com.example.rtconnect.ui.components.PeriodFilterControl
import com.example.rtconnect.ui.components.StatCard
import com.example.rtconnect.ui.theme.*
import com.example.rtconnect.util.PeriodFilterHelper
import com.example.rtconnect.util.StatistikFilterState

@Composable
fun AdminStatistikScreen(
    onBackClick: () -> Unit = {},
    onNavigateToNotifikasi: () -> Unit = {}
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val rtLabel = currentUser.rtLabel.ifBlank { AppRepository.activeRtLabel() }
    val wargaList by AppRepository.wargaList.collectAsState()
    val tagihanList by AppRepository.tagihanList.collectAsState()
    val activePeriod by AppRepository.activeBillingPeriod.collectAsState()
    val laporanList by AppRepository.laporanList.collectAsState()
    val programBansosList by AppRepository.programBansosList.collectAsState()
    val penerimaBansosList by AppRepository.penerimaBansosList.collectAsState()
    val notifications by AppRepository.notifications.collectAsState()
    val isLoading by AppRepository.isLoading.collectAsState()

    LaunchedEffect(Unit) {
        AppRepository.refreshAllData()
    }

    val unreadNotifs = notifications.count { !it.isRead && it.forAdmin }
    var filterState by remember(activePeriod) {
        mutableStateOf(
            StatistikFilterState(
                mode = com.example.rtconnect.util.StatistikPeriodMode.SEMUA,
                selectedMonth = activePeriod.first,
                selectedYear = activePeriod.second
            )
        )
    }

    // Gabungkan tagihan di database dengan tagihan periode aktif agar KK yang belum memiliki baris pembayaran tetap terhitung sinkron
    val syncedTagihanList = remember(wargaList, tagihanList, activePeriod, filterState) {
        val targetMonth = if (filterState.mode == com.example.rtconnect.util.StatistikPeriodMode.BULANAN) filterState.selectedMonth else activePeriod.first
        val targetYear = if (filterState.mode == com.example.rtconnect.util.StatistikPeriodMode.BULANAN) filterState.selectedYear else activePeriod.second
        val targetPeriodBills = AppRepository.getBillsForPeriod(targetMonth, targetYear, wargaList, tagihanList)
        val otherPeriodBills = tagihanList.filterNot { it.periodeBulan == targetMonth && it.periodeTahun == targetYear }
        if (filterState.mode == com.example.rtconnect.util.StatistikPeriodMode.BULANAN) {
            targetPeriodBills
        } else {
            (targetPeriodBills + otherPeriodBills).distinctBy { "${it.wargaId}-${it.periodeBulan}-${it.periodeTahun}" }
        }
    }

    val summary = remember(filterState, syncedTagihanList, laporanList) {
        PeriodFilterHelper.computeFilteredStatistik(
            filter = filterState,
            tagihanList = syncedTagihanList,
            laporanList = laporanList
        )
    }

    val totalKepalaKeluarga = wargaList.size
    val totalJiwaWarga = wargaList.sumOf { it.jumlahAnggota }

    Scaffold(
        topBar = {
            AdminTopAppBar(
                title = "Statistik Lingkungan",
                subtitle = "Ringkasan data $rtLabel",
                unreadNotifCount = unreadNotifs,
                showBack = true,
                onBackClick = onBackClick,
                onNotificationClick = onNavigateToNotifikasi
            )
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Statistik lingkungan",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = RTNavy,
                    fontSize = 22.sp
                )
            )
            Text(
                text = "Gambaran pembayaran dan penanganan laporan $rtLabel.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = RTMuted,
                    fontSize = 12.sp
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Filter Periode Bersama (Harian / Bulanan / Tahunan / Kustom)
            PeriodFilterControl(
                filterState = filterState,
                onFilterChange = { filterState = it }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Ringkasan Kependudukan & Bansos (100% Sinkron Database)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Kepala keluarga",
                    value = "$totalKepalaKeluarga KK",
                    subtitle = "$totalJiwaWarga total jiwa warga $rtLabel",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Bantuan sosial",
                    value = "${programBansosList.size} Program",
                    subtitle = "${penerimaBansosList.size} warga penerima terdaftar",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4-Grid Key Metrics
            val selesaiPct = if (summary.totalLaporan > 0) (summary.laporanSelesai * 100) / summary.totalLaporan else 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Kepatuhan iuran",
                    value = "${summary.kepatuhanPersen}%",
                    subtitle = "${summary.jumlahLunas} lunas dari ${summary.totalTagihan} tagihan",
                    badgeText = "${summary.kepatuhanPersen}%",
                    badgeColor = RTMint,
                    badgeTextColor = RTTeal,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Pemasukan lunas",
                    value = PeriodFilterHelper.formatRupiah(summary.totalPemasukan),
                    subtitle = if (summary.jumlahProses > 0) {
                        "${summary.jumlahProses} perlu review • ${summary.jumlahBelumBayar - summary.jumlahProses} belum bayar"
                    } else {
                        "${summary.jumlahBelumBayar} tagihan belum lunas"
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Laporan masuk",
                    value = "${summary.totalLaporan}",
                    subtitle = "Pada periode terpilih",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Laporan selesai",
                    value = "${summary.laporanSelesai}",
                    subtitle = "$selesaiPct% dari laporan masuk",
                    badgeText = "SELESAI",
                    badgeColor = RTMint,
                    badgeTextColor = RTTeal,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Grafik Dinamis Sesuai Periode
            DynamicPeriodBarChart(
                title = summary.chartTitle,
                subtitle = summary.chartSubtitle,
                badgeText = summary.chartBadge,
                points = summary.chartPoints,
                isLoading = isLoading,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Laporan per Kategori Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Laporan per kategori",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = RTNavy,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    if (summary.totalLaporan == 0) {
                        EmptyStateView(
                            title = "Belum Ada Laporan",
                            message = "Tidak ada laporan warga pada periode ${summary.periodLabel}.",
                            icon = Icons.Outlined.Inbox
                        )
                    } else {
                        val barColors = listOf(RTTeal, RTNavy, RTAmber, RTTeal.copy(alpha = 0.7f))
                        summary.laporanPerKategori.forEachIndexed { idx, (katName, cnt) ->
                            if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                            CategoryProgressRow(
                                category = katName,
                                count = cnt,
                                total = summary.totalLaporan.coerceAtLeast(1),
                                barColor = barColors.getOrElse(idx) { RTTeal }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Status Penanganan Laporan Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Status penanganan laporan",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = RTNavy,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusCountBox(count = "${summary.laporanSelesai}", label = "Selesai", bgColor = RTMint, textColor = RTTeal, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusCountBox(count = "${summary.laporanDiproses}", label = "Diproses", bgColor = RTWarning, textColor = RTAmber, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusCountBox(count = "${summary.laporanBaru}", label = "Menunggu", bgColor = RTDanger, textColor = RTRed, modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Footnote
            Text(
                text = "Sumber data pembayaran dan laporan warga $rtLabel • Periode: ${summary.periodLabel}",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = RTMuted,
                    fontSize = 11.sp
                ),
                modifier = Modifier.padding(bottom = 28.dp)
            )
        }
    }
}

@Composable
private fun CategoryProgressRow(
    category: String,
    count: Int,
    total: Int,
    barColor: Color
) {
    val progress = (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = category, style = MaterialTheme.typography.bodyMedium.copy(color = RTText, fontSize = 13.sp))
            Text(text = "$count", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 13.sp))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(RTCanvas)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = progress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun StatusCountBox(
    count: String,
    label: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = count,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    fontSize = 22.sp
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = textColor,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                )
            )
        }
    }
}
