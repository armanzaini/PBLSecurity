package com.example.rtconnect.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rtconnect.data.model.StatusLaporan
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.navigation.Screen
import com.example.rtconnect.ui.theme.*

// CompositionLocal to open drawer & notification center from any admin screen without prop-drilling
val LocalAdminMenuAction = compositionLocalOf<(() -> Unit)?> { null }
val LocalAdminNotificationAction = compositionLocalOf<(() -> Unit)?> { null }

// 1. Admin Bottom Navigation Bar (5 Tabs)
@Composable
fun AdminBottomBar(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    val items = listOf(
        NavigationItem("admin_dashboard", "Beranda", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
        NavigationItem("admin_warga", "Warga", Icons.Outlined.People, Icons.Filled.People),
        NavigationItem("admin_pembayaran", "Iuran", Icons.Outlined.Payments, Icons.Filled.Payments),
        NavigationItem("admin_laporan", "Laporan", Icons.Outlined.Campaign, Icons.Filled.Campaign),
        NavigationItem("admin_profil", "Profil", Icons.Outlined.Person, Icons.Filled.Person)
    )

    Surface(
        color = RTWhite,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = RTBorder.copy(alpha = 0.7f))
            NavigationBar(
                containerColor = RTWhite,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = 68.dp)
            ) {
                items.forEach { item ->
                    val selected = currentRoute == item.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onNavigate(item.route) },
                        icon = {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.title,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                text = item.title,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                )
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = RTNavy,
                            selectedTextColor = RTNavy,
                            unselectedIconColor = RTMuted,
                            unselectedTextColor = RTMuted,
                            indicatorColor = RTMint
                        )
                    )
                }
            }
        }
    }
}

