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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.rtconnect.data.model.StatusIuran
import com.example.rtconnect.data.model.TagihanIuran
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.data.repository.MockData
import com.example.rtconnect.ui.components.EmptyStateView
import com.example.rtconnect.ui.components.RTButton
import com.example.rtconnect.ui.components.RTStatusBadge
import com.example.rtconnect.ui.components.RTTopAppBar
import com.example.rtconnect.ui.theme.*
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.rtconnect.util.DatabaseImage
import com.example.rtconnect.util.ImageBase64Helper
import com.example.rtconnect.util.NotificationHelper
import com.example.rtconnect.util.WhatsAppHelper
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.io.File

@Composable
fun BayarIuranScreen(
    onBackClick: () -> Unit,
    onPaymentSuccess: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by AppRepository.currentUser.collectAsState()
    val wargaList by AppRepository.wargaList.collectAsState()
    val currentWarga = AppRepository.getCurrentWarga(currentUser, wargaList)
    val tagihanList by AppRepository.tagihanList.collectAsState()
    val activePeriod by AppRepository.activeBillingPeriod.collectAsState()
    val tagihan = AppRepository.getTagihanAktifForWarga(currentWarga, currentUser, tagihanList, activePeriod)

    var fotoBuktiUri by remember { mutableStateOf<Uri?>(null) }
    var cameraImageUri by remember { mutableStateOf<Uri?>(null) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var showPrePaymentAlert by remember { mutableStateOf(false) }

    // Launcher: galeri foto bukti
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        fotoBuktiUri = uri
    }

    // Launcher: kamera foto bukti
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success) {
            fotoBuktiUri = cameraImageUri
        }
    }

    // Launcher: izin kamera
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            val photoFile = File.createTempFile("bukti_bayar_", ".jpg", context.externalCacheDir)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            cameraImageUri = uri
            cameraLauncher.launch(uri)
        }
    }

    fun openCamera() {
        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            val photoFile = File.createTempFile("bukti_bayar_", ".jpg", context.externalCacheDir)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            cameraImageUri = uri
            cameraLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Dialog Sumber Foto (Kamera / Galeri)
    if (showPhotoDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoDialog = false },
            title = { Text("Unggah Bukti Bayar Tunai", fontWeight = FontWeight.Bold, color = RTNavy) },
            text = { Text("Pilih sumber foto bukti kuitansi atau tanda terima pembayaran dari pengurus RT.") },
            confirmButton = {
                TextButton(onClick = {
                    showPhotoDialog = false
                    openCamera()
                }) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = RTTeal)
                    Spacer(Modifier.width(6.dp))
                    Text("Kamera", color = RTTeal, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPhotoDialog = false
                    galleryLauncher.launch("image/*")
                }) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = RTMuted)
                    Spacer(Modifier.width(6.dp))
                    Text("Galeri", color = RTMuted)
                }
            },
            containerColor = RTWhite,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Alert Konfirmasi Kirim Bukti Pembayaran Tunai ke Pak RT
    if (showPrePaymentAlert) {
        AlertDialog(
            onDismissRequest = { showPrePaymentAlert = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = RTTeal,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Kirim Bukti Pembayaran Tunai",
                    fontWeight = FontWeight.Bold,
                    color = RTNavy,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = RTCanvas,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = tagihan.judul,
                                color = RTNavy,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Total Setoran Tunai: Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}",
                                color = RTTeal,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    Surface(
                        color = RTTeal.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Alur Verifikasi Pengurus RT:",
                                color = RTNavy,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "1. Foto bukti pembayaran tunai akan masuk ke menu Proses Iuran di aplikasi Pak RT.\n" +
                                       "2. Pak RT akan mereview kesesuaian nominal dan bukti kuitansi.\n" +
                                       "3. Setelah dikonfirmasi diterima, Invoice / Kuitansi Sah akan otomatis tersedia di akun Anda.",
                                color = RTText,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPrePaymentAlert = false
                        val encodedProof = fotoBuktiUri?.let {
                            ImageBase64Helper.uriToBase64DataUrl(context, it)
                        }
                        if (!encodedProof.isNullOrBlank()) {
                            AppRepository.submitBuktiPembayaranWarga(
                                tagihan = tagihan,
                                buktiFotoBase64 = encodedProof
                            )
                            onPaymentSuccess()
                        } else {
                            android.widget.Toast.makeText(context, "Gagal memproses foto bukti, silakan pilih ulang foto.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RTTeal),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Ya, Kirim untuk Direview",
                        color = RTWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrePaymentAlert = false }) {
                    Text("Batal", color = RTMuted, fontWeight = FontWeight.SemiBold)
                }
            },
            containerColor = RTWhite,
            shape = RoundedCornerShape(16.dp)
        )
    }

    Scaffold(
        topBar = {
            RTTopAppBar(
                title = "Bayar Iuran",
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
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Rincian Tagihan
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, RTBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = RTWhite)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Rincian Tagihan",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = RTText,
                            fontSize = 16.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Jenis Iuran", style = MaterialTheme.typography.bodyMedium.copy(color = RTMuted))
                        Text(text = tagihan.judul, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, color = RTText))
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Periode", style = MaterialTheme.typography.bodyMedium.copy(color = RTMuted))
                        Text(text = tagihan.periode, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, color = RTText))
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Jatuh Tempo", style = MaterialTheme.typography.bodyMedium.copy(color = RTMuted))
                        Text(text = tagihan.batasWaktu, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, color = RTRed))
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = RTBorder)

                    // Total Pembayaran - pastikan tidak pernah wrap ke baris baru
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Pembayaran",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTText)
                        )
                        Text(
                            text = "Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = RTNavy,
                                fontSize = 20.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Metode Pembayaran (Khusus Tunai ke Pengurus RT + Wajib Unggah Bukti)
            Text(
                text = "Metode Pembayaran",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = RTText,
                    fontSize = 16.sp
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            val rtLabel = AppRepository.activeRtLabel()
            PaymentMethodItem(
                title = "Pembayaran Tunai Langsung ke Pengurus RT",
                subtitle = "Penagihan langsung oleh Pak RT / Bendahara $rtLabel (Wajib lampirkan foto bukti pembayaran)",
                isSelected = true,
                onClick = {}
            )

            if (!tagihan.buktiFotoUri.isNullOrBlank() && fotoBuktiUri == null) {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, RTBorder, RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = RTWhite)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Bukti Sebelumnya yang Terkirim (Ketuk untuk perbesar):",
                            style = MaterialTheme.typography.labelMedium.copy(color = RTNavy, fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        DatabaseImage(
                            dataOrUri = tagihan.buktiFotoUri,
                            contentDescription = "Bukti Sebelumnya",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, RTBorder, RoundedCornerShape(10.dp))
                        )
                    }
                }
            }

            // Bagian Upload Bukti Foto Tunai
            if (true) {
                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, if (fotoBuktiUri != null) RTTeal else Color(0xFFF59E0B), RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = if (fotoBuktiUri != null) RTMint.copy(alpha = 0.3f) else Color(0xFFFFFBEB))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (fotoBuktiUri != null) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (fotoBuktiUri != null) RTTeal else Color(0xFFD97706),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Bukti Pembayaran Tunai (Wajib)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (fotoBuktiUri != null) RTNavy else Color(0xFF92400E)
                                )
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Harap lampirkan foto kuitansi atau dokumentasi serah terima pembayaran ke Ketua / Bendahara $rtLabel.",
                            style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                        )

                        Spacer(Modifier.height(12.dp))

                        if (fotoBuktiUri != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, RTTeal, RoundedCornerShape(10.dp))
                                    .background(RTWhite)
                            ) {
                                AsyncImage(
                                    model = fotoBuktiUri,
                                    contentDescription = "Foto Bukti Pembayaran",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                                IconButton(
                                    onClick = { fotoBuktiUri = null },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Hapus foto",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showPhotoDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, RTTeal),
                                color = RTWhite
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddAPhoto,
                                        contentDescription = null,
                                        tint = RTTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Ambil Foto / Pilih dari Galeri",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = RTTeal,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Tombol Aksi Pembayaran Tunai
            val isBayarEnabled = fotoBuktiUri != null

            RTButton(
                text = if (fotoBuktiUri != null) {
                    "Kirim Bukti Pembayaran ke Pak RT"
                } else {
                    "Unggah Bukti Foto Terlebih Dahulu"
                },
                enabled = isBayarEnabled,
                onClick = {
                    showPrePaymentAlert = true
                }
            )

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
fun PaymentMethodItem(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) RTTeal else RTBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .background(if (isSelected) RTMint.copy(alpha = 0.4f) else RTWhite)
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = isSelected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = RTTeal)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = RTText,
                    fontSize = 14.sp
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = RTMuted,
                    fontSize = 12.sp
                )
            )
        }
    }
}

