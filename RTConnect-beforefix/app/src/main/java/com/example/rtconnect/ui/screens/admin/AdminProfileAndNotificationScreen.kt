package com.example.rtconnect.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.rtconnect.data.model.ActivityCategory
import com.example.rtconnect.data.model.ActivityLog
import com.example.rtconnect.data.model.AlertPriority
import com.example.rtconnect.data.model.AppNotification
import com.example.rtconnect.data.model.UserRole
import com.example.rtconnect.data.repository.AppRepository
import java.time.LocalDate
import com.example.rtconnect.ui.components.AdminTopAppBar
import com.example.rtconnect.ui.components.EmptyStateView
import com.example.rtconnect.ui.screens.warga.ProfileItemRow
import com.example.rtconnect.ui.theme.*

@Composable
fun AdminProfileScreen(
    onLogout: () -> Unit
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val rtLabel = currentUser.rtLabel.ifBlank { AppRepository.activeRtLabel() }
    val rwLabel = currentUser.rwLabel.ifBlank { AppRepository.activeRwLabel() }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            AdminTopAppBar(
                title = "Profil Pengurus",
                subtitle = "Ketua $rtLabel / $rwLabel",
                showBack = false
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

            // Ketua RT Avatar & Header
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(RTNavy),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "RT",
                            style = MaterialTheme.typography.titleLarge.copy(color = RTWhite, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = currentUser.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 19.sp)
                    )
                    Text(
                        text = "Ketua $rtLabel • Lingkungan Siaga",
                        style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 13.sp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Detail Akun Pengurus
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Informasi Akun & Jabatan",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 15.sp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    ProfileItemRow("Jabatan", "Ketua $rtLabel / $rwLabel")
                    ProfileItemRow("Nama Lengkap", currentUser.fullName)
                    ProfileItemRow("Nama Pengguna", currentUser.username.ifBlank { currentUser.email.substringBefore("@") })
                    ProfileItemRow("Nomor WhatsApp", currentUser.phoneNumber)
                    ProfileItemRow("Email Resmi", currentUser.email)
                    ProfileItemRow("Alamat Pos RT", currentUser.address)
                    ProfileItemRow("Status Akun", "Pengurus $rtLabel (Aktif)")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Keamanan Akun",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 15.sp)
                    )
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
                            Text(text = "Perbarui kata sandi untuk keamanan akses panel pengurus", style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 11.sp))
                        }
                        Icon(imageVector = Icons.Outlined.ChevronRight, contentDescription = null, tint = RTMuted, modifier = Modifier.size(20.dp))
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
        ChangePasswordDialog(
            userId = currentUser.id,
            title = "Ganti Kata Sandi Pengurus",
            onDismiss = { showChangePasswordDialog = false }
        )
    }
}

