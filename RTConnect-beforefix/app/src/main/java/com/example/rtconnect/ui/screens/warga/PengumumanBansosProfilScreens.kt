package com.example.rtconnect.ui.screens.warga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rtconnect.data.model.NotificationType
import com.example.rtconnect.data.model.Warga
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.data.repository.MockData
import com.example.rtconnect.ui.components.EmptyStateView
import com.example.rtconnect.ui.components.RTButton
import com.example.rtconnect.ui.components.RTTopAppBar
import com.example.rtconnect.ui.theme.*

@Composable
fun PengumumanScreen(
    onDetailClick: (String) -> Unit,
    onBackClick: () -> Unit
) {
    val list by AppRepository.pengumumanList.collectAsState()
    val rtLabel = AppRepository.activeRtLabel()

    Scaffold(
        topBar = {
            RTTopAppBar(
                title = "Pengumuman RT",
                subtitle = "Informasi kegiatan warga $rtLabel",
                showBackButton = true,
                onBackClick = onBackClick,
                showNotification = false
            )
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

            items(list) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, RTBorder, RoundedCornerShape(16.dp))
                        .clickable { onDetailClick(item.id) },
                    colors = CardDefaults.cardColors(containerColor = RTWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.judul,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = RTText,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            if (item.penting) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RTDanger)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "PENTING",
                                        style = MaterialTheme.typography.labelSmall.copy(color = RTRed, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = item.isi,
                            style = MaterialTheme.typography.bodyMedium.copy(color = RTMuted, fontSize = 13.sp, lineHeight = 19.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Outlined.CalendarMonth, contentDescription = null, tint = RTTeal, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "${item.tanggal} • ${item.waktu}", style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp))
                            }
                            Icon(imageVector = Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = RTTeal, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (list.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "Belum Ada Pengumuman",
                        message = "Informasi dan kegiatan terbaru dari pengurus $rtLabel akan tampil di sini.",
                        icon = Icons.Outlined.Announcement
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun DetailPengumumanScreen(
    pengumumanId: String,
    onBackClick: () -> Unit
) {
    val pengumumanList by AppRepository.pengumumanList.collectAsState()
    val item = pengumumanList.find { it.id == pengumumanId } ?: pengumumanList.firstOrNull() ?: MockData.pengumumanList.first()

    Scaffold(
        topBar = {
            RTTopAppBar(
                title = "Detail Pengumuman",
                showBackButton = true,
                onBackClick = onBackClick,
                showNotification = false
            )
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = item.judul,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = RTText,
                            fontSize = 22.sp
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Dipublikasikan oleh ${item.penulis} • ${item.tanggal}",
                        style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = RTBorder)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Outlined.AccessTime, contentDescription = null, tint = RTTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Waktu: ${item.waktu}", style = MaterialTheme.typography.bodyMedium.copy(color = RTText, fontWeight = FontWeight.SemiBold))
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Outlined.Place, contentDescription = null, tint = RTTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Lokasi: ${item.lokasi}", style = MaterialTheme.typography.bodyMedium.copy(color = RTText, fontWeight = FontWeight.SemiBold))
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Isi Pengumuman",
                        style = MaterialTheme.typography.labelLarge.copy(color = RTText, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.isi,
                        style = MaterialTheme.typography.bodyLarge.copy(color = RTText, lineHeight = 22.sp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun BantuanSosialScreen(
    onBackClick: () -> Unit
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val wargaList by AppRepository.wargaList.collectAsState()
    val currentWarga = AppRepository.getCurrentWarga(currentUser, wargaList)
    val list by AppRepository.programBansosList.collectAsState()
    val penerimaList by AppRepository.penerimaBansosList.collectAsState()
    val rtLabel = AppRepository.activeRtLabel()

    LaunchedEffect(Unit) {
        AppRepository.refreshAllData()
    }

    val myName = (currentWarga?.namaKepalaKeluarga ?: currentUser.fullName).trim()
    val myKk = currentWarga?.noKk?.trim().orEmpty()
    val myBansosRecords = penerimaList.filter { rec ->
        (myKk.isNotBlank() && rec.noKk == myKk) ||
            (myName.isNotBlank() && rec.namaPenerima.trim().equals(myName, ignoreCase = true))
    }

    Scaffold(
        topBar = {
            RTTopAppBar(
                title = "Bantuan Sosial",
                subtitle = "Program bantuan untuk warga $rtLabel",
                showBackButton = true,
                onBackClick = onBackClick,
                showNotification = false
            )
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                // Info banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RTMint)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Program bansos disalurkan secara transparan dan diverifikasi langsung oleh Pengurus $rtLabel.",
                        style = MaterialTheme.typography.bodySmall.copy(color = RTNavy, fontSize = 12.sp)
                    )
                }
            }

            if (myBansosRecords.isNotEmpty()) {
                items(myBansosRecords, key = { "my-${it.id}" }) { rec ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, RTTeal, RoundedCornerShape(14.dp)),
                        colors = CardDefaults.cardColors(containerColor = RTMint.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Status Penerima Keluarga Anda",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = RTTeal)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (rec.statusPenyaluran == "Disalurkan") RTTeal else RTWarning)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = rec.statusPenyaluran,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (rec.statusPenyaluran == "Disalurkan") RTWhite else RTAmber,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = rec.programNama,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 15.sp)
                            )
                            Text(
                                text = "Penerima: ${rec.namaPenerima} (${rec.blokRumah})${if (!rec.tanggalPenyaluran.isNullOrBlank()) " • Disalurkan ${rec.tanggalPenyaluran}" else ""}",
                                style = MaterialTheme.typography.bodySmall.copy(color = RTText, fontSize = 12.sp)
                            )
                        }
                    }
                }
            }

            items(list) { item ->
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
                                text = item.namaProgram,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = RTText, fontSize = 15.sp),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(RTMint)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(text = item.status, style = MaterialTheme.typography.labelSmall.copy(color = RTTeal, fontWeight = FontWeight.Bold, fontSize = 10.sp))
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(text = "Sasaran: ${item.kriteria}", style = MaterialTheme.typography.bodySmall.copy(color = RTMuted))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = "Periode: ${item.periode} • Kuota: ${item.kuota} Keluarga", style = MaterialTheme.typography.bodySmall.copy(color = RTMuted))
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun NotifikasiScreen(
    onBackClick: () -> Unit
) {
    val notifications by AppRepository.notifications.collectAsState()
    val notifs = notifications.filter { !it.forAdmin }
    val unreadCount = notifs.count { !it.isRead }

    LaunchedEffect(Unit) {
        AppRepository.refreshAllData()
    }

    Scaffold(
        topBar = {
            RTTopAppBar(
                title = "Notifikasi Warga",
                subtitle = if (unreadCount > 0) "$unreadCount pemberitahuan belum dibaca" else "Pengumuman, bansos & aktivitas Anda",
                showBackButton = true,
                onBackClick = onBackClick,
                showNotification = false
            )
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (unreadCount > 0) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { AppRepository.markAllWargaNotificationsAsRead() }) {
                            Icon(imageVector = Icons.Outlined.DoneAll, contentDescription = null, tint = RTTeal, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tandai Semua Dibaca", color = RTTeal, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            items(notifs, key = { it.id }) { notif ->
                val iconVec = when (notif.type) {
                    NotificationType.PENGUMUMAN -> Icons.Outlined.Campaign
                    NotificationType.BANSOS -> Icons.Outlined.VolunteerActivism
                    NotificationType.PEMBAYARAN, NotificationType.TAGIHAN -> Icons.Outlined.Payments
                    else -> Icons.Outlined.Notifications
                }
                val badgeBg = when (notif.type) {
                    NotificationType.PENGUMUMAN -> RTMint
                    NotificationType.BANSOS -> RTWarning
                    NotificationType.PEMBAYARAN, NotificationType.TAGIHAN -> RTMint
                    else -> RTCanvas
                }
                val badgeFg = when (notif.type) {
                    NotificationType.PENGUMUMAN -> RTTeal
                    NotificationType.BANSOS -> RTAmber
                    NotificationType.PEMBAYARAN, NotificationType.TAGIHAN -> RTNavy
                    else -> RTMuted
                }
                val badgeLabel = when (notif.type) {
                    NotificationType.PENGUMUMAN -> "PENGUMUMAN"
                    NotificationType.BANSOS -> "BANSOS"
                    NotificationType.PEMBAYARAN, NotificationType.TAGIHAN -> "IURAN"
                    else -> "INFO"
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, if (!notif.isRead) RTTeal else RTBorder, RoundedCornerShape(14.dp))
                        .clickable { AppRepository.markNotificationAsRead(notif.id) },
                    colors = CardDefaults.cardColors(containerColor = RTWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeBg)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = badgeFg,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        )
                                    )
                                }
                                Text(
                                    text = notif.timestamp,
                                    style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 10.sp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = notif.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = RTText, fontSize = 14.sp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = notif.message,
                                style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp, lineHeight = 17.sp)
                            )
                        }
                    }
                }
            }

            if (notifs.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "Belum Ada Notifikasi",
                        message = "Pemberitahuan pengumuman RT, program bantuan sosial (bansos), dan tagihan Anda akan tampil di sini.",
                        icon = Icons.Outlined.NotificationsNone
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun ProfilKeluargaScreen(
    onLogout: () -> Unit
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val wargaList by AppRepository.wargaList.collectAsState()
    val currentWarga = AppRepository.getCurrentWarga(currentUser, wargaList)
    val rtLabel = currentUser.rtLabel.ifBlank { AppRepository.activeRtLabel() }
    val rwLabel = currentUser.rwLabel.ifBlank { AppRepository.activeRwLabel() }
    val displayNama = (currentWarga?.namaKepalaKeluarga ?: currentUser.fullName).ifBlank { "Warga $rtLabel" }
    val displayBlok = (currentWarga?.blokRumah ?: currentUser.address.substringBefore(", RT")).ifBlank { rtLabel }
    val displayNoKk = currentWarga?.noKk?.ifBlank { "-" } ?: "-"
    val displayNoHp = (currentWarga?.noHp ?: currentUser.phoneNumber).ifBlank { "-" }
    val displayAnggota = currentWarga?.jumlahAnggota ?: 1
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            RTTopAppBar(
                title = "Profil Keluarga",
                subtitle = "Data kependudukan $rtLabel",
                showBackButton = false,
                showNotification = false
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

            // User Info Header
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(RoundedCornerShape(35.dp))
                            .background(RTNavy),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayNama.split(" ").filter { it.isNotBlank() }.take(2).map { it.take(1).uppercase() }.joinToString("").ifEmpty { "W" },
                            style = MaterialTheme.typography.titleLarge.copy(color = RTWhite, fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = displayNama,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTText, fontSize = 18.sp)
                    )
                    Text(
                        text = "Kepala Keluarga • $displayBlok",
                        style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 13.sp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Detail Data KK
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(text = "Informasi Kependudukan", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTText, fontSize = 15.sp))
                    Spacer(modifier = Modifier.height(12.dp))

                    ProfileItemRow("Nomor Kartu Keluarga", displayNoKk)
                    ProfileItemRow("Alamat / Blok", "$displayBlok, $rtLabel / $rwLabel")
                    ProfileItemRow("Nomor Ponsel", displayNoHp)
                    ProfileItemRow("Jumlah Anggota", "$displayAnggota Jiwa")
                    ProfileItemRow("Status Iuran", "Aktif (Iuran Bulanan)")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Keamanan Akun & Ganti Kata Sandi
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Keamanan Akun",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 15.sp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showChangePasswordDialog = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(RTMint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Outlined.Lock, contentDescription = null, tint = RTTeal, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Ganti Kata Sandi Akun", style = MaterialTheme.typography.labelLarge.copy(color = RTText, fontWeight = FontWeight.Bold))
                            Text(text = "Perbarui kata sandi untuk keamanan akses data warga", style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 11.sp))
                        }
                        Icon(imageVector = Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = RTMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Logout Button
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RTRed),
                border = androidx.compose.foundation.BorderStroke(1.dp, RTRed.copy(alpha = 0.7f))
            ) {
                Icon(imageVector = Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Keluar dari Akun", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showChangePasswordDialog) {
        com.example.rtconnect.ui.screens.admin.ChangePasswordDialog(
            userId = currentUser.id,
            title = "Ganti Kata Sandi Warga",
            onDismiss = { showChangePasswordDialog = false }
        )
    }
}

@Composable
fun ProfileItemRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(color = RTMuted, fontSize = 13.sp),
            modifier = Modifier.weight(0.42f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            style = MaterialTheme.typography.labelLarge.copy(color = RTText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
            modifier = Modifier.weight(0.58f)
        )
    }
}