@Composable
fun PembayaranBerhasilScreen(
    onDoneClick: () -> Unit
) {
    var showKuitansi by remember { mutableStateOf(false) }
    val currentUser by AppRepository.currentUser.collectAsState()
    val wargaList by AppRepository.wargaList.collectAsState()
    val tagihanList by AppRepository.tagihanList.collectAsState()
    val currentWarga = AppRepository.getCurrentWarga(currentUser, wargaList)
    val activePeriod by AppRepository.activeBillingPeriod.collectAsState()
    val currentBill = AppRepository.getTagihanAktifForWarga(currentWarga, currentUser, tagihanList, activePeriod)
    val isConfirmedLunas = currentBill.status == StatusIuran.LUNAS

    if (showKuitansi && isConfirmedLunas) {
        KuitansiPembayaranDialog(tagihan = currentBill, onDismiss = { showKuitansi = false })
    }

    Scaffold(containerColor = RTCanvas) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(RoundedCornerShape(45.dp))
                    .background(if (isConfirmedLunas) RTMint else RTWarning),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isConfirmedLunas) Icons.Filled.CheckCircle else Icons.Outlined.HourglassTop,
                    contentDescription = null,
                    tint = if (isConfirmedLunas) RTTeal else RTAmber,
                    modifier = Modifier.size(52.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = if (isConfirmedLunas) "Pembayaran Dikonfirmasi!" else "Bukti Pembayaran Terkirim!",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = RTText,
                    fontSize = 23.sp
                ),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isConfirmedLunas) {
                    "Iuran Sampah ${AppRepository.activeRtLabel()} periode ${currentBill.periodeNama} telah dikonfirmasi lunas oleh Pak RT."
                } else {
                    "Bukti pembayaran tunai periode ${currentBill.periodeNama} sebesar Rp${String.format("%,d", currentBill.nominal).replace(',', '.')} sudah masuk ke menu Proses Pak RT. Invoice / Kuitansi Sah Digital akan otomatis dapat dibuka setelah Pak RT mengonfirmasi pembayaran Anda."
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = RTMuted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                ),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (isConfirmedLunas) {
                Button(
                    onClick = { showKuitansi = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RTTeal, contentColor = RTWhite)
                ) {
                    Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Lihat Invoice / Kuitansi Sah", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = onDoneClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RTNavy, contentColor = RTWhite)
            ) {
                Text(text = "Kembali ke Beranda", color = RTWhite, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun RiwayatIuranScreen(
    onBackClick: () -> Unit = {}
) {
    val currentUser by AppRepository.currentUser.collectAsState()
    val wargaList by AppRepository.wargaList.collectAsState()
    val currentWarga = AppRepository.getCurrentWarga(currentUser, wargaList)
    val tagihanList by AppRepository.tagihanList.collectAsState()
    val riwayat = AppRepository.getRiwayatForWarga(currentWarga, currentUser, tagihanList)
    var selectedKuitansi by remember { mutableStateOf<TagihanIuran?>(null) }

    if (selectedKuitansi != null) {
        KuitansiPembayaranDialog(
            tagihan = selectedKuitansi!!,
            onDismiss = { selectedKuitansi = null }
        )
    }

    Scaffold(
        topBar = {
            RTTopAppBar(
                title = "Riwayat Iuran",
                subtitle = "Catatan pembayaran keluarga",
                showBackButton = false,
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
                Text(
                    text = "Daftar Transaksi (Ketuk untuk Kuitansi)",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = RTText,
                        fontSize = 16.sp
                    )
                )
            }

            if (riwayat.isEmpty()) {
                item {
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
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = RTMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Belum Ada Riwayat Pembayaran",
                                fontWeight = FontWeight.Bold,
                                color = RTNavy,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Transaksi pembayaran iuran keluarga Anda yang sudah lunas akan muncul di sini.",
                                color = RTMuted,
                                fontSize = 12.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }

            items(riwayat) { item ->
                val isLunas = item.status == StatusIuran.LUNAS
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, RTBorder, RoundedCornerShape(16.dp))
                        .clickable(enabled = isLunas) {
                            if (isLunas) selectedKuitansi = item
                        },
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
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = RTText,
                                    fontSize = 15.sp
                                )
                            )
                            RTStatusBadge(statusIuran = item.status)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = when (item.status) {
                                StatusIuran.LUNAS -> "Periode ${item.periode} • Tunai (Dikonfirmasi ${item.namaPetugasPencatat ?: "Pak RT"})"
                                StatusIuran.MENUNGGU_KONFIRMASI -> "Periode ${item.periode} • Sedang direview Pak RT (Invoice muncul setelah diterima)"
                                StatusIuran.GAGAL -> "Periode ${item.periode} • Bukti ditolak, silakan unggah ulang di Beranda"
                                else -> "Periode ${item.periode} • Tunai ke Pengurus RT"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = RTMuted,
                                fontSize = 12.sp
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tanggal: ${item.tanggalBayar ?: item.batasWaktu}",
                                style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Rp${String.format("%,d", item.nominal).replace(',', '.')}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = RTNavy,
                                        fontSize = 16.sp
                                    )
                                )
                                if (isLunas) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.ReceiptLong,
                                        contentDescription = "Lihat Invoice",
                                        tint = RTTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (riwayat.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "Belum Ada Riwayat Pembayaran",
                        message = "Transaksi iuran yang sudah lunas akan muncul di sini beserta kuitansi digitalnya.",
                        icon = Icons.Outlined.ReceiptLong
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

// -----------------------------------------------------------------------------
// KUITANSI PEMBAYARAN DIGITAL SAH RT 06
// -----------------------------------------------------------------------------
@Composable
fun KuitansiPembayaranDialog(
    tagihan: TagihanIuran,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val refNumber = "RTC-06-${tagihan.id.take(8).uppercase()}"

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = RTWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RTMint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = null, tint = RTTeal, modifier = Modifier.size(28.dp))
                }
                Spacer(modifier = Modifier.height(10.dp))
                val rtLabel = AppRepository.activeRtLabel()
                val rwLabel = AppRepository.activeRwLabel()
                Text(
                    text = "KUITANSI SAH PEMBAYARAN",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = RTMuted, letterSpacing = 1.sp)
                )
                Text(
                    text = "$rtLabel / $rwLabel KELURAHAN",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = RTNavy, fontSize = 16.sp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Badge Stempel Lunas
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(RTMint)
                        .border(1.dp, RTTeal, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "★ LUNAS TERCATAT SISTEM ★",
                        style = MaterialTheme.typography.labelSmall.copy(color = RTTeal, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = RTBorder)
                Spacer(modifier = Modifier.height(12.dp))

                // Rincian
                KuitansiRow("No. Referensi", refNumber)
                KuitansiRow("Nama Warga", tagihan.namaWarga)
                KuitansiRow("Jenis Iuran", tagihan.judul)
                KuitansiRow("Periode", tagihan.periode)
                KuitansiRow("Metode Bayar", tagihan.metodeBayar ?: "QRIS / Transfer")
                KuitansiRow("Tanggal Lunas", tagihan.tanggalBayar ?: "Hari ini")
                KuitansiRow("Petugas Pengurus", tagihan.namaPetugasPencatat ?: "Bendahara $rtLabel")

                if (!tagihan.buktiFotoUri.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Lampiran Bukti Pembayaran (Ketuk untuk perbesar):",
                        style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    DatabaseImage(
                        dataOrUri = tagihan.buktiFotoUri,
                        contentDescription = "Bukti Pembayaran",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, RTBorder, RoundedCornerShape(10.dp))
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = RTBorder)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "TOTAL DIBAYAR", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = RTText))
                    Text(
                        text = "Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, color = RTNavy, fontSize = 20.sp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Tombol Bagikan ke WhatsApp
                Button(
                    onClick = {
                        val receiptText = """
                            *KUITANSI SAH PEMBAYARAN IURAN $rtLabel*
                            ------------------------------------
                            No. Ref: $refNumber
                            Jenis: ${tagihan.judul}
                            Periode: ${tagihan.periode}
                            Nominal: Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}
                            Status: LUNAS TERCATAT
                            Metode: ${tagihan.metodeBayar ?: "Transfer / QRIS"}
                            Tanggal: ${tagihan.tanggalBayar ?: "Hari ini"}
                            ------------------------------------
                            _Diterbitkan secara digital oleh Sistem RT CONNECT $rtLabel / $rwLabel._
                        """.trimIndent()
                        WhatsAppHelper.shareTextReceipt(context, "Kuitansi Iuran $rtLabel", receiptText)
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RTWhatsApp, contentColor = RTWhite)
                ) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Bagikan Kuitansi (WhatsApp)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Tutup Kuitansi", color = RTText, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun KuitansiRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp))
        Text(text = value, style = MaterialTheme.typography.bodySmall.copy(color = RTText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp))
    }
}
