package com.example.rtconnect.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.rtconnect.data.model.KategoriIuran
import com.example.rtconnect.data.model.StatusIuran
import com.example.rtconnect.data.model.TagihanIuran
import com.example.rtconnect.data.model.Warga
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.ui.components.AdminTopAppBar
import com.example.rtconnect.ui.components.EmptyStateView
import com.example.rtconnect.ui.components.RTStatusBadge
import com.example.rtconnect.ui.theme.*
import com.example.rtconnect.util.DatabaseImage
import java.util.UUID

@Composable
fun PembayaranSampahScreen(
    onBackClick: () -> Unit
) {
    val wargaList by AppRepository.wargaList.collectAsState()
    val tagihanList by AppRepository.tagihanList.collectAsState()
    val activePeriod by AppRepository.activeBillingPeriod.collectAsState()

    var selectedMonth by remember(activePeriod) { mutableStateOf(activePeriod.first) }
    var selectedYear by remember(activePeriod) { mutableStateOf(activePeriod.second) }
    var showPeriodPickerDialog by remember { mutableStateOf(false) }
    var showActivatePeriodDialog by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<StatusIuran?>(null) }
    var reviewingTagihan by remember { mutableStateOf<TagihanIuran?>(null) }
    var viewingTagihan by remember { mutableStateOf<TagihanIuran?>(null) }

    LaunchedEffect(Unit) {
        AppRepository.refreshAllData()
    }

    val periodBills = remember(selectedMonth, selectedYear, wargaList, tagihanList) {
        AppRepository.getBillsForPeriod(selectedMonth, selectedYear, wargaList, tagihanList)
    }

    val monthNames = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )
    val selectedPeriodName = "${monthNames.getOrElse(selectedMonth - 1) { "November" }} $selectedYear"
    val activePeriodName = "${monthNames.getOrElse(activePeriod.first - 1) { "November" }} ${activePeriod.second}"
    val isViewingActivePeriod = selectedMonth == activePeriod.first && selectedYear == activePeriod.second

    // Summary untuk bulan yang dipilih
    val lunasItems = periodBills.filter { it.status == StatusIuran.LUNAS }
    val prosesItems = periodBills.filter { it.status == StatusIuran.MENUNGGU_KONFIRMASI }
    val belumItems = periodBills.filter { it.status != StatusIuran.LUNAS && it.status != StatusIuran.MENUNGGU_KONFIRMASI }

    val totalLunasNominal = lunasItems.sumOf { it.nominal }
    val totalBelumNominal = (prosesItems + belumItems).sumOf { it.nominal }

    val filteredList = periodBills.filter { tagihan ->
        val matchesQuery = tagihan.namaWarga.contains(searchQuery, ignoreCase = true) ||
                tagihan.blokRumah.contains(searchQuery, ignoreCase = true)
        val matchesStatus = when (selectedStatus) {
            null -> true
            StatusIuran.LUNAS -> tagihan.status == StatusIuran.LUNAS
            StatusIuran.MENUNGGU_KONFIRMASI -> tagihan.status == StatusIuran.MENUNGGU_KONFIRMASI
            StatusIuran.BELUM_DIBAYAR -> tagihan.status != StatusIuran.LUNAS && tagihan.status != StatusIuran.MENUNGGU_KONFIRMASI
            else -> tagihan.status == selectedStatus
        }
        matchesQuery && matchesStatus
    }

    val rtLabel = AppRepository.activeRtLabel()

    Scaffold(
        topBar = {
            AdminTopAppBar(
                title = "Pembayaran Sampah",
                subtitle = "Verifikasi tunai & periode iuran $rtLabel",
                showBack = false
            )
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // 1. Rekap Kas & Kontrol Periode Bulan (Bulan Lalu, Bulan Ini, Bulan Depan)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = RTNavy)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "REKAP IURAN ${selectedPeriodName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = RTMint,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Terkumpul (Lunas)", style = MaterialTheme.typography.bodySmall.copy(color = RTMint, fontSize = 11.sp))
                                Text(
                                    text = "Rp${String.format("%,d", totalLunasNominal).replace(',', '.')}",
                                    style = MaterialTheme.typography.titleMedium.copy(color = RTWhite, fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Belum Lunas / Proses", style = MaterialTheme.typography.bodySmall.copy(color = RTMint, fontSize = 11.sp))
                                Text(
                                    text = "Rp${String.format("%,d", totalBelumNominal).replace(',', '.')}",
                                    style = MaterialTheme.typography.titleMedium.copy(color = RTWarning, fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Navigasi Bulan Lalu / Pilih Bulan & Tahun / Bulan Depan
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = {
                                        if (selectedMonth == 1) {
                                            selectedMonth = 12
                                            selectedYear -= 1
                                        } else {
                                            selectedMonth -= 1
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Bulan Lalu", tint = RTWhite)
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showPeriodPickerDialog = true }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = RTMint, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = selectedPeriodName,
                                        color = RTWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = RTMint, modifier = Modifier.size(18.dp))
                                }

                                IconButton(
                                    onClick = {
                                        if (selectedMonth == 12) {
                                            selectedMonth = 1
                                            selectedYear += 1
                                        } else {
                                            selectedMonth += 1
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Bulan Depan", tint = RTWhite)
                                }
                            }
                        }

                        if (!isViewingActivePeriod) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { showActivatePeriodDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RTTeal, contentColor = RTWhite)
                            ) {
                                Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Mulai Tagihan $selectedPeriodName",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // 2. Search Bar
            item {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari warga atau blok rumah...", color = RTMuted, fontSize = 13.sp) },
                        leadingIcon = { Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = RTMuted) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = RTWhite,
                            unfocusedContainerColor = RTWhite,
                            focusedBorderColor = RTNavy,
                            unfocusedBorderColor = RTBorder
                        ),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // 3. Filter Chips: Semua | Proses (Review Bukti) | Lunas | Belum Bayar
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedStatus == null,
                            onClick = { selectedStatus = null },
                            label = { Text("Semua (${periodBills.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedStatus == StatusIuran.MENUNGGU_KONFIRMASI,
                            onClick = {
                                selectedStatus = if (selectedStatus == StatusIuran.MENUNGGU_KONFIRMASI) null else StatusIuran.MENUNGGU_KONFIRMASI
                            },
                            label = { Text("Proses (${prosesItems.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedStatus == StatusIuran.LUNAS,
                            onClick = { selectedStatus = if (selectedStatus == StatusIuran.LUNAS) null else StatusIuran.LUNAS },
                            label = { Text("Lunas (${lunasItems.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedStatus == StatusIuran.BELUM_DIBAYAR,
                            onClick = { selectedStatus = if (selectedStatus == StatusIuran.BELUM_DIBAYAR) null else StatusIuran.BELUM_DIBAYAR },
                            label = { Text("Belum Bayar (${belumItems.size})") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 4. Transaction Cards List
            if (filteredList.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "Tidak Ada Tagihan",
                        message = "Tidak ada data tagihan pada periode $selectedPeriodName untuk filter ini.",
                        icon = Icons.Outlined.ReceiptLong
                    )
                }
            } else {
                items(filteredList, key = { "${it.id}-${it.periodeBulan}-${it.periodeTahun}" }) { item ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                        TagihanCardItem(
                            tagihan = item,
                            onDetailClick = { viewingTagihan = item },
                            onReviewBuktiClick = { reviewingTagihan = item }
                        )
                    }
                }
            }
        }
    }

    // Dialog Pilih Bulan & Tahun
    if (showPeriodPickerDialog) {
        var tempYear by remember { mutableStateOf(selectedYear) }
        Dialog(onDismissRequest = { showPeriodPickerDialog = false }) {
            Card(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Pilih Bulan & Tahun Iuran",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { tempYear -= 1 }) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Tahun Sebelumnya", tint = RTNavy)
                        }
                        Text(
                            text = "Tahun $tempYear",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy)
                        )
                        IconButton(onClick = { tempYear += 1 }) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Tahun Berikutnya", tint = RTNavy)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val monthShort = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
                    for (row in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (col in 0 until 3) {
                                val mIndex = row * 3 + col + 1
                                val isSel = mIndex == selectedMonth && tempYear == selectedYear
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) RTTeal else RTCanvas)
                                        .border(1.dp, if (isSel) RTTeal else RTBorder, RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedMonth = mIndex
                                            selectedYear = tempYear
                                            showPeriodPickerDialog = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = monthShort[mIndex - 1],
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isSel) RTWhite else RTNavy
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(
                        onClick = { showPeriodPickerDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Tutup", color = RTMuted)
                    }
                }
            }
        }
    }

    // Dialog Konfirmasi Mulai / Aktifkan Periode Pembayaran Baru untuk Warga
    if (showActivatePeriodDialog) {
        AlertDialog(
            onDismissRequest = { showActivatePeriodDialog = false },
            title = {
                Text("Mulai Pembayaran $selectedPeriodName?", fontWeight = FontWeight.Bold, color = RTNavy)
            },
            text = {
                Text(
                    "Beranda di seluruh akun Warga $rtLabel akan diperbarui ke tagihan periode $selectedPeriodName. " +
                    "Seluruh riwayat pembayaran dan invoice bulan-bulan sebelumnya ($activePeriodName, dst.) tetap tersimpan aman di database.",
                    fontSize = 13.sp,
                    color = RTText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppRepository.setActiveBillingPeriod(selectedMonth, selectedYear)
                        showActivatePeriodDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RTTeal),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Ya, Aktifkan Periode Ini", color = RTWhite, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showActivatePeriodDialog = false }) {
                    Text("Batal", color = RTMuted)
                }
            },
            containerColor = RTWhite,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Modal Review Bukti Pembayaran Tunai dari Warga (Hanya bisa konfirmasi jika ada bukti warga)
    if (reviewingTagihan != null) {
        ReviewPembayaranTunaiDialog(
            tagihan = reviewingTagihan!!,
            onDismiss = { reviewingTagihan = null },
            onApprove = { petugas ->
                AppRepository.konfirmasiPembayaranTunaiDiterima(
                    tagihanId = reviewingTagihan!!.id,
                    petugas = petugas,
                    fallbackTagihan = reviewingTagihan
                )
                reviewingTagihan = null
            },
            onReject = { petugas ->
                AppRepository.tolakBuktiPembayaran(
                    tagihanId = reviewingTagihan!!.id,
                    petugas = petugas
                )
                reviewingTagihan = null
            }
        )
    }

    // Modal Detail Tagihan / Transaksi
    if (viewingTagihan != null) {
        DetailTagihanDialog(
            tagihan = viewingTagihan!!,
            onDismiss = { viewingTagihan = null }
        )
    }
}

@Composable
fun TagihanCardItem(
    tagihan: TagihanIuran,
    onDetailClick: () -> Unit,
    onReviewBuktiClick: () -> Unit
) {
    val hasBuktiWarga = !tagihan.buktiFotoUri.isNullOrBlank()
    val canReviewAndConfirm = hasBuktiWarga && tagihan.status == StatusIuran.MENUNGGU_KONFIRMASI

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = 1.dp,
                color = if (canReviewAndConfirm) RTAmber else RTBorder,
                shape = RoundedCornerShape(14.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = RTWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tagihan.namaWarga,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 15.sp)
                    )
                    Text(
                        text = "${tagihan.blokRumah} • ${tagihan.kategoriNama} • ${tagihan.periodeNama}",
                        style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                RTStatusBadge(statusIuran = tagihan.status)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Nominal Iuran:", style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 11.sp))
                    Text(
                        text = "Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}",
                        style = MaterialTheme.typography.titleMedium.copy(color = RTText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    )
                    if (tagihan.status != StatusIuran.LUNAS && !hasBuktiWarga) {
                        Text(
                            text = "Menunggu bukti foto dari warga",
                            style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 10.sp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onDetailClick,
                        modifier = Modifier.height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(text = "Rincian", fontSize = 12.sp, color = RTNavy)
                    }

                    if (canReviewAndConfirm) {
                        Button(
                            onClick = onReviewBuktiClick,
                            modifier = Modifier.height(36.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RTTeal, contentColor = RTWhite),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(imageVector = Icons.Outlined.FactCheck, contentDescription = null, modifier = Modifier.size(15.dp), tint = RTWhite)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Review Bukti", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RTWhite)
                        }
                    }
                }
            }
        }
    }
}

// Dialog Review & Konfirmasi Pembayaran Tunai (Hanya muncul & bisa konfirmasi jika ada bukti warga)
@Composable
fun ReviewPembayaranTunaiDialog(
    tagihan: TagihanIuran,
    onDismiss: () -> Unit,
    onApprove: (petugas: String) -> Unit,
    onReject: (petugas: String) -> Unit
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val rtLabel = currentUser.rtLabel.ifBlank { AppRepository.activeRtLabel() }
    var petugasNama by remember {
        mutableStateOf(currentUser.fullName.ifBlank { "Ketua $rtLabel" })
    }
    val hasBukti = !tagihan.buktiFotoUri.isNullOrBlank()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = RTWhite)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Review Pembayaran Tunai Warga",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Periksa foto bukti pembayaran yang diunggah warga dan pastikan nominal setoran sesuai sebelum menerima pembayaran:",
                    style = MaterialTheme.typography.bodySmall.copy(color = RTMuted)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(RTMint).padding(12.dp)
                ) {
                    Column {
                        Text(text = tagihan.namaWarga, fontWeight = FontWeight.Bold, color = RTNavy)
                        Text(text = "${tagihan.blokRumah} • ${tagihan.periodeNama}", fontSize = 12.sp, color = RTTeal)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Nominal Tagihan: Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}",
                            fontWeight = FontWeight.Bold,
                            color = RTNavy,
                            fontSize = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                FormLabel("Foto Bukti Pembayaran Warga (Ketuk untuk perbesar):")
                Spacer(modifier = Modifier.height(6.dp))
                if (hasBukti) {
                    DatabaseImage(
                        dataOrUri = tagihan.buktiFotoUri,
                        contentDescription = "Foto Bukti Pembayaran Warga",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, RTTeal, RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RTDanger)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Belum ada foto bukti pembayaran dari warga. Konfirmasi lunas tidak dapat dilakukan sebelum warga mengunggah bukti.",
                            color = RTRed,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                FormLabel("Nama Pengurus RT Pemeriksa / Penerima:")
                OutlinedTextField(
                    value = petugasNama,
                    onValueChange = { petugasNama = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onReject(petugasNama) },
                        enabled = hasBukti && petugasNama.isNotBlank(),
                        modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RTRed)
                    ) {
                        Text("Tolak Bukti", color = RTRed, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { onApprove(petugasNama) },
                        enabled = hasBukti && petugasNama.isNotBlank(),
                        modifier = Modifier.weight(1.3f).heightIn(min = 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RTTeal, contentColor = RTWhite)
                    ) {
                        Text("Terima & Lunas", fontWeight = FontWeight.Bold, color = RTWhite, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Tutup", color = RTMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

// Dialog Detail Tagihan
@Composable
fun DetailTagihanDialog(
    tagihan: TagihanIuran,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = RTWhite)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = "Rincian Transaksi Iuran", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy))
                Spacer(modifier = Modifier.height(14.dp))

                DetailItemRow("ID Tagihan", tagihan.id.take(8))
                DetailItemRow("Nama Kepala Keluarga", tagihan.namaWarga)
                DetailItemRow("Alamat / Blok", tagihan.blokRumah)
                DetailItemRow("Kategori Warga", tagihan.kategoriNama)
                DetailItemRow("Periode", tagihan.periodeNama)
                DetailItemRow("Nominal Iuran", "Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}")
                DetailItemRow("Status", tagihan.status.name)
                if (tagihan.metodeBayar != null) {
                    DetailItemRow("Metode Pembayaran", tagihan.metodeBayar ?: "-")
                }
                if (tagihan.tanggalBayar != null) {
                    DetailItemRow("Waktu Pembayaran", tagihan.tanggalBayar ?: "-")
                }
                if (tagihan.namaPetugasPencatat != null) {
                    DetailItemRow("Pencatat / Kasir RT", tagihan.namaPetugasPencatat ?: "-")
                }
                if (!tagihan.buktiFotoUri.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Foto Bukti Pembayaran (Ketuk untuk perbesar):",
                        style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    DatabaseImage(
                        dataOrUri = tagihan.buktiFotoUri,
                        contentDescription = "Bukti Pembayaran",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, RTBorder, RoundedCornerShape(10.dp))
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RTNavy, contentColor = RTWhite)
                ) {
                    Text("Tutup Rincian", color = RTWhite, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DetailItemRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp))
        Text(text = value, style = MaterialTheme.typography.labelSmall.copy(color = RTText, fontWeight = FontWeight.Bold, fontSize = 12.sp))
    }
}

