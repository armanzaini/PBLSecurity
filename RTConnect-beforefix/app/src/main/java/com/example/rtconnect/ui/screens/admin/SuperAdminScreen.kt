package com.example.rtconnect.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.rtconnect.data.model.UserAccount
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.ui.components.ConfirmationDialog
import com.example.rtconnect.ui.components.EmptyStateView
import com.example.rtconnect.ui.theme.*

@Composable
fun SuperAdminScreen(
    onLogout: () -> Unit
) {
    val pakRtList by AppRepository.pakRtAccounts.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<UserAccount?>(null) }
    var deletingAccount by remember { mutableStateOf<UserAccount?>(null) }

    val filteredList = pakRtList.filter { acc ->
        val q = searchQuery.trim()
        q.isBlank() ||
            acc.fullName.contains(q, ignoreCase = true) ||
            acc.username.contains(q, ignoreCase = true) ||
            acc.rtLabel.contains(q, ignoreCase = true) ||
            acc.rwLabel.contains(q, ignoreCase = true)
    }

    Scaffold(
        topBar = {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RT CONNECT",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = RTNavy,
                                    fontSize = 18.sp,
                                    letterSpacing = 0.3.sp
                                )
                            )
                            Text(
                                text = "Pengelola Pusat • Akun Pak RT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = RTMuted,
                                    fontSize = 12.sp
                                )
                            )
                        }

                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RTRed.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RTRed),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "Keluar",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Keluar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = RTBorder.copy(alpha = 0.7f))
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingAccount = null
                    showFormDialog = true
                },
                containerColor = RTNavy,
                contentColor = RTWhite,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Akun Pak RT")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Tambah Pak RT", fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
            // Info Panel
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .border(1.dp, RTBorder, RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = RTMint.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(RTTeal),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = null,
                            tint = RTWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Manajemen Akun Pak RT (${pakRtList.size} Terdaftar)",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = RTNavy,
                                fontSize = 13.sp
                            )
                        )
                        Text(
                            text = "Setiap akun Pak RT memiliki lingkup data warga, iuran, pengumuman, dan laporan terpisah.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = RTText,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            }

            // Search Bar
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text("Cari nama Pak RT, nama pengguna, atau RT...", color = RTMuted, fontSize = 13.sp)
                    },
                    leadingIcon = { Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = RTMuted) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Hapus", tint = RTMuted)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = RTWhite,
                        unfocusedContainerColor = RTWhite,
                        focusedBorderColor = RTNavy,
                        unfocusedBorderColor = RTBorder
                    ),
                    singleLine = true
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredList.isEmpty()) {
                EmptyStateView(
                    title = "Belum Ada Akun Pak RT",
                    message = "Tekan tombol + Tambah Pak RT untuk membuat akun pengurus RT baru.",
                    icon = Icons.Outlined.PersonSearch
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredList, key = { it.id }) { acc ->
                        PakRtAccountCard(
                            account = acc,
                            onEdit = {
                                editingAccount = acc
                                showFormDialog = true
                            },
                            onDelete = {
                                deletingAccount = acc
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        PakRtFormDialog(
            initialAccount = editingAccount,
            onDismiss = {
                showFormDialog = false
                editingAccount = null
            },
            onSaved = {
                showFormDialog = false
                editingAccount = null
            }
        )
    }

    if (deletingAccount != null) {
        ConfirmationDialog(
            title = "Hapus Akun Pak RT?",
            message = "Apakah Anda yakin ingin menghapus akun ${deletingAccount?.fullName} (${deletingAccount?.rtLabel})?",
            confirmText = "Hapus Akun",
            isDestructive = true,
            onConfirm = {
                deletingAccount?.let { AppRepository.deletePakRtAccount(it.id) }
                deletingAccount = null
            },
            onDismiss = { deletingAccount = null }
        )
    }
}

@Composable
private fun PakRtAccountCard(
    account: UserAccount,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, RTBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = RTWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RTNavy),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account.rtLabel.replace(" ", "").take(4).uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = RTWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.fullName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = RTNavy,
                                fontSize = 15.sp
                            )
                        )
                        Text(
                            text = "${account.rtLabel} / ${account.rwLabel} • ${account.blokRumah}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (account.isActive) RTMint else RTDanger)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (account.isActive) "AKTIF" else "NONAKTIF",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (account.isActive) RTTeal else RTRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = RTBorder.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Nama Pengguna: ${account.username.ifBlank { account.email.substringBefore("@") }}",
                style = MaterialTheme.typography.bodySmall.copy(color = RTText, fontWeight = FontWeight.Medium)
            )
            if (account.phoneNumber.isNotBlank()) {
                Text(
                    text = "Nomor WhatsApp: ${account.phoneNumber}",
                    style = MaterialTheme.typography.bodySmall.copy(color = RTMuted, fontSize = 12.sp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = RTNavy)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Ubah", fontSize = 12.sp, color = RTNavy)
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = RTDanger, contentColor = RTRed),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = RTRed)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Hapus", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PakRtFormDialog(
    initialAccount: UserAccount?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var fullName by remember { mutableStateOf(initialAccount?.fullName ?: "") }
    var username by remember {
        mutableStateOf(
            initialAccount?.let { it.username.ifBlank { it.email.substringBefore("@") } } ?: ""
        )
    }
    var password by remember { mutableStateOf(initialAccount?.password ?: "") }
    var passwordVisible by remember { mutableStateOf(false) }
    var phoneNumber by remember { mutableStateOf(initialAccount?.phoneNumber ?: "") }
    var rtLabel by remember { mutableStateOf(initialAccount?.rtLabel ?: "RT 07") }
    var rwLabel by remember { mutableStateOf(initialAccount?.rwLabel ?: "RW 01") }
    var address by remember { mutableStateOf(initialAccount?.blokRumah ?: "") }
    var isActive by remember { mutableStateOf(initialAccount?.isActive ?: true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)),
            colors = CardDefaults.cardColors(containerColor = RTWhite)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = if (initialAccount == null) "Tambah Akun Pak RT" else "Ubah Akun Pak RT",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = RTNavy,
                        fontSize = 18.sp
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RTDanger)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(color = RTRed, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                FormLabel("Nama Lengkap Pak RT *")
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorMessage = null },
                    placeholder = { Text("Contoh: Bpk. Ahmad Fauzi", color = RTMuted, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                FormLabel("Nama Pengguna (untuk Masuk) *")
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.replace(" ", ""); errorMessage = null },
                    placeholder = { Text("Contoh: pakrt07", color = RTMuted, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                FormLabel("Kata Sandi (Min. 6 Karakter) *")
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    placeholder = { Text("Minimal 6 karakter", color = RTMuted, fontSize = 12.sp) },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = RTMuted
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        FormLabel("Wilayah RT *")
                        OutlinedTextField(
                            value = rtLabel,
                            onValueChange = { rtLabel = it; errorMessage = null },
                            placeholder = { Text("Contoh: RT 07", color = RTMuted, fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FormLabel("Wilayah RW *")
                        OutlinedTextField(
                            value = rwLabel,
                            onValueChange = { rwLabel = it; errorMessage = null },
                            placeholder = { Text("Contoh: RW 01", color = RTMuted, fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FormLabel("Nomor WhatsApp")
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    placeholder = { Text("Contoh: 081234567890", color = RTMuted, fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                FormLabel("Alamat Pos / Sekretariat")
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    placeholder = { Text("Contoh: Jl. Melati Blok C No. 01", color = RTMuted, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )

                if (initialAccount != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isActive = !isActive }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Status Akun Aktif",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = RTText)
                        )
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(8.dp)) {
                        Text(text = "Batal", color = RTMuted)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val res = if (initialAccount == null) {
                                AppRepository.createPakRtAccount(
                                    fullName = fullName,
                                    username = username,
                                    password = password,
                                    phoneNumber = phoneNumber,
                                    rtLabel = rtLabel,
                                    rwLabel = rwLabel,
                                    address = address
                                )
                            } else {
                                AppRepository.updatePakRtAccount(
                                    accountId = initialAccount.id,
                                    fullName = fullName,
                                    username = username,
                                    password = password,
                                    phoneNumber = phoneNumber,
                                    rtLabel = rtLabel,
                                    rwLabel = rwLabel,
                                    address = address,
                                    isActive = isActive
                                )
                            }
                            if (res.isSuccess) {
                                onSaved()
                            } else {
                                errorMessage = res.exceptionOrNull()?.message ?: "Gagal menyimpan akun Pak RT."
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RTNavy)
                    ) {
                        Text(text = "Simpan Akun", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
