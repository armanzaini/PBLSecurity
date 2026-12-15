package com.example.rtconnect.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rtconnect.data.model.StatusIuran
import com.example.rtconnect.data.model.StatusLaporan
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RTTopAppBar(
    title: String = "RT CONNECT",
    subtitle: String? = null,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    showNotification: Boolean = true,
    onNotificationClick: () -> Unit = {}
) {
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
                    if (showBackButton) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RTCanvas)
                                .border(1.dp, RTBorder, RoundedCornerShape(12.dp))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = RTNavy,
                                modifier = Modifier.size(20.dp)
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
                                fontSize = if (subtitle != null) 18.sp else 20.sp,
                                letterSpacing = 0.3.sp
                            )
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = RTMuted,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }

                if (showNotification) {
                    val notifications by AppRepository.notifications.collectAsState()
                    val unreadWargaCount = notifications.count { !it.forAdmin && !it.isRead }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RTCanvas)
                            .border(1.dp, RTBorder, RoundedCornerShape(12.dp))
                            .clickable { onNotificationClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifikasi",
                            tint = RTNavy,
                            modifier = Modifier.size(21.dp)
                        )
                        if (unreadWargaCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(7.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(RTRed)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = RTBorder.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun RTBottomBar(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    val items = listOf(
        NavigationItem("warga_beranda", "Beranda", Icons.Outlined.Home, Icons.Filled.Home),
        NavigationItem("warga_riwayat", "Riwayat", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
        NavigationItem("warga_laporan", "Laporan", Icons.Outlined.Campaign, Icons.Filled.Campaign),
        NavigationItem("warga_profil", "Profil", Icons.Outlined.Person, Icons.Filled.Person)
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
                                modifier = Modifier.size(23.dp)
                            )
                        },
                        label = {
                            Text(
                                text = item.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                )
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = RTTeal,
                            selectedTextColor = RTTeal,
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

data class NavigationItem(
    val route: String,
    val title: String,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector
)

@Composable
fun RTButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = RoundedCornerShape(14.dp),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPrimary) RTTeal else RTWhite,
            contentColor = if (isPrimary) RTWhite else RTNavy,
            disabledContainerColor = RTBorder,
            disabledContentColor = RTMuted
        ),
        border = if (!isPrimary) androidx.compose.foundation.BorderStroke(1.dp, RTBorder) else null
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = if (isPrimary) RTWhite else RTNavy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        )
    }
}

@Composable
fun RTStatusBadge(
    statusIuran: StatusIuran? = null,
    statusLaporan: StatusLaporan? = null,
    modifier: Modifier = Modifier
) {
    val (text, bgColor, textColor) = when {
        statusIuran != null -> when (statusIuran) {
            StatusIuran.LUNAS -> Triple("LUNAS", RTMint, RTTeal)
            StatusIuran.BELUM_DIBAYAR, StatusIuran.BELUM_LUNAS -> Triple("BELUM BAYAR", RTDanger, RTRed)
            StatusIuran.MENUNGGU_PEMBAYARAN, StatusIuran.MENUNGGU_KONFIRMASI -> Triple("DIPROSES", RTWarning, RTAmber)
            StatusIuran.GAGAL -> Triple("DITOLAK", RTDanger, RTRed)
        }
        statusLaporan != null -> when (statusLaporan) {
            StatusLaporan.BARU -> Triple("BARU", RTDanger, RTRed)
            StatusLaporan.DIPROSES -> Triple("DIPROSES", RTWarning, RTAmber)
            StatusLaporan.SELESAI -> Triple("SELESAI", RTMint, RTTeal)
            StatusLaporan.DITOLAK -> Triple("DITOLAK", RTDanger, RTRed)
        }
        else -> Triple("", RTCanvas, RTMuted)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall.copy(
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.4.sp
            )
        )
    }
}

// -----------------------------------------------------------------------------
// SHIMMER LOADING EFFECT & SKELETON CARDS
// -----------------------------------------------------------------------------
@Composable
fun shimmerBrush(targetValue: Float = 1000f): Brush {
    val shimmerColors = listOf(
        Color(0xFFE2E8F0),
        Color(0xFFF1F5F9),
        Color(0xFFE2E8F0)
    )
    val transition = rememberInfiniteTransition(label = "shimmerTransition")
    val translateAnimation = transition.animateFloat(
        initialValue = 0f,
        targetValue = targetValue,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset.Zero,
        end = Offset(x = translateAnimation.value, y = translateAnimation.value)
    )
}

@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    height: Dp = 80.dp
) {
    val brush = shimmerBrush()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(brush)
    )
}

@Composable
fun WargaListSkeleton(
    count: Int = 4,
    modifier: Modifier = Modifier
) {
    val brush = shimmerBrush()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(count) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(brush)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(brush)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(brush)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 60.dp, height = 24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush)
                    )
                }
            }
        }
    }
}