// ---------------------------------------------------------------------------------
// KATEGORI IURAN SCREEN (CRUD Master Kategori)
// ---------------------------------------------------------------------------------
@Composable
fun KategoriIuranScreen(
    onBackClick: () -> Unit
) {
    val kategoriList by AppRepository.kategoriList.collectAsState()
    val wargaList by AppRepository.wargaList.collectAsState()

    var selectedTab by remember { mutableStateOf(0) } // 0: Kategori Umum, 1: Tarif Khusus Warga
    var editingKategori by remember { mutableStateOf<KategoriIuran?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }

    var selectedWargaForTarif by remember { mutableStateOf<Warga?>(null) }
    var searchWargaQuery by remember { mutableStateOf("") }

    val filteredWarga = wargaList.filter {
        it.namaLengkap.contains(searchWargaQuery, ignoreCase = true) ||
                it.blokRumah.contains(searchWargaQuery, ignoreCase = true)
    }

    val rtLabel = AppRepository.activeRtLabel()

    Scaffold(
        topBar = {
            AdminTopAppBar(
                title = "Kategori & Tarif Iuran",
                subtitle = "Kelola tarif umum & tarif khusus per warga $rtLabel",
                showBack = true,
                onBackClick = onBackClick
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingKategori = null
                        showFormDialog = true
                    },
                    containerColor = RTNavy,
                    contentColor = RTWhite,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Kategori")
                }
            }
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Tab Switcher
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = RTWhite,
                contentColor = RTNavy
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Kategori Umum (${kategoriList.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Tarif Khusus Warga (${wargaList.count { it.customTarifNominal != null }})", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RTMint)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "Kebijakan tarif iuran dapat disesuaikan dengan musyawarah warga $rtLabel tanpa merusak riwayat transaksi yang lalu.",
                                style = MaterialTheme.typography.bodySmall.copy(color = RTNavy, fontSize = 12.sp)
                            )
                        }
                    }

                    items(kategoriList, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, RTBorder, RoundedCornerShape(14.dp)),
                            colors = CardDefaults.cardColors(containerColor = RTWhite)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.nama,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = RTNavy,
                                            fontSize = 16.sp
                                        )
                                    )
                                    Text(
                                        text = "Rp${String.format("%,d", item.nominal).replace(',', '.')}/bulan",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = RTTeal
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = item.deskripsi,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = RTMuted,
                                        fontSize = 12.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            editingKategori = item
                                            showFormDialog = true
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(32.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = RTNavy
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = "Ubah Tarif", fontSize = 11.sp, color = RTNavy)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Tab 1: Tarif Khusus per Warga
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(RTMint)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Pak RT dapat menetapkan tarif khusus secara spesifik untuk warga tertentu (misal: luas tanah berbeda, usaha rumahan, atau kesepakatan khusus) yang akan otomatis berlaku di akun warga saat login.",
                            style = MaterialTheme.typography.bodySmall.copy(color = RTNavy, fontSize = 12.sp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = searchWargaQuery,
                        onValueChange = { searchWargaQuery = it },
                        placeholder = { Text("Cari warga atau blok...", color = RTMuted, fontSize = 13.sp) },
                        leadingIcon = { Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = RTMuted) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = RTWhite,
                            unfocusedContainerColor = RTWhite,
                            focusedBorderColor = RTNavy,
                            unfocusedBorderColor = RTBorder
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredWarga, key = { it.id }) { warga ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, RTBorder, RoundedCornerShape(14.dp)),
                                colors = CardDefaults.cardColors(containerColor = RTWhite)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = warga.namaLengkap,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = RTNavy,
                                                    fontSize = 15.sp
                                                )
                                            )
                                            Text(
                                                text = "${warga.blokRumah} • KK: ${warga.nomorKk}",
                                                style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                                            )
                                        }

                                        if (warga.customTarifNominal != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(RTMint)
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "Tarif Khusus",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = RTTeal,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    val standardNominal = kategoriList.find {
                                        it.nama.equals(warga.kategoriIuranNama, ignoreCase = true)
                                    }?.nominal ?: 25000L
                                    val nominalTampil = warga.customTarifNominal ?: standardNominal
                                    val hasCustom = warga.customTarifNominal != null

                                    if (hasCustom) {
                                        Column {
                                            Text(
                                                text = "Rp${String.format("%,d", nominalTampil).replace(',', '.')}/bulan",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = RTTeal,
                                                    fontSize = 16.sp
                                                )
                                            )
                                            Text(
                                                text = if (!warga.catatanTarif.isNullOrBlank()) {
                                                    "Alasan: ${warga.catatanTarif}"
                                                } else {
                                                    "Tarif nominal khusus RT"
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = RTMuted,
                                                    fontSize = 11.sp
                                                )
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))
                                        HorizontalDivider(color = RTBorder.copy(alpha = 0.7f))
                                        Spacer(modifier = Modifier.height(10.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    AppRepository.setCustomTarifWarga(warga.id, null, null)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 38.dp),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, RTRed.copy(alpha = 0.5f)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = "Atur Ulang",
                                                    color = RTRed,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = { selectedWargaForTarif = warga },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 38.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = RTNavy,
                                                    contentColor = RTWhite
                                                ),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = RTWhite
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Ubah Tarif",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RTWhite,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Rp${String.format("%,d", nominalTampil).replace(',', '.')}/bulan",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = RTNavy,
                                                        fontSize = 16.sp
                                                    )
                                                )
                                                Text(
                                                    text = "Mengikuti tarif standar (${warga.kategoriIuranNama})",
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = RTMuted,
                                                        fontSize = 11.sp
                                                    )
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Button(
                                                onClick = { selectedWargaForTarif = warga },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 38.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = RTTeal,
                                                    contentColor = RTWhite
                                                ),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = RTWhite
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Atur Tarif",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RTWhite,
                                                    maxLines = 1,
                                                    softWrap = false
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
        }
    }

    if (showFormDialog) {
        KategoriFormDialog(
            initial = editingKategori,
            onDismiss = { showFormDialog = false },
            onSave = { kat ->
                if (editingKategori == null) {
                    AppRepository.addKategori(kat)
                } else {
                    AppRepository.updateKategori(kat)
                }
                showFormDialog = false
            }
        )
    }

    if (selectedWargaForTarif != null) {
        AturTarifKhususDialog(
            warga = selectedWargaForTarif!!,
            onDismiss = { selectedWargaForTarif = null },
            onSave = { nominal, catatan, tanggalJatuhTempo ->
                AppRepository.setCustomTarifWarga(selectedWargaForTarif!!.id, nominal, catatan, tanggalJatuhTempo)
                selectedWargaForTarif = null
            }
        )
    }
}