@Composable
fun ChangePasswordDialog(
    userId: String = "",
    title: String = "Ganti Kata Sandi",
    onDismiss: () -> Unit
) {
    var oldPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var oldPassVisible by remember { mutableStateOf(false) }
    var newPassVisible by remember { mutableStateOf(false) }
    var confirmPassVisible by remember { mutableStateOf(false) }
    var successMsg by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = RTWhite)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Outlined.Lock, contentDescription = null, tint = RTNavy)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 18.sp))
                }
                Spacer(modifier = Modifier.height(14.dp))

                if (successMsg) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RTMint)
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = RTTeal)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Kata sandi berhasil diperbarui!", color = RTNavy, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RTNavy, contentColor = RTWhite)
                    ) {
                        Text("Selesai", fontWeight = FontWeight.Bold, color = RTWhite)
                    }
                } else {
                    if (errorMsg != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(RTDanger)
                                .padding(10.dp)
                        ) {
                            Text(text = errorMsg ?: "", color = RTRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    FormLabel("Kata Sandi Lama:")
                    OutlinedTextField(
                        value = oldPass,
                        onValueChange = { oldPass = it; errorMsg = null },
                        placeholder = { Text("Masukkan sandi saat ini", color = RTMuted, fontSize = 12.sp) },
                        visualTransformation = if (oldPassVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { oldPassVisible = !oldPassVisible }) {
                                Icon(
                                    imageVector = if (oldPassVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = RTMuted
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    FormLabel("Kata Sandi Baru (Min. 6 Karakter):")
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it; errorMsg = null },
                        placeholder = { Text("Masukkan sandi baru", color = RTMuted, fontSize = 12.sp) },
                        visualTransformation = if (newPassVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { newPassVisible = !newPassVisible }) {
                                Icon(
                                    imageVector = if (newPassVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = RTMuted
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    FormLabel("Konfirmasi Kata Sandi Baru:")
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it; errorMsg = null },
                        placeholder = { Text("Ulangi kata sandi baru", color = RTMuted, fontSize = 12.sp) },
                        visualTransformation = if (confirmPassVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { confirmPassVisible = !confirmPassVisible }) {
                                Icon(
                                    imageVector = if (confirmPassVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = RTMuted
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(8.dp)) { Text("Batal") }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                if (oldPass.isBlank()) {
                                    errorMsg = "Kata sandi lama wajib diisi."
                                    return@Button
                                }
                                if (newPass.length < 6) {
                                    errorMsg = "Kata sandi baru minimal 6 karakter."
                                    return@Button
                                }
                                if (newPass != confirmPass) {
                                    errorMsg = "Konfirmasi kata sandi tidak cocok."
                                    return@Button
                                }
                                val res = AppRepository.changePassword(userId, oldPass, newPass)
                                if (res.isSuccess) {
                                    successMsg = true
                                    errorMsg = null
                                } else {
                                    errorMsg = res.exceptionOrNull()?.message ?: "Gagal mengganti kata sandi."
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RTNavy, contentColor = RTWhite),
                            enabled = newPass.isNotEmpty() && confirmPass.isNotEmpty()
                        ) {
                            Text("Simpan Sandi", fontWeight = FontWeight.Bold, color = RTWhite)
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// PUSAT NOTIFIKASI & RIWAYAT AKTIVITAS ADMIN (ACTIVITY ALERT CENTER)
// -----------------------------------------------------------------------------
@Composable
fun AdminNotificationScreen(
    onBackClick: () -> Unit
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val notifications by AppRepository.notifications.collectAsState()
    val activityLogs by AppRepository.activityLogs.collectAsState()

    val isAdmin = currentUser.role == UserRole.ADMIN
    val adminNotifs = if (isAdmin) notifications.filter { it.forAdmin } else emptyList()
    val visibleLogs = if (isAdmin) activityLogs else emptyList()
    val unreadCount = adminNotifs.count { !it.isRead }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Peringatan, 1 = Riwayat Aktivitas
    var selectedPriority by remember { mutableStateOf<AlertPriority?>(null) }
    var selectedCategory by remember { mutableStateOf<ActivityCategory?>(null) }
    var selectedDateFilter by remember { mutableStateOf("SEMUA") } // SEMUA, HARI_INI, 7_HARI

    var detailAlert by remember { mutableStateOf<AppNotification?>(null) }
    var detailLog by remember { mutableStateOf<ActivityLog?>(null) }

    val todayStr = remember { LocalDate.now().toString() }
    val sevenDaysAgoStr = remember { LocalDate.now().minusDays(7).toString() }

    val filteredNotifs = adminNotifs.filter { n ->
        val matchesPriority = selectedPriority == null || n.priority == selectedPriority
        val matchesCategory = selectedCategory == null || n.category == selectedCategory
        val matchesDate = when (selectedDateFilter) {
            "HARI_INI" -> n.dateIso == todayStr || n.dateIso.isBlank()
            "7_HARI" -> n.dateIso.isBlank() || n.dateIso >= sevenDaysAgoStr
            else -> true
        }
        matchesPriority && matchesCategory && matchesDate
    }

    val filteredLogs = visibleLogs.filter { l ->
        val matchesPriority = selectedPriority == null || l.priority == selectedPriority
        val matchesCategory = selectedCategory == null || l.category == selectedCategory
        val matchesDate = when (selectedDateFilter) {
            "HARI_INI" -> l.dateIso == todayStr || l.dateIso.isBlank()
            "7_HARI" -> l.dateIso.isBlank() || l.dateIso >= sevenDaysAgoStr
            else -> true
        }
        matchesPriority && matchesCategory && matchesDate
    }

    Scaffold(
        topBar = {
            AdminTopAppBar(
                title = "Pusat Aktivitas & Peringatan",
                subtitle = "$unreadCount peringatan belum dibaca",
                unreadNotifCount = unreadCount,
                showBack = true,
                onBackClick = onBackClick
            )
        },
        containerColor = RTCanvas
    ) { paddingValues ->
        if (!isAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    title = "Akses Dibatasi",
                    message = "Catatan aktivitas administratif hanya dapat diakses oleh pengurus RT.",
                    icon = Icons.Outlined.Lock
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Minimalist Segmented Tab: [ Peringatan ] [ Riwayat Aktivitas ]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RTWhite)
                        .border(1.dp, RTBorder, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "Peringatan ($unreadCount)" to 0,
                        "Riwayat (${visibleLogs.size})" to 1
                    ).forEach { (label, idx) ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) RTNavy else Color.Transparent)
                                .clickable { selectedTab = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (active) RTWhite else RTMuted,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }

                // Filter Chips: Prioritas, Kategori & Tanggal
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedPriority == null && selectedCategory == null && selectedDateFilter == "SEMUA",
                            onClick = {
                                selectedPriority = null
                                selectedCategory = null
                                selectedDateFilter = "SEMUA"
                            },
                            label = { Text("Semua", fontSize = 11.sp) }
                        )
                    }
                    AlertPriority.entries.forEach { prio ->
                        item {
                            FilterChip(
                                selected = selectedPriority == prio,
                                onClick = { selectedPriority = if (selectedPriority == prio) null else prio },
                                label = { Text(prio.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    ActivityCategory.entries.forEach { cat ->
                        item {
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = selectedDateFilter == "HARI_INI",
                            onClick = { selectedDateFilter = if (selectedDateFilter == "HARI_INI") "SEMUA" else "HARI_INI" },
                            label = { Text("Hari Ini", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedDateFilter == "7_HARI",
                            onClick = { selectedDateFilter = if (selectedDateFilter == "7_HARI") "SEMUA" else "7_HARI" },
                            label = { Text("7 Hari", fontSize = 11.sp) }
                        )
                    }
                }

                // "Tandai Semua Dibaca" row on Peringatan tab
                if (selectedTab == 0 && unreadCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { AppRepository.markAllAdminNotificationsAsRead() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DoneAll,
                                contentDescription = null,
                                tint = RTTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tandai Semua Dibaca",
                                color = RTTeal,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Content List
                if (selectedTab == 0) {
                    if (filteredNotifs.isEmpty()) {
                        EmptyStateView(
                            title = "Tidak Ada Peringatan",
                            message = "Belum ada peringatan aktivitas penting sesuai filter yang dipilih.",
                            icon = Icons.Outlined.NotificationsNone
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredNotifs, key = { it.id }) { item ->
                                val (prioBg, prioColor) = priorityColors(item.priority)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            1.dp,
                                            if (!item.isRead) RTTeal else RTBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            AppRepository.markNotificationAsRead(item.id)
                                            detailAlert = item
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (!item.isRead) RTMint.copy(alpha = 0.22f) else RTWhite
                                    ),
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
                                                .background(prioBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = when (item.priority) {
                                                    AlertPriority.HIGH -> Icons.Outlined.WarningAmber
                                                    AlertPriority.MEDIUM -> Icons.Outlined.NotificationsActive
                                                    AlertPriority.LOW -> Icons.Outlined.Info
                                                },
                                                contentDescription = null,
                                                tint = prioColor,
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
                                                Text(
                                                    text = item.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = RTNavy,
                                                        fontSize = 14.sp
                                                    )
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(prioBg)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = item.priority.label,
                                                        color = prioColor,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = item.message,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = RTText,
                                                    fontSize = 12.sp,
                                                    lineHeight = 17.sp
                                                )
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${item.category.label}${if (!item.actorName.isNullOrBlank()) " • ${item.actorName}" else ""}",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                    style = MaterialTheme.typography.labelSmall.copy(color = RTMuted, fontSize = 11.sp)
                                                )
                                                Text(
                                                    text = item.timestamp,
                                                    style = MaterialTheme.typography.labelSmall.copy(color = RTMuted, fontSize = 10.sp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredLogs.isEmpty()) {
                        EmptyStateView(
                            title = "Belum Ada Riwayat Aktivitas",
                            message = "Catatan aktivitas administratif akan tersimpan secara permanen di sini.",
                            icon = Icons.Outlined.History
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredLogs, key = { it.id }) { log ->
                                val (prioBg, prioColor) = priorityColors(log.priority)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, RTBorder, RoundedCornerShape(14.dp))
                                        .clickable { detailLog = log },
                                    colors = CardDefaults.cardColors(containerColor = RTWhite),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = log.action,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = RTNavy,
                                                    fontSize = 14.sp
                                                )
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(prioBg)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = log.priority.label,
                                                    color = prioColor,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = log.description,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall.copy(color = RTText, fontSize = 12.sp)
                                        )
                                        if (!log.beforeData.isNullOrBlank() || !log.afterData.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "${log.beforeData ?: "-"}  →  ${log.afterData ?: "Dihapus"}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = RTTeal,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp
                                                )
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "${log.actorName} • ${log.createdAt.ifBlank { log.timeAgo }}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall.copy(color = RTMuted, fontSize = 11.sp)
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

    // Detail Dialog for Alert or Activity Log
    val linkedLog = detailAlert?.activityLogId?.let { id -> visibleLogs.find { it.id == id } }
    val activeLog = detailLog ?: linkedLog
    if (detailAlert != null || detailLog != null) {
        val titleText = detailAlert?.title ?: detailLog?.action ?: ""
        val descText = detailAlert?.message ?: detailLog?.description ?: ""
        val prio = detailAlert?.priority ?: detailLog?.priority ?: AlertPriority.LOW
        val cat = detailAlert?.category ?: detailLog?.category ?: ActivityCategory.ADMINISTRASI
        val actor = detailAlert?.actorName ?: detailLog?.actorName ?: "Administrator"
        val timeText = activeLog?.createdAt?.ifBlank { detailAlert?.timestamp ?: "" } ?: (detailAlert?.timestamp ?: "")
        val (prioBg, prioColor) = priorityColors(prio)

        AlertDialog(
            onDismissRequest = {
                detailAlert = null
                detailLog = null
            },
            containerColor = RTWhite,
            shape = RoundedCornerShape(20.dp),
            title = {
                Column {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(prioBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${prio.label} • ${cat.label}",
                            color = prioColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = titleText,
                        fontWeight = FontWeight.Bold,
                        color = RTNavy,
                        fontSize = 17.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = descText, color = RTText, fontSize = 13.sp, lineHeight = 19.sp)
                    HorizontalDivider(color = RTBorder)
                    Text(text = "Pelaku: $actor", color = RTMuted, fontSize = 12.sp)
                    if (timeText.isNotBlank()) {
                        Text(text = "Waktu: $timeText", color = RTMuted, fontSize = 12.sp)
                    }
                    if (activeLog != null && (!activeLog.beforeData.isNullOrBlank() || !activeLog.afterData.isNullOrBlank())) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(RTCanvas)
                                .padding(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!activeLog.beforeData.isNullOrBlank()) {
                                    Text(text = "Sebelum: ${activeLog.beforeData}", color = RTMuted, fontSize = 11.sp)
                                }
                                if (!activeLog.afterData.isNullOrBlank()) {
                                    Text(text = "Sesudah: ${activeLog.afterData}", color = RTTeal, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        detailAlert = null
                        detailLog = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RTTeal)
                ) {
                    Text("Tutup", color = RTWhite, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

private fun priorityColors(priority: AlertPriority): Pair<Color, Color> {
    return when (priority) {
        AlertPriority.HIGH -> RTDanger to RTRed
        AlertPriority.MEDIUM -> RTWarning to RTAmber
        AlertPriority.LOW -> RTMint to RTTeal
    }
}