// 2. Mobile Admin Top App Bar with Chairman Profile and Sidebar Drawer Trigger
@Composable
fun AdminTopAppBar(
    title: String = "RT CONNECT",
    subtitle: String = "Panel Ketua RT 06",
    unreadNotifCount: Int? = null,
    onNotificationClick: (() -> Unit)? = null,
    showBack: Boolean = false,
    onBackClick: () -> Unit = {},
    onMenuClick: (() -> Unit)? = null
) {
    val drawerAction = onMenuClick ?: LocalAdminMenuAction.current
    val notifAction = onNotificationClick ?: LocalAdminNotificationAction.current
    val notifications by AppRepository.notifications.collectAsState()
    val resolvedUnreadCount = unreadNotifCount ?: notifications.count { !it.isRead && it.forAdmin }

    Surface(
        color = RTWhite,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (showBack) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RTCanvas)
                                .border(1.dp, RTBorder, RoundedCornerShape(12.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Kembali",
                                tint = RTNavy,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    } else {
                        IconButton(
                            onClick = { drawerAction?.invoke() },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RTCanvas)
                                .border(1.dp, RTBorder, RoundedCornerShape(12.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = "Buka Menu Sidebar",
                                tint = RTNavy,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = RTNavy,
                                fontSize = 18.sp,
                                letterSpacing = 0.3.sp
                            )
                        )
                        Text(
                            text = subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(color = RTMuted, fontSize = 11.sp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RTCanvas)
                        .border(1.dp, RTBorder, RoundedCornerShape(12.dp))
                        .clickable(enabled = notifAction != null) { notifAction?.invoke() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Pusat Aktivitas",
                        tint = RTNavy,
                        modifier = Modifier.size(21.dp)
                    )
                    if (resolvedUnreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(7.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(RTRed)
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = RTBorder.copy(alpha = 0.7f))
        }
    }
}

// 2b. Sidebar Navigasi Pengurus RT
@Composable
fun AdminNavigationDrawerContent(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit = {}
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val wargaList by AppRepository.wargaList.collectAsState()
    val tagihanList by AppRepository.tagihanList.collectAsState()
    val laporanList by AppRepository.laporanList.collectAsState()
    val pengumumanList by AppRepository.pengumumanList.collectAsState()

    val rtLabel = currentUser.rtLabel.ifBlank { AppRepository.activeRtLabel() }
    val rwLabel = currentUser.rwLabel.ifBlank { AppRepository.activeRwLabel() }
    val displayName = currentUser.fullName.ifBlank { "Ketua $rtLabel" }
    val baruCount = laporanList.count { it.status == StatusLaporan.BARU }
    val prosesIuranCount = tagihanList.count { it.status == com.example.rtconnect.data.model.StatusIuran.MENUNGGU_KONFIRMASI }
    val publishedCount = pengumumanList.count { it.isPublished }
    val blankClickInteraction = remember { MutableInteractionSource() }

    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 310.dp),
        drawerContainerColor = RTWhite,
        drawerTonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = blankClickInteraction,
                    indication = null,
                    onClick = onCloseDrawer
                )
                .verticalScroll(rememberScrollState())
        ) {
            // Header: Dark Navy Profile Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RTNavy)
                    .statusBarsPadding()
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RTMint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = rtLabel.replace(" ", "").take(4).uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = RTTeal,
                                    fontSize = 14.sp
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(RTTeal.copy(alpha = 0.3f))
                                .border(1.dp, RTTeal, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "PENGURUS AKTIF",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = RTMint,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "RT CONNECT",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = RTWhite,
                            fontSize = 20.sp,
                            letterSpacing = 0.5.sp
                        )
                    )
                    Text(
                        text = "$displayName • Ketua $rtLabel",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = RTWhite.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    )
                    Text(
                        text = "Lingkungan $rtLabel / $rwLabel",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = RTWhite.copy(alpha = 0.65f),
                            fontSize = 11.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Section 1: Menu Utama
            DrawerSectionHeader("MENU UTAMA (NAVIGASI)")

            DrawerItem(
                label = "Beranda",
                icon = Icons.Outlined.Dashboard,
                selected = currentRoute == Screen.AdminDashboard.route,
                onClick = { onNavigate(Screen.AdminDashboard.route) }
            )
            DrawerItem(
                label = "Data Warga",
                icon = Icons.Outlined.People,
                selected = currentRoute == Screen.AdminWarga.route,
                badge = "${wargaList.size} KK",
                onClick = { onNavigate(Screen.AdminWarga.route) }
            )
            DrawerItem(
                label = "Pembayaran Iuran",
                icon = Icons.Outlined.Payments,
                selected = currentRoute == Screen.AdminPembayaran.route,
                badge = if (prosesIuranCount > 0) "$prosesIuranCount Proses" else "Tunai",
                badgeColor = if (prosesIuranCount > 0) RTWarning else RTMint,
                badgeTextColor = if (prosesIuranCount > 0) RTAmber else RTTeal,
                onClick = { onNavigate(Screen.AdminPembayaran.route) }
            )
            DrawerItem(
                label = "Laporan & Aduan",
                icon = Icons.Outlined.Campaign,
                selected = currentRoute == Screen.AdminLaporan.route,
                badge = if (baruCount > 0) "$baruCount Baru" else null,
                badgeColor = RTDanger,
                badgeTextColor = RTRed,
                onClick = { onNavigate(Screen.AdminLaporan.route) }
            )
            DrawerItem(
                label = "Profil Pengurus",
                icon = Icons.Outlined.Person,
                selected = currentRoute == Screen.AdminProfil.route,
                onClick = { onNavigate(Screen.AdminProfil.route) }
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = RTBorder, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(modifier = Modifier.height(8.dp))

            // Section 2: Kelola Lingkungan & Keuangan
            DrawerSectionHeader("KELOLA LINGKUNGAN & KEUANGAN")

            DrawerItem(
                label = "Kategori & Tarif Iuran",
                icon = Icons.Outlined.Tune,
                selected = currentRoute == Screen.AdminKategori.route,
                onClick = { onNavigate(Screen.AdminKategori.route) }
            )
            DrawerItem(
                label = "Pengumuman RT",
                icon = Icons.Outlined.Announcement,
                selected = currentRoute == Screen.AdminPengumuman.route,
                badge = "$publishedCount Terbit",
                onClick = { onNavigate(Screen.AdminPengumuman.route) }
            )
            DrawerItem(
                label = "Bantuan Sosial (Bansos)",
                icon = Icons.Outlined.VolunteerActivism,
                selected = currentRoute == Screen.AdminBansos.route,
                badge = "Privat",
                badgeColor = RTWarning,
                badgeTextColor = RTAmber,
                onClick = { onNavigate(Screen.AdminBansos.route) }
            )
            DrawerItem(
                label = "Statistik Lingkungan",
                icon = Icons.Outlined.BarChart,
                selected = currentRoute == Screen.AdminStatistik.route,
                badge = "Grafik",
                onClick = { onNavigate(Screen.AdminStatistik.route) }
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = RTBorder, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(modifier = Modifier.height(8.dp))

            // Section 3: Akun & Sesi
            DrawerSectionHeader("SISTEM & AKUN")

            DrawerItem(
                label = "Notifikasi Pengurus",
                icon = Icons.Outlined.Notifications,
                selected = currentRoute == Screen.AdminNotifikasi.route,
                onClick = { onNavigate(Screen.AdminNotifikasi.route) }
            )
            DrawerItem(
                label = "Keluar dari Akun",
                icon = Icons.Outlined.ExitToApp,
                selected = false,
                iconColor = RTRed,
                textColor = RTRed,
                onClick = onLogout
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Footer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "RT CONNECT • Panel Administrasi $rtLabel",
                    style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 10.sp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DrawerSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            color = RTMuted,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp
        ),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
    )
}

@Composable
private fun DrawerItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badge: String? = null,
    badgeColor: Color = RTMint,
    badgeTextColor: Color = RTTeal,
    iconColor: Color? = null,
    textColor: Color? = null,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor ?: if (selected) RTNavy else RTText,
                        fontSize = 13.sp
                    )
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = badgeTextColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
            }
        },
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor ?: if (selected) RTNavy else RTMuted,
                modifier = Modifier.size(20.dp)
            )
        },
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = RTMint.copy(alpha = 0.5f),
            unselectedContainerColor = Color.Transparent
        ),
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .height(48.dp)
    )
}

