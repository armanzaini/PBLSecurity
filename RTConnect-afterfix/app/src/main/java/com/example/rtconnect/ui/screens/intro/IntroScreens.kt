package com.example.rtconnect.ui.screens.intro

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.rtconnect.R
import com.example.rtconnect.data.model.UserRole
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.navigation.Screen
import com.example.rtconnect.ui.theme.*
import com.example.rtconnect.util.SessionManager
import kotlinx.coroutines.delay

object PreferenceHelper {
    private const val PREF_NAME = "rtconnect_app_prefs"
    private const val KEY_TOS_ACCEPTED = "key_has_accepted_tos"

    fun isTosAccepted(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return sp.getBoolean(KEY_TOS_ACCEPTED, false)
    }

    fun setTosAccepted(context: Context, accepted: Boolean = true) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        sp.edit().putBoolean(KEY_TOS_ACCEPTED, accepted).apply()
    }
}

@Composable
fun SplashScreen(
    onNavigateNext: (targetRoute: String) -> Unit
) {
    val context = LocalContext.current
    val splashBgColor = Color(0xFF0A2A37)
    var isVideoReady by remember { mutableStateOf(false) }
    var hasNavigated by remember { mutableStateOf(false) }
    val mediaPlayerRef = remember { mutableStateOf<MediaPlayer?>(null) }

    val navigateNext = remember(context) {
        {
            if (!hasNavigated) {
                hasNavigated = true
                SessionManager.init(context)
                val hasAccepted = PreferenceHelper.isTosAccepted(context)
                if (!hasAccepted) {
                    onNavigateNext(Screen.TermsOfService.route)
                } else {
                    val savedSession = SessionManager.getValidSession(context)
                    if (savedSession != null) {
                        AppRepository.restoreSession(savedSession)
                        val target = when (savedSession.role) {
                            UserRole.SUPER_ADMIN -> Screen.SuperAdminDashboard.route
                            UserRole.ADMIN -> Screen.AdminDashboard.route
                            UserRole.WARGA -> Screen.Beranda.route
                        }
                        onNavigateNext(target)
                    } else {
                        onNavigateNext(Screen.Login.route)
                    }
                }
            }
        }
    }

    // Safety fallback so splash never hangs if video playback fails on any device
    LaunchedEffect(Unit) {
        delay(5000)
        navigateNext()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayerRef.value?.stop()
                mediaPlayerRef.value?.release()
            }
            mediaPlayerRef.value = null
        }
    }

    val coverAlpha by animateFloatAsState(
        targetValue = if (isVideoReady) 0f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "splash_cover_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(splashBgColor),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            val surface = Surface(surfaceTexture)
                            val videoUri = Uri.parse("android.resource://${ctx.packageName}/${R.raw.splash_animation}")
                            val player = MediaPlayer()
                            mediaPlayerRef.value = player
                            try {
                                player.setDataSource(ctx, videoUri)
                                player.setSurface(surface)
                                player.isLooping = false
                                player.setOnPreparedListener { mp ->
                                    val videoW = mp.videoWidth.toFloat()
                                    val videoH = mp.videoHeight.toFloat()
                                    if (videoW > 0f && videoH > 0f && width > 0 && height > 0) {
                                        val viewW = width.toFloat()
                                        val viewH = height.toFloat()
                                        val scale = minOf(viewW / videoW, viewH / videoH)
                                        val scaledW = videoW * scale
                                        val scaledH = videoH * scale
                                        val matrix = Matrix().apply {
                                            setScale(scaledW / viewW, scaledH / viewH, viewW / 2f, viewH / 2f)
                                        }
                                        setTransform(matrix)
                                    }
                                    mp.start()
                                }
                                player.setOnInfoListener { _, what, _ ->
                                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                        isVideoReady = true
                                    }
                                    false
                                }
                                player.setOnCompletionListener {
                                    navigateNext()
                                }
                                player.setOnErrorListener { _, _, _ ->
                                    navigateNext()
                                    true
                                }
                                player.prepareAsync()
                            } catch (_: Exception) {
                                navigateNext()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) = Unit

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            runCatching {
                                mediaPlayerRef.value?.release()
                            }
                            mediaPlayerRef.value = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                }
            }
        )

        // Solid background cover until first video frame renders to prevent black flash
        if (coverAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(coverAlpha)
                    .background(splashBgColor)
            )
        }
    }
}

@Composable
fun TermsOfServiceScreen(
    onAccepted: () -> Unit
) {
    val context = LocalContext.current
    var isChecked by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = RTCanvas,
        bottomBar = {
            Surface(
                shadowElevation = 2.dp,
                color = RTWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = RTBorder.copy(alpha = 0.7f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { isChecked = !isChecked }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { isChecked = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = RTTeal,
                                    checkmarkColor = RTWhite
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Saya telah membaca dan menyetujui Ketentuan Layanan & Kebijakan Privasi RTConnect.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = RTText,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (isChecked) {
                                    PreferenceHelper.setTosAccepted(context, true)
                                    onAccepted()
                                }
                            },
                            enabled = isChecked,
                            shape = RoundedCornerShape(14.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RTTeal,
                                disabledContainerColor = Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            Text(
                                text = "Setuju & Mulai Aplikasi",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = RTWhite,
                                    fontSize = 14.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(RTMint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = RTTeal,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = "Ketentuan Layanan",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = RTNavy,
                            fontSize = 20.sp
                        )
                    )
                    Text(
                        text = "Syarat penggunaan aplikasi RTConnect",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = RTMuted,
                            fontSize = 12.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Notice Card
            Card(
                colors = CardDefaults.cardColors(containerColor = RTMint.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = RTTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Langkah ini hanya muncul satu kali saat aplikasi pertama kali dipasang untuk memastikan keamanan & kenyamanan data warga RT.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = RTNavy,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Content Sections
            TosSection(
                number = "1",
                title = "Penggunaan Akun & Identitas Warga",
                content = "Aplikasi RTConnect ditujukan khusus untuk warga terdaftar serta pengurus lingkungan RT. Pengguna bertanggung jawab menjaga kerahasiaan kata sandi dan seluruh aktivitas pada akun masing-masing."
            )

            TosSection(
                number = "2",
                title = "Transparansi Iuran & Laporan",
                content = "Setiap data pembayaran iuran sampah, iuran warga, dan permohonan bansos dicatat secara digital untuk akuntabilitas. Laporan pengaduan lingkungan harus disampaikan secara beretika dan berdasarkan fakta."
            )

            TosSection(
                number = "3",
                title = "Privasi dan Perlindungan Data",
                content = "Informasi keluarga, nomor ponsel, dan data pribadi tidak akan disebarluaskan kepada pihak luar tanpa persetujuan. Sistem menggunakan enkripsi standar untuk melindungi keamanan identitas warga."
            )

            TosSection(
                number = "4",
                title = "Tanggung Jawab Pengurus RT",
                content = "Pengurus RT berkewajiban mengelola data warga secara bijaksana, menanggapi laporan tepat waktu, dan memberikan pembaruan pengumuman berkala bagi kemaslahatan bersama."
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TosSection(
    number: String,
    title: String,
    content: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, RTBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = RTWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(RTNavy),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = number,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = RTNavy,
                        fontSize = 14.sp
                    )
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = RTText,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                ),
                modifier = Modifier.padding(start = 34.dp)
            )
        }
    }
}