// -----------------------------------------------------------------------------
// Dialog Atur Tarif Khusus Warga Tertentu
// -----------------------------------------------------------------------------
@Composable
fun AturTarifKhususDialog(
    warga: Warga,
    onDismiss: () -> Unit,
    onSave: (nominal: Long, catatan: String, tanggalJatuhTempo: Int) -> Unit
) {
    var nominalText by remember { mutableStateOf((warga.customTarifNominal ?: 25000L).toString()) }
    var catatanText by remember { mutableStateOf(warga.catatanTarif ?: "") }
    var tanggalJatuhTempoText by remember { mutableStateOf("15") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = RTWhite)
        ) {
            Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                Text(
                    text = "Atur Tarif Khusus Warga",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Menetapkan nominal iuran khusus untuk keluarga ini.",
                    style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RTMint)
                        .padding(12.dp)
                ) {
                    Column {
                        Text(text = warga.namaLengkap, fontWeight = FontWeight.Bold, color = RTNavy)
                        Text(text = "${warga.blokRumah} • No KK: ${warga.nomorKk}", fontSize = 12.sp, color = RTTeal)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                FormLabel("Nominal Iuran Khusus (Rp) *")
                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { nominalText = it.filter { char -> char.isDigit() } },
                    placeholder = { Text("Contoh: 35000", fontSize = 13.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                FormLabel("Tanggal Jatuh Tempo Pembayaran (Setiap Bulan) *")
                OutlinedTextField(
                    value = tanggalJatuhTempoText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        if (digits.isEmpty() || (digits.toIntOrNull() ?: 0) in 1..31) {
                            tanggalJatuhTempoText = digits
                        }
                    },
                    placeholder = { Text("Contoh: 15 (artinya tanggal 15 tiap bulan)", fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                FormLabel("Alasan / Catatan Penyesuaian:")
                OutlinedTextField(
                    value = catatanText,
                    onValueChange = { catatanText = it },
                    placeholder = { Text("Contoh: Rumah pojok hook / luas kavling lebih besar", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    minLines = 2,
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(8.dp)) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val nominal = nominalText.toLongOrNull() ?: 25000L
                            val tgl = tanggalJatuhTempoText.toIntOrNull() ?: 15
                            onSave(nominal, catatanText, tgl)
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RTTeal, contentColor = RTWhite),
                        enabled = nominalText.isNotBlank() && (nominalText.toLongOrNull() ?: 0) > 0
                    ) {
                        Text("Simpan Tarif", fontWeight = FontWeight.Bold, color = RTWhite)
                    }
                }
            }
        }
    }
}

@Composable
fun KategoriFormDialog(
    initial: KategoriIuran?,
    onDismiss: () -> Unit,
    onSave: (KategoriIuran) -> Unit
) {
    var nama by remember { mutableStateOf(initial?.nama ?: "") }
    var nominal by remember { mutableStateOf((initial?.nominal ?: 20000).toString()) }
    var deskripsi by remember { mutableStateOf(initial?.deskripsi ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)), colors = CardDefaults.cardColors(containerColor = RTWhite)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = if (initial == null) "Tambah Kategori Iuran" else "Ubah Tarif Kategori", fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(14.dp))

                FormLabel("Nama Kategori:")
                OutlinedTextField(value = nama, onValueChange = { nama = it }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), singleLine = true)

                Spacer(modifier = Modifier.height(10.dp))

                FormLabel("Nominal Iuran (Rp):")
                OutlinedTextField(value = nominal, onValueChange = { if (it.all { c -> c.isDigit() }) nominal = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), singleLine = true)

                Spacer(modifier = Modifier.height(10.dp))

                FormLabel("Deskripsi:")
                OutlinedTextField(value = deskripsi, onValueChange = { deskripsi = it }, modifier = Modifier.fillMaxWidth().height(80.dp), shape = RoundedCornerShape(10.dp), maxLines = 3)

                Spacer(modifier = Modifier.height(20.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(8.dp)) { Text("Batal") }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val k = KategoriIuran(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                nama = nama,
                                nominal = nominal.toLongOrNull() ?: 20000,
                                deskripsi = deskripsi
                            )
                            onSave(k)
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RTNavy, contentColor = RTWhite)
                    ) {
                        Text("Simpan", fontWeight = FontWeight.Bold, color = RTWhite)
                    }
                }
            }
        }
    }
}