// 3. Stat Card Mobile Component
@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    badgeText: String? = null,
    badgeColor: Color = RTMint,
    badgeTextColor: Color = RTTeal,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .height(128.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, RTBorder, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = RTWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Area Atas: Judul dan Badge (tinggi slot seragam agar garis awal selalu sejajar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = RTMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp
                    )
                )
                if (badgeText != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor)
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = badgeText,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = badgeTextColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                lineHeight = 12.sp
                            )
                        )
                    }
                } else if (icon != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = RTNavy,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Area Tengah: Angka / Nilai Utama (posisi vertikal & ukuran seragam)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = value,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = RTNavy,
                        fontSize = 21.sp,
                        lineHeight = 26.sp
                    )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Area Bawah: Deskripsi / Informasi Pendukung (maks 2 baris, top-aligned)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = subtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = RTMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 15.sp
                    )
                )
            }
        }
    }
}

// 4. Bar Chart for Monthly Payments (Native Compose Canvas)
@Composable
fun MonthlyPaymentBarChart(
    months: List<String> = listOf("Jul", "Agu", "Sep", "Okt", "Nov"),
    values: List<Float> = listOf(0.85f, 0.90f, 0.95f, 0.92f, 0.88f), // percentage paid
    nominalLabels: List<String> = listOf("Rp1.02M", "Rp1.08M", "Rp1.14M", "Rp1.10M", "Rp1.06M"),
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = RTWhite)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Judul & Subjudul
            Text(
                text = "Tren Pembayaran Iuran Sampah",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = RTText,
                    fontSize = 15.sp
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Persentase kepatuhan warga (5 Bulan Terakhir)",
                    style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 11.sp),
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(RTMint)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Rata-rata 90%",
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

            Spacer(modifier = Modifier.height(20.dp))

            // Chart Bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                months.forEachIndexed { index, month ->
                    val pct = values.getOrElse(index) { 0.5f }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${(pct * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RTNavy)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height((pct * 80).dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (index == months.lastIndex) RTTeal else RTNavy)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = month,
                            style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

// 5. Empty State Component
@Composable
fun EmptyStateView(
    title: String,
    message: String,
    icon: ImageVector = Icons.Outlined.Inbox,
    actionText: String? = null,
    onActionClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(RTMint.copy(alpha = 0.6f))
                .border(1.dp, RTTeal.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = RTTeal, modifier = Modifier.size(32.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style = MaterialTheme.typography.labelLarge.copy(color = RTText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(color = RTMuted, fontSize = 13.sp, lineHeight = 19.sp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        if (actionText != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onActionClick,
                modifier = Modifier.heightIn(min = 46.dp),
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RTTeal, contentColor = RTWhite)
            ) {
                Text(text = actionText, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = RTWhite)
            }
        }
    }
}

// 6. Confirmation Dialog
@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmText: String = "Ya, Lanjutkan",
    dismissText: String = "Batal",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title, fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 18.sp)
        },
        text = {
            Text(text = message, style = MaterialTheme.typography.bodyMedium.copy(color = RTText, lineHeight = 20.sp))
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = 46.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) RTRed else RTTeal,
                    contentColor = RTWhite
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = confirmText, fontWeight = FontWeight.Bold, color = RTWhite)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 46.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, RTBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = dismissText, color = RTMuted, fontWeight = FontWeight.Medium)
            }
        },
        containerColor = RTWhite,
        shape = RoundedCornerShape(20.dp)
    )
}
