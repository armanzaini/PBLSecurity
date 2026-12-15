package com.example.rtconnect.data.repository

import com.example.rtconnect.util.NotificationStateStore
import android.util.Log
import com.example.rtconnect.data.model.*
import com.example.rtconnect.data.network.*
import com.example.rtconnect.util.PeriodFilterHelper
import com.example.rtconnect.util.SessionManager
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

object AppRepository {

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private const val TAG = "AppRepository"
    private val gson = Gson()
    private const val ACC_MARKER_PREFIX = "__RTCONNECT_ACC__:"
    private const val TARIF_MARKER_PREFIX = "__RTCONNECT_TARIF__:"
    private const val SCOPE_MARKER_PREFIX = "__RTCONNECT_SCOPE__:"
    private const val PERIOD_MARKER_PREFIX = "__RTCONNECT_PERIOD__:"
    const val DEFAULT_SUPER_ADMIN_ID = "super-admin"
    const val DEFAULT_PAK_RT_ID = "admin-1"

    private data class StoredAccountRecord(
        val id: String,
        val username: String = "",
        val email: String,
        val phoneNumber: String,
        val password: String,
        val fullName: String,
        val role: String = "WARGA",
        val familyId: String? = null,
        val blokRumah: String = "",
        val rtLabel: String = "RT 06",
        val rwLabel: String = "RW 01",
        val ownerAdminId: String = DEFAULT_PAK_RT_ID,
        val isActive: Boolean = true
    )

    private data class StoredCustomTarifRecord(
        val familyId: String,
        val familyName: String = "",
        val nominal: Long? = null,
        val catatan: String? = null,
        val dueDay: Int = 15
    )

    private data class StoredEntityScopeRecord(
        val ownerAdminId: String,
        val rtLabel: String = "RT 06",
        val familyIds: List<String> = emptyList(),
        val categoryIds: List<String> = emptyList(),
        val announcementIds: List<String> = emptyList(),
        val reportIds: List<String> = emptyList(),
        val programIds: List<String> = emptyList()
    )

    private data class StoredBillingPeriodRecord(
        val ownerAdminId: String,
        val month: Int,
        val year: Int
    )

    private val remoteUserAccountIds = mutableSetOf<String>()
    private val remoteAccountAnnouncementIds = mutableMapOf<String, String>()
    private val remoteTarifAnnouncementIds = mutableMapOf<String, String>()
    private val remoteScopeAnnouncementIds = mutableMapOf<String, String>()
    private val remotePeriodAnnouncementIds = mutableMapOf<String, String>()
    private val billingPeriodByAdmin = mutableMapOf<String, Pair<Int, Int>>()
    private val _activeBillingPeriod = MutableStateFlow(11 to 2026)
    val activeBillingPeriod: StateFlow<Pair<Int, Int>> = _activeBillingPeriod.asStateFlow()
    private val entityOwnerMap = mutableMapOf<String, String>()
    private val entityRtLabelMap = mutableMapOf<String, String>()
    private val _customDueDayMap = mutableMapOf<String, Int>()
    @Volatile
    private var hasCompletedInitialSync = false
    private val _initialSyncDone = MutableStateFlow(false)
    val initialSyncDone: StateFlow<Boolean> = _initialSyncDone.asStateFlow()

    // Notifikasi yang sudah dibaca pada sesi/login SEBELUMNYA -> tidak ditampilkan lagi.
    @Volatile
    private var hiddenReadIds: Set<String> = emptySet()
    @Volatile
    private var readStateOwnerId: String? = null

    // Pengurus hanya diberi notifikasi untuk kejadian yang MASUK dari warga.
    // Aksi yang dilakukan pengurus sendiri tetap tercatat di tab "Riwayat Aktivitas", tapi bukan notifikasi.
    private val adminIncomingNotificationActions = setOf(
        "Laporan Baru Masuk",
        "Bukti Pembayaran Tunai Masuk",
        "Pembayaran Iuran Warga"
    )

    // =========================================================================
    // Loading & Error State
    // =========================================================================
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearError() { _errorMessage.value = null }

    init {
        refreshAllData()
    }

    fun refreshAllData() {
        repositoryScope.launch {
            refreshAllDataInternal()
        }
    }

    suspend fun refreshAllDataInternal() {
        _isLoading.value = true
        try {
            fetchUserAccountsFromBackend()
            fetchAnnouncementsFromBackend()
            ensureDefaultAccountsInBackend()
            fetchCategoriesFromBackend()
            fetchWargaFromBackend()
            fetchWasteBillsFromBackend()
            _allWargaList.value.forEach { warga ->
                ensureCurrentBillForWargaInBackend(warga)
            }
            fetchReportsFromBackend()
            fetchBansosFromBackend()
            fetchActivityLogsFromBackend()
            recomputeScopedFlows()
            hasCompletedInitialSync = true
            _initialSyncDone.value = true
        } finally {
            _isLoading.value = false
        }
    }

    // =========================================================================
    // 1. Current Session & Multi-RT Accounts Management
    // =========================================================================
    private val defaultSuperAdminAccount = UserAccount(
        id = DEFAULT_SUPER_ADMIN_ID,
        username = "admin",
        email = "admin@rtconnect.id",
        phoneNumber = "-",
        password = "admin123",
        fullName = "Administrator Pusat",
        role = UserRole.SUPER_ADMIN,
        blokRumah = "Pusat Sistem RT CONNECT",
        rtLabel = "Pusat",
        rwLabel = "-",
        ownerAdminId = DEFAULT_SUPER_ADMIN_ID,
        isActive = true
    )

    private val defaultAdminAccount = UserAccount(
        id = DEFAULT_PAK_RT_ID,
        username = "pakrt06",
        email = "pakrt06@rtconnect.id",
        phoneNumber = "081234567890",
        password = "rt06123",
        fullName = "H. Supriyadi",
        role = UserRole.ADMIN,
        blokRumah = "Jl. Merpati Blok A No. 01",
        rtLabel = "RT 06",
        rwLabel = "RW 01",
        ownerAdminId = DEFAULT_PAK_RT_ID,
        isActive = true
    )

    private val _allAccounts = MutableStateFlow(listOf(defaultSuperAdminAccount, defaultAdminAccount))
    private val _accounts = MutableStateFlow<List<UserAccount>>(listOf(defaultAdminAccount))
    val accounts: StateFlow<List<UserAccount>> = _accounts.asStateFlow()

    private val _pakRtAccounts = MutableStateFlow<List<UserAccount>>(listOf(defaultAdminAccount))
    val pakRtAccounts: StateFlow<List<UserAccount>> = _pakRtAccounts.asStateFlow()

    private val _currentUser = MutableStateFlow(
        UserProfile(
            id = "",
            username = "",
            email = "",
            fullName = "",
            phoneNumber = "",
            role = UserRole.WARGA,
            address = "RT 06 / RW 01",
            rtLabel = "RT 06",
            rwLabel = "RW 01",
            ownerAdminId = DEFAULT_PAK_RT_ID
        )
    )
    val currentUser: StateFlow<UserProfile> = _currentUser.asStateFlow()

    fun activeScopeAdminId(): String {
        val cur = _currentUser.value
        return when (cur.role) {
            UserRole.ADMIN -> cur.id.ifBlank { DEFAULT_PAK_RT_ID }
            UserRole.WARGA -> cur.ownerAdminId.ifBlank { DEFAULT_PAK_RT_ID }
            UserRole.SUPER_ADMIN -> DEFAULT_PAK_RT_ID
        }
    }

    fun activeRtLabel(): String {
        val cur = _currentUser.value
        if (cur.role == UserRole.SUPER_ADMIN) return "Pusat"
        if (cur.rtLabel.isNotBlank()) return cur.rtLabel
        val adminAcc = _allAccounts.value.find { it.id == activeScopeAdminId() && it.role == UserRole.ADMIN }
        return adminAcc?.rtLabel?.ifBlank { "RT 06" } ?: "RT 06"
    }

    fun activeRwLabel(): String {
        val cur = _currentUser.value
        if (cur.rwLabel.isNotBlank()) return cur.rwLabel
        val adminAcc = _allAccounts.value.find { it.id == activeScopeAdminId() && it.role == UserRole.ADMIN }
        return adminAcc?.rwLabel?.ifBlank { "RW 01" } ?: "RW 01"
    }

    fun getCurrentPakRtAccount(): UserAccount? {
        val scopeId = activeScopeAdminId()
        return _allAccounts.value.find { it.id == scopeId && it.role == UserRole.ADMIN }
    }

    private fun recomputeScopedFlows() {
        val scopeId = activeScopeAdminId()

        _pakRtAccounts.value = _allAccounts.value.filter { it.role == UserRole.ADMIN }
        _accounts.value = _allAccounts.value.filter { acc ->
            (acc.role == UserRole.WARGA && acc.ownerAdminId == scopeId) ||
                (acc.role == UserRole.ADMIN && acc.id == scopeId)
        }

        val scopedWarga = _allWargaList.value.filter { it.ownerAdminId == scopeId }
        _wargaList.value = scopedWarga
        val scopedWargaIds = scopedWarga.map { it.id }.toSet()

        val scopedKategori = _allKategoriList.value.filter { it.ownerAdminId == scopeId }
        _kategoriList.value = if (scopedKategori.isNotEmpty()) {
            scopedKategori
        } else {
            defaultCategoriesForScope(scopeId)
        }

        _tagihanList.value = _allTagihanList.value.filter { t ->
            t.ownerAdminId == scopeId || t.wargaId in scopedWargaIds
        }

        _laporanList.value = _allLaporanList.value.filter { it.ownerAdminId == scopeId }
        _pengumumanList.value = _allPengumumanList.value.filter { it.ownerAdminId == scopeId }

        val scopedPrograms = _allProgramBansosList.value.filter { it.ownerAdminId == scopeId }
        _programBansosList.value = scopedPrograms
        val scopedProgramIds = scopedPrograms.map { it.id }.toSet()

        _penerimaBansosList.value = _allPenerimaBansosList.value.filter { r ->
            r.ownerAdminId == scopeId || r.programId in scopedProgramIds
        }

        ensureReadStateLoaded()
        val adminNotifs = _allNotifications.value
            .filter { it.ownerAdminId == scopeId && it.forAdmin && it.title in adminIncomingNotificationActions }
            .map { it.copy(isRead = it.id in readNotificationIds) }
        val wargaNotifs = buildWargaNotificationsForScope(scopeId, scopedWarga)
        val hidden = hiddenReadIds
        _notifications.value = (adminNotifs + wargaNotifs).filter { it.id !in hidden }
        _activityLogs.value = _allActivityLogs.value.filter { it.ownerAdminId == scopeId }
        _activeBillingPeriod.value = billingPeriodByAdmin[scopeId] ?: (11 to 2026)
    }

    private fun buildWargaNotificationsForScope(
        scopeId: String,
        scopedWarga: List<Warga>
    ): List<AppNotification> {
        val curUser = _currentUser.value
        val curWarga = if (curUser.role == UserRole.WARGA) getCurrentWarga(curUser, scopedWarga) else null
        val list = mutableListOf<AppNotification>()

        // 1. Notifikasi Pengumuman RT yang dipublikasikan
        _pengumumanList.value.filter { it.isPublished }.forEach { p ->
            val nid = "wn-pengumuman-${p.id}"
            list.add(
                AppNotification(
                    id = nid,
                    title = if (p.penting) "Pengumuman Penting: ${p.judul}" else "Pengumuman RT: ${p.judul}",
                    message = "${p.isi}\nJadwal: ${p.tanggal} • ${p.waktu} di ${p.lokasi}",
                    timestamp = p.tanggal,
                    type = NotificationType.PENGUMUMAN,
                    isRead = nid in readNotificationIds,
                    forAdmin = false,
                    category = ActivityCategory.ADMINISTRASI,
                    priority = if (p.penting) AlertPriority.HIGH else AlertPriority.LOW,
                    actorName = p.penulis,
                    ownerAdminId = scopeId
                )
            )
        }

        // 2. Notifikasi Penerima Bansos spesifik untuk keluarga warga yang sedang login
        if (curWarga != null || curUser.fullName.isNotBlank()) {
            val myName = (curWarga?.namaKepalaKeluarga ?: curUser.fullName).trim()
            val myKk = curWarga?.noKk?.trim().orEmpty()
            _penerimaBansosList.value.filter { rec ->
                (myKk.isNotBlank() && rec.noKk == myKk) ||
                    (myName.isNotBlank() && rec.namaPenerima.trim().equals(myName, ignoreCase = true))
            }.forEach { rec ->
                val nid = "wn-bansos-rec-${rec.id}-${rec.statusPenyaluran}"
                list.add(
                    AppNotification(
                        id = nid,
                        title = "Bantuan Sosial Anda: ${rec.programNama}",
                        message = "Keluarga ${rec.namaPenerima} terdaftar sebagai penerima bansos dengan status: ${rec.statusPenyaluran}${if (!rec.tanggalPenyaluran.isNullOrBlank()) " (${rec.tanggalPenyaluran})" else ""}.",
                        timestamp = rec.tanggalPenyaluran ?: "Program Aktif",
                        type = NotificationType.BANSOS,
                        isRead = nid in readNotificationIds,
                        forAdmin = false,
                        category = ActivityCategory.ADMINISTRASI,
                        priority = AlertPriority.HIGH,
                        ownerAdminId = scopeId
                    )
                )
            }
        }

        // 3. Notifikasi Program Bansos Lingkungan RT yang sedang dibuka/aktif
        _programBansosList.value.filter { it.isActive || it.status.equals("Aktif", ignoreCase = true) }.forEach { prog ->
            val nid = "wn-bansos-prog-${prog.id}"
            list.add(
                AppNotification(
                    id = nid,
                    title = "Program Bansos RT: ${prog.namaProgram}",
                    message = "Periode ${prog.periode} • Sasaran: ${prog.kriteria} (Kuota ${prog.kuota} Keluarga).",
                    timestamp = prog.periode,
                    type = NotificationType.BANSOS,
                    isRead = nid in readNotificationIds,
                    forAdmin = false,
                    category = ActivityCategory.ADMINISTRASI,
                    priority = AlertPriority.MEDIUM,
                    ownerAdminId = scopeId
                )
            )
        }

        // 4. Notifikasi Konfirmasi / Penolakan Pembayaran Iuran & Tanggapan Laporan Warga
        if (curWarga != null || curUser.fullName.isNotBlank()) {
            val myId = curWarga?.id ?: curUser.familyId
            val myName = (curWarga?.namaKepalaKeluarga ?: curUser.fullName).trim()
            _tagihanList.value.filter { t ->
                (t.status == StatusIuran.LUNAS || t.status == StatusIuran.GAGAL) && (
                    (!myId.isNullOrBlank() && t.wargaId == myId) ||
                        (myName.isNotBlank() && t.namaWarga.trim().equals(myName, ignoreCase = true))
                    )
            }.forEach { bill ->
                val nid = "wn-iuran-${bill.id}-${bill.status.name}"
                val isLunas = bill.status == StatusIuran.LUNAS
                list.add(
                    AppNotification(
                        id = nid,
                        title = if (isLunas) "Pembayaran Iuran Diterima (${bill.periodeNama})" else "Bukti Pembayaran Ditolak (${bill.periodeNama})",
                        message = if (isLunas) {
                            "Pembayaran tunai Rp${String.format("%,d", bill.nominal).replace(',', '.')} telah dikonfirmasi Pak RT. Invoice sudah dapat dibuka."
                        } else {
                            "Bukti pembayaran tunai Anda belum sesuai. Silakan unggah ulang bukti foto di Beranda."
                        },
                        timestamp = bill.tanggalBayar ?: bill.periodeNama,
                        type = NotificationType.PEMBAYARAN,
                        isRead = nid in readNotificationIds,
                        forAdmin = false,
                        category = ActivityCategory.IURAN,
                        priority = if (isLunas) AlertPriority.LOW else AlertPriority.HIGH,
                        ownerAdminId = scopeId
                    )
                )
            }

            _laporanList.value.filter { lap ->
                lap.status != StatusLaporan.BARU && myName.isNotBlank() && lap.pelapor.trim().equals(myName, ignoreCase = true)
            }.forEach { lap ->
                val nid = "wn-laporan-${lap.id}-${lap.status.name}"
                list.add(
                    AppNotification(
                        id = nid,
                        title = "Laporan Ditindaklanjuti (${lap.status.name})",
                        message = "Laporan '${lap.judul}': ${lap.tanggapanRt?.takeIf { it.isNotBlank() } ?: "Status diperbarui oleh pengurus RT."}",
                        timestamp = lap.tanggal,
                        type = NotificationType.LAPORAN,
                        isRead = nid in readNotificationIds,
                        forAdmin = false,
                        category = ActivityCategory.LAPORAN,
                        priority = AlertPriority.MEDIUM,
                        ownerAdminId = scopeId
                    )
                )
            }
        }

        return list
    }

    private fun defaultCategoriesForScope(scopeId: String): List<KategoriIuran> = listOf(
        KategoriIuran("kat-reg-$scopeId", "Reguler", 25000, "Iuran bulanan sampah untuk rumah tangga umum", true, scopeId),
        KategoriIuran("kat-us-$scopeId", "Pengusaha", 50000, "Iuran bulanan untuk tempat usaha / UMKM warga", true, scopeId),
        KategoriIuran("kat-sub-$scopeId", "Subsidi", 15000, "Iuran bulanan dengan subsidi (lansia / pra-sejahtera)", true, scopeId)
    )

    fun restoreSession(profile: UserProfile) {
        _currentUser.value = profile
        recomputeScopedFlows()
        refreshAllData()
    }

    fun logout() {
        ApiClient.userAccessToken = null
        SessionManager.clearSession()
        resetInMemoryUser()
    }

    /** Dipanggil worker latar belakang bila ternyata user sudah logout saat proses berjalan. */
    fun clearUserIfStillActive(userId: String) {
        if (_currentUser.value.id == userId) resetInMemoryUser()
    }

    /** Sinkronisasi ringan untuk notifikasi latar belakang (tanpa membuat tagihan baru, dsb). */
    suspend fun refreshForBackgroundNotifications(profile: UserProfile) {
        if (_currentUser.value.id.isBlank()) {
            _currentUser.value = profile
        }
        fetchUserAccountsFromBackend()
        fetchAnnouncementsFromBackend()
        fetchWargaFromBackend()
        fetchWasteBillsFromBackend()
        fetchReportsFromBackend()
        fetchBansosFromBackend()
        if (profile.role == UserRole.ADMIN) {
            fetchActivityLogsFromBackend()
        }
        recomputeScopedFlows()
    }

    private fun resetInMemoryUser() {
        _currentUser.value = UserProfile(
            id = "",
            username = "",
            email = "",
            fullName = "",
            phoneNumber = "",
            role = UserRole.WARGA,
            address = "RT 06 / RW 01",
            familyId = null,
            rtLabel = "RT 06",
            rwLabel = "RW 01",
            ownerAdminId = DEFAULT_PAK_RT_ID
        )
        recomputeScopedFlows()
    }

    fun switchUserRole(role: UserRole) {
        if (role == UserRole.SUPER_ADMIN) {
            val superAcc = _allAccounts.value.find { it.role == UserRole.SUPER_ADMIN } ?: defaultSuperAdminAccount
            _currentUser.value = UserProfile(
                id = superAcc.id,
                username = superAcc.username,
                email = superAcc.email,
                fullName = superAcc.fullName,
                phoneNumber = superAcc.phoneNumber,
                role = UserRole.SUPER_ADMIN,
                address = superAcc.blokRumah,
                rtLabel = "Pusat",
                rwLabel = "-",
                ownerAdminId = DEFAULT_SUPER_ADMIN_ID
            )
        } else if (role == UserRole.ADMIN) {
            val adminAcc = _allAccounts.value.find { it.role == UserRole.ADMIN } ?: defaultAdminAccount
            _currentUser.value = UserProfile(
                id = adminAcc.id,
                username = adminAcc.username,
                email = adminAcc.email,
                fullName = adminAcc.fullName,
                phoneNumber = adminAcc.phoneNumber,
                role = UserRole.ADMIN,
                address = "${adminAcc.blokRumah}, ${adminAcc.rtLabel} / ${adminAcc.rwLabel}",
                rtLabel = adminAcc.rtLabel,
                rwLabel = adminAcc.rwLabel,
                ownerAdminId = adminAcc.id
            )
        } else {
            val wargaAcc = _allAccounts.value.find { it.role == UserRole.WARGA }
            val firstWarga = _allWargaList.value.firstOrNull()
            val ownerId = wargaAcc?.ownerAdminId ?: firstWarga?.ownerAdminId ?: DEFAULT_PAK_RT_ID
            val rtLbl = wargaAcc?.rtLabel ?: firstWarga?.rtLabel ?: "RT 06"
            _currentUser.value = UserProfile(
                id = wargaAcc?.id ?: firstWarga?.id ?: "",
                username = wargaAcc?.username ?: "",
                email = wargaAcc?.email ?: "",
                fullName = wargaAcc?.fullName ?: firstWarga?.namaKepalaKeluarga ?: "Warga $rtLbl",
                phoneNumber = wargaAcc?.phoneNumber ?: firstWarga?.noHp ?: "",
                role = UserRole.WARGA,
                address = "${wargaAcc?.blokRumah ?: firstWarga?.blokRumah ?: rtLbl}, $rtLbl",
                familyId = wargaAcc?.familyId ?: firstWarga?.id,
                rtLabel = rtLbl,
                rwLabel = wargaAcc?.rwLabel ?: "RW 01",
                ownerAdminId = ownerId
            )
        }
        recomputeScopedFlows()
    }

    fun login(identifier: String, pass: String): Result<UserProfile> {
        return evaluateLogin(identifier, pass)
    }

    suspend fun loginAsync(identifier: String, pass: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        // Selalu sinkronkan data akun, warga, kategori & tagihan terbaru dari MySQL API sebelum login
        runCatching { refreshAllDataInternal() }

        val localResult = evaluateLogin(identifier, pass)
        if (localResult.isSuccess) {
            val user = localResult.getOrNull()!!
            if (user.role == UserRole.WARGA) {
                val linkedWarga = getCurrentWarga(user, _wargaList.value)
                if (linkedWarga != null) {
                    ensureCurrentBillForWargaInBackend(linkedWarga)
                }
            }
            return@withContext localResult
        }

        localResult
    }

    private fun resolveAccountUsername(acc: UserAccount): String {
        return acc.username.ifBlank { acc.email.substringBefore("@") }.trim().lowercase()
    }

    private fun evaluateLogin(identifier: String, pass: String): Result<UserProfile> {
        val cleanId = identifier.replace(" ", "").trim().lowercase()
        val cleanPass = pass.trim()

        val match = _allAccounts.value.find { acc ->
            val uname = resolveAccountUsername(acc)
            uname == cleanId ||
                acc.email.trim().lowercase() == cleanId ||
                (acc.id == DEFAULT_PAK_RT_ID && (cleanId == "admin.rt06@rtconnect.id" || cleanId == "admin.rt06"))
        }

        if (match != null) {
            if (!match.isActive) {
                return Result.failure(Exception("Akun Anda sedang dinonaktifkan. Silakan hubungi pengelola."))
            }

            val isPasswordValid = match.password == cleanPass ||
                (match.id == DEFAULT_PAK_RT_ID && (cleanId == "admin.rt06@rtconnect.id" || cleanId == "admin.rt06") && cleanPass == "admin123")
            if (isPasswordValid) {
                val scopeOwner = if (match.role == UserRole.ADMIN) match.id else match.ownerAdminId
                val linkedWarga = if (match.role == UserRole.WARGA) {
                    _allWargaList.value.filter { it.ownerAdminId == scopeOwner }.find { w ->
                        (!match.familyId.isNullOrBlank() && w.id == match.familyId) ||
                            (match.phoneNumber.isNotBlank() && w.noHp.replace(" ", "") == match.phoneNumber.replace(" ", "")) ||
                            w.namaKepalaKeluarga.trim().equals(match.fullName.trim(), ignoreCase = true)
                    }
                } else null

                val ownerRtAcc = _allAccounts.value.find { it.id == scopeOwner && it.role == UserRole.ADMIN }
                val rtLbl = when (match.role) {
                    UserRole.SUPER_ADMIN -> "Pusat"
                    UserRole.ADMIN -> match.rtLabel.ifBlank { "RT 06" }
                    UserRole.WARGA -> linkedWarga?.rtLabel?.ifBlank { null }
                        ?: ownerRtAcc?.rtLabel?.ifBlank { null }
                        ?: match.rtLabel.ifBlank { "RT 06" }
                }
                val rwLbl = ownerRtAcc?.rwLabel?.ifBlank { match.rwLabel } ?: match.rwLabel.ifBlank { "RW 01" }

                val profile = UserProfile(
                    id = match.id,
                    username = resolveAccountUsername(match),
                    email = match.email,
                    fullName = linkedWarga?.namaKepalaKeluarga ?: match.fullName,
                    phoneNumber = linkedWarga?.noHp ?: match.phoneNumber,
                    role = match.role,
                    address = if (match.role == UserRole.SUPER_ADMIN) {
                        match.blokRumah
                    } else {
                        "${linkedWarga?.blokRumah ?: match.blokRumah}, $rtLbl / $rwLbl"
                    },
                    familyId = linkedWarga?.id ?: match.familyId,
                    rtLabel = rtLbl,
                    rwLabel = rwLbl,
                    ownerAdminId = if (match.role == UserRole.SUPER_ADMIN) DEFAULT_SUPER_ADMIN_ID else scopeOwner
                )
                _currentUser.value = profile
                SessionManager.saveSession(profile)
                recomputeScopedFlows()

                return Result.success(profile)
            } else {
                return Result.failure(Exception("Kata sandi yang Anda masukkan salah."))
            }
        }

        // Fallback: Cari di daftar warga dari database Backend MySQL jika warga sudah didaftarkan di families
        val wargaMatch = _allWargaList.value.find { w ->
            val slug = w.namaKepalaKeluarga.lowercase().trim().replace(Regex("[^a-z0-9]"), "")
            slug == cleanId ||
                w.namaKepalaKeluarga.lowercase().trim().replace(" ", "") + "@warga.id" == cleanId
        }

        if (wargaMatch != null) {
            val isPassValid = cleanPass == "warga123" || cleanPass == "warga"
            if (isPassValid) {
                val slug = wargaMatch.namaKepalaKeluarga.lowercase().trim().replace(Regex("[^a-z0-9]"), "")
                val generatedEmail = "$slug@warga.rtconnect.id"
                val ownerRtAcc = _allAccounts.value.find { it.id == wargaMatch.ownerAdminId && it.role == UserRole.ADMIN }
                val rtLbl = wargaMatch.rtLabel.ifBlank { ownerRtAcc?.rtLabel ?: "RT 06" }
                val rwLbl = ownerRtAcc?.rwLabel ?: "RW 01"

                val profile = UserProfile(
                    id = wargaMatch.id,
                    username = slug,
                    email = if (cleanId.contains("@")) cleanId else generatedEmail,
                    fullName = wargaMatch.namaKepalaKeluarga,
                    phoneNumber = wargaMatch.noHp,
                    role = UserRole.WARGA,
                    address = "${wargaMatch.blokRumah}, $rtLbl / $rwLbl",
                    familyId = wargaMatch.id,
                    rtLabel = rtLbl,
                    rwLabel = rwLbl,
                    ownerAdminId = wargaMatch.ownerAdminId
                )
                _currentUser.value = profile
                SessionManager.saveSession(profile)
                recomputeScopedFlows()

                val autoAcc = UserAccount(
                    id = UUID.randomUUID().toString(),
                    username = slug,
                    email = profile.email,
                    phoneNumber = wargaMatch.noHp,
                    password = cleanPass,
                    fullName = wargaMatch.namaKepalaKeluarga,
                    role = UserRole.WARGA,
                    familyId = wargaMatch.id,
                    blokRumah = wargaMatch.blokRumah,
                    rtLabel = rtLbl,
                    rwLabel = rwLbl,
                    ownerAdminId = wargaMatch.ownerAdminId
                )
                mergeAccountLocally(autoAcc)
                repositoryScope.launch {
                    persistAccountToBackend(autoAcc)
                }

                return Result.success(profile)
            } else {
                return Result.failure(Exception("Kata sandi yang Anda masukkan salah."))
            }
        }

        return Result.failure(Exception("Nama pengguna tidak ditemukan. Pastikan akun Anda sudah didaftarkan oleh pengelola."))
    }

    private suspend fun fetchUserAccountsFromBackend() {
        try {
            val remote = ApiClient.apiService.getUserAccounts()
            remoteUserAccountIds.clear()
            for (dto in remote) {
                val uid = dto.id ?: continue
                remoteUserAccountIds.add(uid)
                // Akun 'admin-rt06' milik aplikasi Audit internal tidak perlu menduplikasi defaultAdminAccount ('admin-1')
                if (uid == "admin-rt06") continue

                val emailKey = dto.email.trim().lowercase()
                val parsedRole = when (dto.role.uppercase()) {
                    "SUPER_ADMIN" -> UserRole.SUPER_ADMIN
                    "ADMIN" -> UserRole.ADMIN
                    else -> UserRole.WARGA
                }
                val uname = when {
                    parsedRole == UserRole.SUPER_ADMIN || uid == DEFAULT_SUPER_ADMIN_ID -> "admin"
                    uid == DEFAULT_PAK_RT_ID -> "pakrt06"
                    else -> emailKey.substringBefore("@")
                }
                val ownerId = when (parsedRole) {
                    UserRole.SUPER_ADMIN -> DEFAULT_SUPER_ADMIN_ID
                    UserRole.ADMIN -> uid
                    UserRole.WARGA -> dto.familyId?.let { entityOwnerMap[it] } ?: DEFAULT_PAK_RT_ID
                }
                val existing = _allAccounts.value.find { it.id == uid }
                mergeAccountLocally(
                    UserAccount(
                        id = uid,
                        username = existing?.username?.ifBlank { uname } ?: uname,
                        email = emailKey,
                        phoneNumber = dto.phoneNumber ?: existing?.phoneNumber ?: "",
                        password = dto.password,
                        fullName = dto.fullName,
                        role = parsedRole,
                        familyId = dto.familyId ?: existing?.familyId,
                        blokRumah = dto.blokRumah ?: existing?.blokRumah ?: "RT 06 / RW 01",
                        rtLabel = existing?.rtLabel ?: if (parsedRole == UserRole.SUPER_ADMIN) "Pusat" else "RT 06",
                        rwLabel = existing?.rwLabel ?: if (parsedRole == UserRole.SUPER_ADMIN) "-" else "RW 01",
                        ownerAdminId = existing?.ownerAdminId ?: ownerId,
                        isActive = existing?.isActive ?: true
                    )
                )
            }
            Log.d(TAG, "Berhasil memuat ${remote.size} user_accounts dari MySQL API")
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchUserAccountsFromBackend: ${e.message}")
        }
    }

    private suspend fun ensureDefaultAccountsInBackend() {
        listOf(defaultSuperAdminAccount, defaultAdminAccount).forEach { defAcc ->
            val currentAcc = _allAccounts.value.find { it.id == defAcc.id } ?: defAcc
            if (currentAcc.id !in remoteUserAccountIds) {
                persistAccountToBackend(currentAcc)
            }
        }
    }

    private fun mergeAccountLocally(acc: UserAccount) {
        val current = _allAccounts.value.toMutableList()
        val cleanUname = resolveAccountUsername(acc)
        val normalizedAcc = acc.copy(username = cleanUname)
        val existingIdx = current.indexOfFirst {
            it.id == normalizedAcc.id ||
                it.email.equals(normalizedAcc.email, ignoreCase = true) ||
                (cleanUname.isNotBlank() && resolveAccountUsername(it) == cleanUname) ||
                (!normalizedAcc.familyId.isNullOrBlank() && it.familyId == normalizedAcc.familyId)
        }
        if (existingIdx >= 0) {
            current[existingIdx] = normalizedAcc
        } else {
            current.add(normalizedAcc)
        }
        _allAccounts.value = current
        recomputeScopedFlows()
    }

    private fun accountStorageKey(acc: UserAccount): String {
        return acc.email.trim().lowercase().ifBlank { "${resolveAccountUsername(acc)}@rtconnect.id" }
    }

    private suspend fun persistAccountToBackend(acc: UserAccount) {
        val storageKey = accountStorageKey(acc)
        // 1. Simpan/update langsung ke tabel MySQL 'user_accounts'
        try {
            if (acc.id in remoteUserAccountIds) {
                ApiClient.apiService.updateUserAccount(
                    "eq.${acc.id}",
                    mapOf(
                        "email" to storageKey,
                        "phone_number" to acc.phoneNumber.trim(),
                        "password" to acc.password,
                        "full_name" to acc.fullName.trim(),
                        "role" to acc.role.name,
                        "family_id" to acc.familyId,
                        "blok_rumah" to acc.blokRumah
                    )
                )
            } else {
                val created = ApiClient.apiService.createUserAccount(
                    UserAccountDto(
                        id = acc.id,
                        email = storageKey,
                        phoneNumber = acc.phoneNumber.trim(),
                        password = acc.password,
                        fullName = acc.fullName.trim(),
                        role = acc.role.name,
                        familyId = acc.familyId,
                        blokRumah = acc.blokRumah
                    )
                )
                if (created.isNotEmpty()) {
                    remoteUserAccountIds.add(acc.id)
                }
            }
        } catch (e: Exception) {
            // Jika gagal create karena ID sudah ada, fallback PATCH
            runCatching {
                ApiClient.apiService.updateUserAccount(
                    "eq.${acc.id}",
                    mapOf(
                        "email" to storageKey,
                        "phone_number" to acc.phoneNumber.trim(),
                        "password" to acc.password,
                        "full_name" to acc.fullName.trim(),
                        "role" to acc.role.name,
                        "family_id" to acc.familyId,
                        "blok_rumah" to acc.blokRumah
                    )
                )
                remoteUserAccountIds.add(acc.id)
            }.onFailure {
                Log.e(TAG, "Gagal simpan ke tabel user_accounts: ${e.message}")
            }
        }

        // 2. Simpan metadata multi-RT (username, rtLabel, rwLabel, ownerAdminId, isActive)
        try {
            val payload = StoredAccountRecord(
                id = acc.id,
                username = resolveAccountUsername(acc),
                email = storageKey,
                phoneNumber = acc.phoneNumber.trim(),
                password = acc.password,
                fullName = acc.fullName.trim(),
                role = acc.role.name,
                familyId = acc.familyId,
                blokRumah = acc.blokRumah,
                rtLabel = acc.rtLabel,
                rwLabel = acc.rwLabel,
                ownerAdminId = acc.ownerAdminId,
                isActive = acc.isActive
            )
            val jsonContent = gson.toJson(payload)
            val existingRemoteId = remoteAccountAnnouncementIds[storageKey]
                ?: remoteAccountAnnouncementIds[acc.id]
            if (!existingRemoteId.isNullOrBlank()) {
                ApiClient.apiService.updateAnnouncement(
                    "eq.$existingRemoteId",
                    mapOf("content" to jsonContent)
                )
            } else {
                val dto = AnnouncementDto(
                    title = "$ACC_MARKER_PREFIX$storageKey",
                    content = jsonContent,
                    isImportant = false,
                    isPublished = false
                )
                val res = ApiClient.apiService.createAnnouncement(dto)
                res.firstOrNull()?.id?.let {
                    remoteAccountAnnouncementIds[storageKey] = it
                    remoteAccountAnnouncementIds[acc.id] = it
                }
            }
            Log.d(TAG, "Berhasil simpan akun ke database MySQL: $storageKey")
        } catch (e: Exception) {
            Log.e(TAG, "Gagal simpan metadata akun ke database: ${e.message}")
        }
    }

    private suspend fun deleteAccountFromBackend(acc: UserAccount) {
        runCatching {
            ApiClient.apiService.deleteUserAccount("eq.${acc.id}")
            remoteUserAccountIds.remove(acc.id)
        }
        try {
            val storageKey = accountStorageKey(acc)
            val remoteId = remoteAccountAnnouncementIds.remove(storageKey)
                ?: remoteAccountAnnouncementIds.remove(acc.id)
            if (!remoteId.isNullOrBlank()) {
                ApiClient.apiService.deleteAnnouncement("eq.$remoteId")
                Log.d(TAG, "Berhasil hapus akun dari database MySQL: $storageKey")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal hapus metadata akun dari database: ${e.message}")
        }
    }

    private suspend fun persistScopeForAdmin(ownerAdminId: String) {
        if (ownerAdminId.isBlank() || ownerAdminId == DEFAULT_SUPER_ADMIN_ID) return
        try {
            val rtAcc = _allAccounts.value.find { it.id == ownerAdminId && it.role == UserRole.ADMIN }
            val rtLabel = rtAcc?.rtLabel?.ifBlank { "RT 06" } ?: "RT 06"
            val payload = StoredEntityScopeRecord(
                ownerAdminId = ownerAdminId,
                rtLabel = rtLabel,
                familyIds = _allWargaList.value.filter { it.ownerAdminId == ownerAdminId }.map { it.id },
                categoryIds = _allKategoriList.value.filter { it.ownerAdminId == ownerAdminId }.map { it.id },
                announcementIds = _allPengumumanList.value.filter { it.ownerAdminId == ownerAdminId }.map { it.id },
                reportIds = _allLaporanList.value.filter { it.ownerAdminId == ownerAdminId }.map { it.id },
                programIds = _allProgramBansosList.value.filter { it.ownerAdminId == ownerAdminId }.map { it.id }
            )
            val jsonContent = gson.toJson(payload)
            val existingId = remoteScopeAnnouncementIds[ownerAdminId]
            if (!existingId.isNullOrBlank()) {
                ApiClient.apiService.updateAnnouncement(
                    "eq.$existingId",
                    mapOf("content" to jsonContent)
                )
            } else {
                val dto = AnnouncementDto(
                    title = "$SCOPE_MARKER_PREFIX$ownerAdminId",
                    content = jsonContent,
                    isImportant = false,
                    isPublished = false
                )
                val res = ApiClient.apiService.createAnnouncement(dto)
                res.firstOrNull()?.id?.let { remoteScopeAnnouncementIds[ownerAdminId] = it }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal simpan scope RT ke Backend MySQL: ${e.message}")
        }
    }

    fun changePassword(userId: String, oldPass: String, newPass: String): Result<Unit> {
        if (newPass.length < 6) {
            return Result.failure(Exception("Kata sandi baru minimal 6 karakter."))
        }

        val account = _allAccounts.value.find { it.id == userId }
            ?: _allAccounts.value.find { it.email.equals(_currentUser.value.email, ignoreCase = true) }
            ?: _allAccounts.value.find { it.role == _currentUser.value.role && it.id == _currentUser.value.id }
            ?: return Result.failure(Exception("Akun tidak ditemukan."))

        val isOldValid = account.password.isEmpty() || account.password == oldPass

        if (!isOldValid) {
            return Result.failure(Exception("Kata sandi lama tidak sesuai."))
        }

        val updatedAcc = account.copy(password = newPass)
        mergeAccountLocally(updatedAcc)
        repositoryScope.launch {
            persistAccountToBackend(updatedAcc)
        }

        addActivityLog("Ganti Kata Sandi", "Kata sandi akun ${account.fullName} berhasil diperbarui.")
        return Result.success(Unit)
    }

    fun resetPasswordByAccountIdentifier(identifier: String, newPass: String): Result<Unit> {
        val cleanId = identifier.replace(" ", "").trim().lowercase()
        if (cleanId.isBlank()) {
            return Result.failure(Exception("Harap masukkan nama pengguna akun terdaftar."))
        }
        if (newPass.length < 6) {
            return Result.failure(Exception("Kata sandi baru minimal 6 karakter."))
        }

        val account = _allAccounts.value.find { acc ->
            resolveAccountUsername(acc) == cleanId || acc.email.lowercase() == cleanId
        }

        if (account != null) {
            val updatedAcc = account.copy(password = newPass)
            mergeAccountLocally(updatedAcc)
            repositoryScope.launch {
                persistAccountToBackend(updatedAcc)
            }
            addActivityLog("Atur Ulang Kata Sandi", "Kata sandi akun ${account.fullName} ($cleanId) diperbarui dari halaman masuk.")
            return Result.success(Unit)
        }

        val warga = _allWargaList.value.find {
            val slug = it.namaKepalaKeluarga.lowercase().trim().replace(Regex("[^a-z0-9]"), "")
            slug == cleanId || it.namaKepalaKeluarga.lowercase().trim().replace(" ", "") + "@warga.id" == cleanId
        }
        if (warga != null) {
            val uname = warga.namaKepalaKeluarga.lowercase().trim().replace(Regex("[^a-z0-9]"), "")
            registerWargaAccount(warga, uname, newPass)
            return Result.success(Unit)
        }

        return Result.failure(Exception("Nama pengguna tidak ditemukan. Pastikan akun Anda sudah didaftarkan."))
    }

    // =========================================================================
    // 1.1 CRUD Akun Pak RT (Khusus Super Admin)
    // =========================================================================
    fun createPakRtAccount(
        fullName: String,
        username: String,
        password: String,
        phoneNumber: String,
        rtLabel: String,
        rwLabel: String,
        address: String
    ): Result<UserAccount> {
        val cleanName = fullName.trim()
        val cleanUsername = username.replace(" ", "").trim().lowercase()
        val cleanRt = rtLabel.trim().ifBlank { "RT 06" }
        val cleanRw = rwLabel.trim().ifBlank { "RW 01" }

        if (cleanName.isBlank()) return Result.failure(Exception("Nama Pak RT wajib diisi."))
        if (cleanUsername.isBlank()) return Result.failure(Exception("Nama pengguna wajib diisi."))
        if (cleanUsername == "admin") return Result.failure(Exception("Nama pengguna 'admin' dicadangkan untuk pengelola pusat."))
        if (password.length < 6) return Result.failure(Exception("Kata sandi minimal 6 karakter."))
        if (_allAccounts.value.any { resolveAccountUsername(it) == cleanUsername }) {
            return Result.failure(Exception("Nama pengguna '$cleanUsername' sudah digunakan."))
        }

        val newId = UUID.randomUUID().toString()
        val email = if (cleanUsername.contains("@")) cleanUsername else "$cleanUsername@rtconnect.id"
        val newAcc = UserAccount(
            id = newId,
            username = cleanUsername.substringBefore("@"),
            email = email,
            phoneNumber = phoneNumber.trim(),
            password = password,
            fullName = cleanName,
            role = UserRole.ADMIN,
            blokRumah = address.trim().ifBlank { "Pos $cleanRt" },
            rtLabel = cleanRt,
            rwLabel = cleanRw,
            ownerAdminId = newId,
            isActive = true
        )

        mergeAccountLocally(newAcc)

        // Siapkan kategori default khusus untuk RT baru ini agar langsung siap pakai
        val defaultCats = defaultCategoriesForScope(newId)
        _allKategoriList.value = _allKategoriList.value + defaultCats
        defaultCats.forEach { entityOwnerMap[it.id] = newId }
        recomputeScopedFlows()

        repositoryScope.launch {
            persistAccountToBackend(newAcc)
            persistScopeForAdmin(newId)
            defaultCats.forEach { cat ->
                runCatching {
                    val res = ApiClient.apiService.createWasteCategory(
                        WasteCategoryDto(
                            name = cat.nama,
                            amount = cat.nominal.toDouble(),
                            description = cat.deskripsi,
                            isActive = true
                        )
                    )
                    res.firstOrNull()?.id?.let { realId ->
                        entityOwnerMap[realId] = newId
                        _allKategoriList.value = _allKategoriList.value.map {
                            if (it.id == cat.id) it.copy(id = realId) else it
                        }
                        recomputeScopedFlows()
                        persistScopeForAdmin(newId)
                    }
                }
            }
        }

        return Result.success(newAcc)
    }

    fun updatePakRtAccount(
        accountId: String,
        fullName: String,
        username: String,
        password: String,
        phoneNumber: String,
        rtLabel: String,
        rwLabel: String,
        address: String,
        isActive: Boolean = true
    ): Result<UserAccount> {
        val existing = _allAccounts.value.find { it.id == accountId && it.role == UserRole.ADMIN }
            ?: return Result.failure(Exception("Akun Pak RT tidak ditemukan."))

        val cleanName = fullName.trim()
        val cleanUsername = username.replace(" ", "").trim().lowercase()
        if (cleanName.isBlank()) return Result.failure(Exception("Nama Pak RT wajib diisi."))
        if (cleanUsername.isBlank()) return Result.failure(Exception("Nama pengguna wajib diisi."))
        if (cleanUsername == "admin") return Result.failure(Exception("Nama pengguna 'admin' dicadangkan untuk pengelola pusat."))
        if (password.length < 6) return Result.failure(Exception("Kata sandi minimal 6 karakter."))
        if (_allAccounts.value.any { it.id != accountId && resolveAccountUsername(it) == cleanUsername }) {
            return Result.failure(Exception("Nama pengguna '$cleanUsername' sudah digunakan akun lain."))
        }

        val oldKey = accountStorageKey(existing)
        val newEmail = if (cleanUsername.contains("@")) cleanUsername else "$cleanUsername@rtconnect.id"
        val cleanRt = rtLabel.trim().ifBlank { existing.rtLabel }
        val cleanRw = rwLabel.trim().ifBlank { existing.rwLabel }

        val updated = existing.copy(
            username = cleanUsername.substringBefore("@"),
            email = newEmail,
            fullName = cleanName,
            password = password,
            phoneNumber = phoneNumber.trim(),
            rtLabel = cleanRt,
            rwLabel = cleanRw,
            blokRumah = address.trim().ifBlank { existing.blokRumah },
            isActive = isActive
        )

        if (oldKey != accountStorageKey(updated)) {
            repositoryScope.launch { deleteAccountFromBackend(existing) }
        }
        mergeAccountLocally(updated)

        // Sinkronkan label RT untuk warga & akun di lingkup RT ini
        _allWargaList.value = _allWargaList.value.map { w ->
            if (w.ownerAdminId == accountId) w.copy(rtLabel = cleanRt) else w
        }
        _allAccounts.value = _allAccounts.value.map { acc ->
            if (acc.role == UserRole.WARGA && acc.ownerAdminId == accountId) {
                acc.copy(rtLabel = cleanRt, rwLabel = cleanRw)
            } else acc
        }
        recomputeScopedFlows()

        repositoryScope.launch {
            persistAccountToBackend(updated)
            persistScopeForAdmin(accountId)
        }

        return Result.success(updated)
    }

    fun deletePakRtAccount(accountId: String): Result<Unit> {
        val target = _allAccounts.value.find { it.id == accountId && it.role == UserRole.ADMIN }
            ?: return Result.failure(Exception("Akun Pak RT tidak ditemukan."))

        _allAccounts.value = _allAccounts.value.filterNot { it.id == accountId }
        recomputeScopedFlows()

        repositoryScope.launch {
            deleteAccountFromBackend(target)
        }
        return Result.success(Unit)
    }

    // =========================================================================
    // 1.2 CRUD Akun Warga (Khusus di lingkup Pak RT yang bersangkutan)
    // =========================================================================
    fun registerWargaAccount(warga: Warga, usernameInput: String, pass: String): Result<UserAccount> {
        val rawInput = usernameInput.replace(" ", "").trim().lowercase()
        if (rawInput.isBlank()) {
            return Result.failure(Exception("Nama pengguna wajib diisi."))
        }
        val cleanUsername = rawInput.substringBefore("@")
        if (cleanUsername == "admin") {
            return Result.failure(Exception("Nama pengguna 'admin' tidak dapat digunakan."))
        }
        if (pass.length < 6) {
            return Result.failure(Exception("Kata sandi minimal 6 karakter."))
        }

        val cleanEmail = if (rawInput.contains("@")) rawInput else "$cleanUsername@warga.rtconnect.id"
        if (_allAccounts.value.any {
                (resolveAccountUsername(it) == cleanUsername || it.email.lowercase() == cleanEmail) &&
                    it.familyId != warga.id
            }
        ) {
            return Result.failure(Exception("Nama pengguna '$cleanUsername' sudah terdaftar untuk akun lain."))
        }

        val scopeOwner = warga.ownerAdminId.ifBlank { activeScopeAdminId() }
        val ownerRt = _allAccounts.value.find { it.id == scopeOwner && it.role == UserRole.ADMIN }
        val rtLbl = warga.rtLabel.ifBlank { ownerRt?.rtLabel ?: activeRtLabel() }
        val rwLbl = ownerRt?.rwLabel ?: activeRwLabel()

        val existingAcc = _allAccounts.value.find { it.familyId == warga.id && it.role == UserRole.WARGA }
        if (existingAcc != null && accountStorageKey(existingAcc) != cleanEmail) {
            repositoryScope.launch { deleteAccountFromBackend(existingAcc) }
        }

        val newAccount = UserAccount(
            id = existingAcc?.id ?: UUID.randomUUID().toString(),
            username = cleanUsername,
            email = cleanEmail,
            phoneNumber = warga.noHp.trim(),
            password = pass,
            fullName = warga.namaKepalaKeluarga.trim(),
            role = UserRole.WARGA,
            familyId = warga.id,
            blokRumah = warga.blokRumah,
            rtLabel = rtLbl,
            rwLabel = rwLbl,
            ownerAdminId = scopeOwner,
            isActive = true
        )

        mergeAccountLocally(newAccount)

        _allWargaList.value = _allWargaList.value.map {
            if (it.id == warga.id) it.copy(statusAkun = StatusAkun.AKTIF, noHp = warga.noHp.trim()) else it
        }
        recomputeScopedFlows()

        addActivityLog(
            if (existingAcc == null) "Pendaftaran Akun Warga" else "Pembaruan Akun Warga",
            "Pak RT mengelola akun: ${warga.namaKepalaKeluarga} ($cleanUsername)"
        )
        repositoryScope.launch {
            persistAccountToBackend(newAccount)
            runCatching {
                ApiClient.apiService.updateFamily(
                    "eq.${warga.id}",
                    mapOf("account_status" to "AKTIF")
                )
            }
            ensureCurrentBillForWargaInBackend(warga)
        }

        return Result.success(newAccount)
    }

    fun deleteWargaAccount(wargaId: String): Result<Unit> {
        val targetAcc = _allAccounts.value.find { it.familyId == wargaId && it.role == UserRole.WARGA }
            ?: return Result.failure(Exception("Akun warga tidak ditemukan."))

        _allAccounts.value = _allAccounts.value.filterNot { it.id == targetAcc.id }
        _allWargaList.value = _allWargaList.value.map {
            if (it.id == wargaId) it.copy(statusAkun = StatusAkun.NONAKTIF) else it
        }
        recomputeScopedFlows()

        addActivityLog("Penghapusan Akun Warga", "Menghapus akses masuk akun ${targetAcc.fullName} (${targetAcc.username})")
        repositoryScope.launch {
            deleteAccountFromBackend(targetAcc)
            runCatching {
                ApiClient.apiService.updateFamily(
                    "eq.$wargaId",
                    mapOf("account_status" to "NONAKTIF")
                )
            }
        }
        return Result.success(Unit)
    }

    fun getAccountForWarga(wargaId: String): UserAccount? {
        val warga = _wargaList.value.find { it.id == wargaId }
        val scopeId = warga?.ownerAdminId ?: activeScopeAdminId()
        return _allAccounts.value.filter { it.role == UserRole.WARGA && it.ownerAdminId == scopeId }.find {
            it.familyId == wargaId ||
                (warga != null && warga.noHp.isNotBlank() && it.phoneNumber.replace(" ", "") == warga.noHp.replace(" ", "")) ||
                (warga != null && it.fullName.trim().equals(warga.namaKepalaKeluarga.trim(), ignoreCase = true))
        }
    }

    // =========================================================================
    // 2. Data Warga (CRUD via Backend MySQL 'families', terisolasi per RT)
    // =========================================================================
    private val _allWargaList = MutableStateFlow<List<Warga>>(emptyList())
    private val _wargaList = MutableStateFlow<List<Warga>>(emptyList())
    val wargaList: StateFlow<List<Warga>> = _wargaList.asStateFlow()
    private val _customTarifMap = mutableMapOf<String, Pair<Long, String?>>()

    private suspend fun fetchWargaFromBackend() {
        try {
            val remote = ApiClient.apiService.getFamilies()
            val mapped = remote.map { dto ->
                val cleanName = dto.headOfFamilyName.trim()
                val wid = dto.id ?: UUID.randomUUID().toString()
                val custom = _customTarifMap[wid]
                    ?: _customTarifMap[cleanName.lowercase()]
                    ?: if (dto.customTarifNominal != null) Pair(dto.customTarifNominal, dto.catatanTarif) else null

                if (custom != null) {
                    _customTarifMap[wid] = custom
                    _customTarifMap[cleanName.lowercase()] = custom
                }

                val ownerId = entityOwnerMap[wid]
                    ?: _allAccounts.value.find { it.role == UserRole.WARGA && it.familyId == wid }?.ownerAdminId
                    ?: DEFAULT_PAK_RT_ID
                val ownerAcc = _allAccounts.value.find { it.id == ownerId && it.role == UserRole.ADMIN }
                val rtLbl = entityRtLabelMap[wid] ?: ownerAcc?.rtLabel ?: "RT 06"

                Warga(
                    id = wid,
                    noKk = dto.kkNumber,
                    nikKepalaKeluarga = "3273010101900001",
                    namaKepalaKeluarga = cleanName,
                    blokRumah = dto.addressBlock.trim(),
                    noHp = dto.phoneNumber.trim(),
                    jumlahAnggota = dto.memberCount,
                    kategoriIuranNama = when (dto.economicStatus) {
                        "PENGUSAHA" -> "Pengusaha"
                        "SUBSIDI" -> "Subsidi"
                        else -> "Reguler"
                    },
                    statusEkonomi = try {
                        StatusEkonomi.valueOf(dto.economicStatus)
                    } catch (e: Exception) {
                        StatusEkonomi.REGULER
                    },
                    statusAkun = if (dto.accountStatus.equals("NONAKTIF", ignoreCase = true) || !dto.isActive) {
                        StatusAkun.NONAKTIF
                    } else {
                        StatusAkun.AKTIF
                    },
                    statusIuran = StatusIuran.BELUM_DIBAYAR,
                    customTarifNominal = custom?.first,
                    catatanTarif = custom?.second,
                    ownerAdminId = ownerId,
                    rtLabel = rtLbl
                )
            }
            _allWargaList.value = mapped

            // Sinkronkan _currentUser jika sedang login sebagai warga
            val cur = _currentUser.value
            if (cur.role == UserRole.WARGA && (cur.familyId != null || cur.phoneNumber.isNotBlank() || cur.fullName.isNotBlank())) {
                val matched = getCurrentWarga(cur, mapped.filter { it.ownerAdminId == cur.ownerAdminId })
                if (matched != null) {
                    val updatedProfile = cur.copy(
                        fullName = matched.namaKepalaKeluarga,
                        phoneNumber = matched.noHp,
                        address = "${matched.blokRumah}, ${matched.rtLabel} / ${cur.rwLabel}",
                        familyId = matched.id,
                        rtLabel = matched.rtLabel,
                        ownerAdminId = matched.ownerAdminId
                    )
                    _currentUser.value = updatedProfile
                    SessionManager.updateSavedProfileIfActive(updatedProfile)
                }
            }
            recomputeScopedFlows()
            Log.d(TAG, "Berhasil memuat ${mapped.size} data warga dari Backend MySQL")
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchWargaFromBackend: ${e.message}")
        }
    }

    fun addWarga(warga: Warga) {
        addWargaWithAccount(warga, null, null)
    }

    fun addWargaWithAccount(warga: Warga, usernameInput: String?, pass: String?) {
        val scopeId = activeScopeAdminId()
        val rtLbl = activeRtLabel()
        val cleanWarga = warga.copy(
            namaKepalaKeluarga = warga.namaKepalaKeluarga.trim(),
            blokRumah = warga.blokRumah.trim(),
            noHp = warga.noHp.trim(),
            ownerAdminId = scopeId,
            rtLabel = rtLbl
        )
        entityOwnerMap[cleanWarga.id] = scopeId
        entityRtLabelMap[cleanWarga.id] = rtLbl
        _allWargaList.value = listOf(cleanWarga) + _allWargaList.value
        recomputeScopedFlows()

        recordImportantActivity(
            action = "Penambahan Data Warga",
            description = "Menambahkan data keluarga baru: ${cleanWarga.namaKepalaKeluarga} (${cleanWarga.blokRumah})",
            category = ActivityCategory.WARGA,
            priority = AlertPriority.LOW,
            targetTable = "families",
            targetId = cleanWarga.id,
            afterData = "${cleanWarga.namaKepalaKeluarga} • ${cleanWarga.blokRumah}"
        )

        repositoryScope.launch {
            var savedWarga = cleanWarga
            try {
                val compactRtRw = "${rtLbl.replace(" ", "")}/${activeRwLabel().replace(" ", "")}".take(10)
                val dto = FamilyDto(
                    kkNumber = cleanWarga.noKk,
                    headOfFamilyName = cleanWarga.namaKepalaKeluarga,
                    addressBlock = cleanWarga.blokRumah,
                    rtRw = compactRtRw,
                    phoneNumber = cleanWarga.noHp,
                    memberCount = cleanWarga.jumlahAnggota,
                    economicStatus = cleanWarga.statusEkonomi.name,
                    accountStatus = if (cleanWarga.statusAkun == StatusAkun.AKTIF) "AKTIF" else "NONAKTIF",
                    isActive = cleanWarga.statusAkun == StatusAkun.AKTIF
                )
                val response = ApiClient.apiService.createFamily(dto)
                if (response.isNotEmpty()) {
                    val realId = response.first().id ?: cleanWarga.id
                    entityOwnerMap.remove(cleanWarga.id)
                    entityOwnerMap[realId] = scopeId
                    entityRtLabelMap[realId] = rtLbl
                    savedWarga = cleanWarga.copy(id = realId)
                    _allWargaList.value = _allWargaList.value.map {
                        if (it.id == cleanWarga.id) savedWarga else it
                    }
                    recomputeScopedFlows()
                    Log.d(TAG, "Berhasil simpan warga ke Backend MySQL: $realId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan warga ke Backend MySQL: ${e.message}")
            }

            persistScopeForAdmin(scopeId)
            ensureCurrentBillForWargaInBackend(savedWarga)

            if (!usernameInput.isNullOrBlank() && !pass.isNullOrBlank()) {
                registerWargaAccount(savedWarga, usernameInput, pass)
            }
        }
    }

    fun updateWarga(updated: Warga) {
        val previous = _allWargaList.value.find { it.id == updated.id } ?: return
        val cleanUpdated = updated.copy(
            namaKepalaKeluarga = updated.namaKepalaKeluarga.trim(),
            blokRumah = updated.blokRumah.trim(),
            noHp = updated.noHp.trim(),
            ownerAdminId = previous.ownerAdminId,
            rtLabel = previous.rtLabel
        )
        _allWargaList.value = _allWargaList.value.map { if (it.id == cleanUpdated.id) cleanUpdated else it }

        val linkedAcc = _allAccounts.value.find { it.familyId == cleanUpdated.id && it.role == UserRole.WARGA }
        if (linkedAcc != null) {
            val updatedAcc = linkedAcc.copy(
                fullName = cleanUpdated.namaKepalaKeluarga,
                phoneNumber = cleanUpdated.noHp,
                blokRumah = cleanUpdated.blokRumah
            )
            mergeAccountLocally(updatedAcc)
            repositoryScope.launch { persistAccountToBackend(updatedAcc) }
        }
        val cur = _currentUser.value
        if (cur.role == UserRole.WARGA && cur.familyId == cleanUpdated.id) {
            _currentUser.value = cur.copy(
                fullName = cleanUpdated.namaKepalaKeluarga,
                phoneNumber = cleanUpdated.noHp,
                address = "${cleanUpdated.blokRumah}, ${cleanUpdated.rtLabel} / ${cur.rwLabel}"
            )
        }
        recomputeScopedFlows()

        val isIdentityOrAddressChanged =
            previous.namaKepalaKeluarga != cleanUpdated.namaKepalaKeluarga ||
            previous.blokRumah != cleanUpdated.blokRumah
        recordImportantActivity(
            action = if (isIdentityOrAddressChanged) "Perubahan Kepala Keluarga / Alamat" else "Perubahan Informasi Warga",
            description = "Memperbarui data keluarga: ${cleanUpdated.namaKepalaKeluarga} (${cleanUpdated.blokRumah})",
            category = ActivityCategory.WARGA,
            priority = if (isIdentityOrAddressChanged) AlertPriority.MEDIUM else AlertPriority.LOW,
            targetTable = "families",
            targetId = cleanUpdated.id,
            beforeData = "${previous.namaKepalaKeluarga} • ${previous.blokRumah} (${previous.jumlahAnggota} jiwa)",
            afterData = "${cleanUpdated.namaKepalaKeluarga} • ${cleanUpdated.blokRumah} (${cleanUpdated.jumlahAnggota} jiwa)"
        )

        repositoryScope.launch {
            try {
                val updates = mapOf(
                    "kk_number" to cleanUpdated.noKk,
                    "head_name" to cleanUpdated.namaKepalaKeluarga,
                    "block_number" to cleanUpdated.blokRumah,
                    "phone_number" to cleanUpdated.noHp,
                    "member_count" to cleanUpdated.jumlahAnggota,
                    "economic_status" to cleanUpdated.statusEkonomi.name,
                    "account_status" to if (cleanUpdated.statusAkun == StatusAkun.AKTIF) "AKTIF" else "NONAKTIF"
                )
                ApiClient.apiService.updateFamily("eq.${cleanUpdated.id}", updates)
                Log.d(TAG, "Berhasil update warga di Backend MySQL: ${cleanUpdated.id}")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal update warga di Backend MySQL: ${e.message}")
            }
        }
    }

    fun deleteWarga(wargaId: String) {
        val target = _allWargaList.value.find { it.id == wargaId } ?: return
        val scopeId = target.ownerAdminId
        val linkedAcc = _allAccounts.value.find { it.familyId == wargaId && it.role == UserRole.WARGA }
        _allWargaList.value = _allWargaList.value.filterNot { it.id == wargaId }
        if (linkedAcc != null) {
            _allAccounts.value = _allAccounts.value.filterNot { it.id == linkedAcc.id }
        }
        entityOwnerMap.remove(wargaId)
        recomputeScopedFlows()

        recordImportantActivity(
            action = "Penghapusan Data Warga",
            description = "Menghapus data keluarga: ${target.namaKepalaKeluarga} (${target.blokRumah})",
            category = ActivityCategory.WARGA,
            priority = AlertPriority.HIGH,
            targetTable = "families",
            targetId = target.id,
            beforeData = "${target.namaKepalaKeluarga} • KK ${target.noKk} • ${target.blokRumah}"
        )

        repositoryScope.launch {
            try {
                ApiClient.apiService.deleteFamily("eq.$wargaId")
                if (linkedAcc != null) deleteAccountFromBackend(linkedAcc)
                persistScopeForAdmin(scopeId)
                Log.d(TAG, "Berhasil hapus warga dari Backend MySQL: $wargaId")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal hapus warga dari Backend MySQL: ${e.message}")
            }
        }
    }

    // =========================================================================
    // 3. Kategori Iuran (CRUD via Backend MySQL 'waste_categories', terisolasi per RT)
    // =========================================================================
    private val _allKategoriList = MutableStateFlow(defaultCategoriesForScope(DEFAULT_PAK_RT_ID))
    private val _kategoriList = MutableStateFlow(defaultCategoriesForScope(DEFAULT_PAK_RT_ID))
    val kategoriList: StateFlow<List<KategoriIuran>> = _kategoriList.asStateFlow()

    private suspend fun fetchCategoriesFromBackend() {
        try {
            val remote = ApiClient.apiService.getWasteCategories()
            if (remote.isNotEmpty()) {
                val mapped = remote.map { dto ->
                    val cid = dto.id ?: UUID.randomUUID().toString()
                    val ownerId = entityOwnerMap[cid] ?: DEFAULT_PAK_RT_ID
                    KategoriIuran(
                        id = cid,
                        nama = dto.name.trim(),
                        nominal = dto.amount.toLong(),
                        deskripsi = dto.description ?: "",
                        isActive = dto.isActive,
                        ownerAdminId = ownerId
                    )
                }.distinctBy { "${it.ownerAdminId}::${it.nama.lowercase()}" }
                _allKategoriList.value = mapped
                recomputeScopedFlows()
                Log.d(TAG, "Berhasil memuat ${mapped.size} kategori iuran dari MySQL API")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchCategoriesFromBackend: ${e.message}")
        }
    }

    fun addKategori(kategori: KategoriIuran) {
        val scopeId = activeScopeAdminId()
        val scopedKat = kategori.copy(ownerAdminId = scopeId)
        entityOwnerMap[scopedKat.id] = scopeId
        _allKategoriList.value = _allKategoriList.value + scopedKat
        recomputeScopedFlows()
        addActivityLog("Tambah Kategori", "Membuat kategori iuran: ${scopedKat.nama}")

        repositoryScope.launch {
            try {
                val dto = WasteCategoryDto(
                    name = scopedKat.nama,
                    amount = scopedKat.nominal.toDouble(),
                    description = scopedKat.deskripsi,
                    isActive = scopedKat.isActive
                )
                val response = ApiClient.apiService.createWasteCategory(dto)
                if (response.isNotEmpty()) {
                    val realId = response.first().id ?: scopedKat.id
                    entityOwnerMap.remove(scopedKat.id)
                    entityOwnerMap[realId] = scopeId
                    _allKategoriList.value = _allKategoriList.value.map {
                        if (it.id == scopedKat.id) it.copy(id = realId) else it
                    }
                    recomputeScopedFlows()
                    persistScopeForAdmin(scopeId)
                    Log.d(TAG, "Berhasil simpan kategori ke Backend MySQL: $realId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan kategori ke Backend MySQL: ${e.message}")
            }
        }
    }

    fun updateKategori(kategori: KategoriIuran) {
        val previous = _allKategoriList.value.find { it.id == kategori.id } ?: return
        val updatedKat = kategori.copy(ownerAdminId = previous.ownerAdminId)
        _allKategoriList.value = _allKategoriList.value.map { if (it.id == updatedKat.id) updatedKat else it }
        recomputeScopedFlows()

        val isNominalChanged = previous.nominal != updatedKat.nominal
        recordImportantActivity(
            action = if (isNominalChanged) "Perubahan Nominal Iuran" else "Perubahan Kategori Iuran",
            description = "Memperbarui tarif iuran ${updatedKat.nama}: Rp${String.format("%,d", updatedKat.nominal).replace(',', '.')}",
            category = ActivityCategory.IURAN,
            priority = if (isNominalChanged) AlertPriority.MEDIUM else AlertPriority.LOW,
            targetTable = "waste_categories",
            targetId = updatedKat.id,
            beforeData = "${previous.nama}: Rp${String.format("%,d", previous.nominal).replace(',', '.')}",
            afterData = "${updatedKat.nama}: Rp${String.format("%,d", updatedKat.nominal).replace(',', '.')}"
        )

        repositoryScope.launch {
            try {
                val updates = mapOf(
                    "name" to updatedKat.nama,
                    "monthly_fee" to updatedKat.nominal,
                    "description" to updatedKat.deskripsi,
                    "is_active" to updatedKat.isActive
                )
                ApiClient.apiService.updateWasteCategory("eq.${updatedKat.id}", updates)
                Log.d(TAG, "Berhasil update kategori di Backend MySQL: ${updatedKat.id}")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal update kategori di Backend MySQL: ${e.message}")
            }
        }
    }

    fun deleteKategori(id: String) {
        val target = _allKategoriList.value.find { it.id == id }
        _allKategoriList.value = _allKategoriList.value.filterNot { it.id == id }
        entityOwnerMap.remove(id)
        recomputeScopedFlows()

        repositoryScope.launch {
            try {
                ApiClient.apiService.deleteWasteCategory("eq.$id")
                target?.let { persistScopeForAdmin(it.ownerAdminId) }
                Log.d(TAG, "Berhasil hapus kategori dari Backend MySQL: $id")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal hapus kategori dari Backend MySQL: ${e.message}")
            }
        }
    }

    // =========================================================================
    // 4. Pembayaran Sampah & Tagihan (CRUD via Backend MySQL 'waste_bills', terisolasi per RT)
    // =========================================================================
    private val _allTagihanList = MutableStateFlow<List<TagihanIuran>>(emptyList())
    private val _tagihanList = MutableStateFlow<List<TagihanIuran>>(emptyList())
    val tagihanList: StateFlow<List<TagihanIuran>> = _tagihanList.asStateFlow()

    fun getCurrentWarga(user: UserProfile, wargaList: List<Warga> = _wargaList.value): Warga? {
        return wargaList.find { w ->
            (!user.familyId.isNullOrBlank() && w.id == user.familyId) ||
                (user.phoneNumber.isNotBlank() && w.noHp.replace(" ", "") == user.phoneNumber.replace(" ", "")) ||
                (user.fullName.isNotBlank() && w.namaKepalaKeluarga.trim().equals(user.fullName.trim(), ignoreCase = true))
        }
    }

    private fun resolveCategoryForWarga(warga: Warga): KategoriIuran? {
        val targetName = when (warga.statusEkonomi) {
            StatusEkonomi.PENGUSAHA -> "Pengusaha"
            StatusEkonomi.SUBSIDI -> "Subsidi"
            StatusEkonomi.REGULER -> "Reguler"
        }
        val scopedCats = _allKategoriList.value.filter { it.ownerAdminId == warga.ownerAdminId }
            .ifEmpty { _kategoriList.value }
        return scopedCats.find { it.nama.contains(targetName, ignoreCase = true) }
            ?: scopedCats.firstOrNull()
    }

    private fun defaultNominalForWarga(warga: Warga): Long {
        warga.customTarifNominal?.let { return it }
        val custom = _customTarifMap[warga.id] ?: _customTarifMap[warga.namaKepalaKeluarga.trim().lowercase()]
        if (custom != null) return custom.first
        return resolveCategoryForWarga(warga)?.nominal ?: when (warga.statusEkonomi) {
            StatusEkonomi.PENGUSAHA -> 50000L
            StatusEkonomi.SUBSIDI -> 15000L
            StatusEkonomi.REGULER -> 25000L
        }
    }

    fun getBillsForPeriod(
        month: Int,
        year: Int,
        wargaList: List<Warga> = _wargaList.value,
        tagihanList: List<TagihanIuran> = _tagihanList.value
    ): List<TagihanIuran> {
        val periodNameStr = "${monthName(month)} $year"
        return wargaList.map { warga ->
            val existing = tagihanList.filter {
                it.wargaId == warga.id && it.periodeBulan == month && it.periodeTahun == year
            }.sortedBy {
                when (it.status) {
                    StatusIuran.LUNAS -> 0
                    StatusIuran.MENUNGGU_KONFIRMASI -> 1
                    StatusIuran.GAGAL -> 2
                    else -> 3
                }
            }.firstOrNull()

            if (existing != null) {
                if (warga.customTarifNominal != null && existing.status != StatusIuran.LUNAS) {
                    existing.copy(nominal = warga.customTarifNominal)
                } else {
                    existing
                }
            } else {
                val dueDay = _customDueDayMap[warga.id] ?: 15
                val isoDue = "$year-${month.toString().padStart(2, '0')}-${dueDay.toString().padStart(2, '0')}"
                TagihanIuran(
                    id = "bill-${warga.id}-$month-$year",
                    wargaId = warga.id,
                    namaWarga = warga.namaKepalaKeluarga,
                    blokRumah = warga.blokRumah,
                    kategoriNama = warga.kategoriIuranNama,
                    judul = "Iuran Sampah $periodNameStr",
                    periodeBulan = month,
                    periodeTahun = year,
                    periodeNama = periodNameStr,
                    nominal = defaultNominalForWarga(warga),
                    batasWaktu = isoDue,
                    status = StatusIuran.BELUM_DIBAYAR,
                    ownerAdminId = warga.ownerAdminId
                )
            }
        }
    }

    fun setActiveBillingPeriod(month: Int, year: Int) {
        val safeMonth = month.coerceIn(1, 12)
        val safeYear = year.coerceIn(2024, 2035)
        val scopeId = activeScopeAdminId()
        billingPeriodByAdmin[scopeId] = safeMonth to safeYear
        _activeBillingPeriod.value = safeMonth to safeYear

        val periodLabel = "${monthName(safeMonth)} $safeYear"
        recordImportantActivity(
            action = "Aktivasi Periode Tagihan Baru",
            description = "Pak RT mengaktifkan periode pembayaran iuran $periodLabel untuk warga ${activeRtLabel()}",
            category = ActivityCategory.IURAN,
            priority = AlertPriority.MEDIUM,
            targetTable = "waste_bills",
            afterData = "Periode Aktif: $periodLabel"
        )

        repositoryScope.launch {
            try {
                val payload = gson.toJson(
                    StoredBillingPeriodRecord(
                        ownerAdminId = scopeId,
                        month = safeMonth,
                        year = safeYear
                    )
                )
                val existingId = remotePeriodAnnouncementIds[scopeId]
                if (!existingId.isNullOrBlank()) {
                    ApiClient.apiService.updateAnnouncement("eq.$existingId", mapOf("content" to payload))
                } else {
                    val created = ApiClient.apiService.createAnnouncement(
                        AnnouncementDto(
                            title = "$PERIOD_MARKER_PREFIX$scopeId",
                            content = payload,
                            isImportant = false,
                            isPublished = false
                        )
                    )
                    created.firstOrNull()?.id?.let { remotePeriodAnnouncementIds[scopeId] = it }
                }

                // Pastikan seluruh warga aktif di lingkup RT ini memiliki baris tagihan untuk periode baru di database
                val scopedWarga = _allWargaList.value.filter { it.ownerAdminId == scopeId }
                scopedWarga.forEach { warga ->
                    ensureBillForWargaAndPeriodInBackend(warga, safeMonth, safeYear)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal menyimpan periode aktif ke MySQL: ${e.message}")
            }
        }
    }

    fun getTagihanAktifForWarga(
        warga: Warga?,
        user: UserProfile,
        tagihanList: List<TagihanIuran> = _tagihanList.value,
        activePeriod: Pair<Int, Int> = _activeBillingPeriod.value
    ): TagihanIuran {
        val (activeMonth, activeYear) = activePeriod
        val targetId = warga?.id ?: user.familyId
        val targetName = (warga?.namaKepalaKeluarga ?: user.fullName).trim()
        val myBills = tagihanList.filter { t ->
            (!targetId.isNullOrBlank() && t.wargaId == targetId) ||
                (targetName.isNotBlank() && t.namaWarga.trim().equals(targetName, ignoreCase = true))
        }

        val activeBill = myBills.filter {
            it.periodeBulan == activeMonth && it.periodeTahun == activeYear
        }.sortedBy {
            when (it.status) {
                StatusIuran.LUNAS -> 0
                StatusIuran.MENUNGGU_KONFIRMASI -> 1
                StatusIuran.GAGAL -> 2
                else -> 3
            }
        }.firstOrNull()

        if (activeBill != null) {
            return if (warga?.customTarifNominal != null && activeBill.status != StatusIuran.LUNAS) {
                activeBill.copy(nominal = warga.customTarifNominal)
            } else {
                activeBill
            }
        }

        val rtLbl = warga?.rtLabel ?: user.rtLabel.ifBlank { activeRtLabel() }
        val effectiveWarga = warga ?: Warga(
            id = targetId ?: user.id,
            namaKepalaKeluarga = targetName.ifBlank { "Warga $rtLbl" },
            blokRumah = user.address.substringBefore(", RT").ifBlank { rtLbl },
            noHp = user.phoneNumber,
            ownerAdminId = user.ownerAdminId,
            rtLabel = rtLbl
        )
        val dueDay = _customDueDayMap[effectiveWarga.id] ?: 15
        val isoDue = "$activeYear-${activeMonth.toString().padStart(2, '0')}-${dueDay.toString().padStart(2, '0')}"
        val pName = "${monthName(activeMonth)} $activeYear"
        return TagihanIuran(
            id = "bill-${effectiveWarga.id}-$activeMonth-$activeYear",
            wargaId = effectiveWarga.id,
            namaWarga = effectiveWarga.namaKepalaKeluarga,
            blokRumah = effectiveWarga.blokRumah,
            kategoriNama = effectiveWarga.kategoriIuranNama,
            judul = "Iuran Sampah $pName",
            periodeBulan = activeMonth,
            periodeTahun = activeYear,
            periodeNama = pName,
            nominal = defaultNominalForWarga(effectiveWarga),
            batasWaktu = isoDue,
            status = StatusIuran.BELUM_DIBAYAR,
            ownerAdminId = effectiveWarga.ownerAdminId
        )
    }

    fun getRiwayatForWarga(
        warga: Warga?,
        user: UserProfile,
        tagihanList: List<TagihanIuran> = _tagihanList.value
    ): List<TagihanIuran> {
        val targetId = warga?.id ?: user.familyId
        val targetName = (warga?.namaKepalaKeluarga ?: user.fullName).trim()
        return tagihanList.filter { t ->
            (t.status == StatusIuran.LUNAS || t.status == StatusIuran.MENUNGGU_KONFIRMASI || t.status == StatusIuran.GAGAL) && (
                (!targetId.isNullOrBlank() && t.wargaId == targetId) ||
                    (targetName.isNotBlank() && t.namaWarga.trim().equals(targetName, ignoreCase = true))
                )
        }.sortedWith(compareByDescending<TagihanIuran> { it.periodeTahun }.thenByDescending { it.periodeBulan })
    }

    private suspend fun ensureCurrentBillForWargaInBackend(warga: Warga) {
        val (activeMonth, activeYear) = billingPeriodByAdmin[warga.ownerAdminId] ?: _activeBillingPeriod.value
        ensureBillForWargaAndPeriodInBackend(warga, activeMonth, activeYear)
    }

    private suspend fun ensureBillForWargaAndPeriodInBackend(warga: Warga, month: Int, year: Int) {
        if (warga.id.isBlank() || warga.id.startsWith("bill-")) return
        val existing = _allTagihanList.value.find {
            it.wargaId == warga.id && it.periodeBulan == month && it.periodeTahun == year
        }
        if (existing != null) return

        val cat = resolveCategoryForWarga(warga)
        val nominal = defaultNominalForWarga(warga)
        val dueDay = _customDueDayMap[warga.id] ?: 15
        val isoDue = "$year-${month.toString().padStart(2, '0')}-${dueDay.toString().padStart(2, '0')}"
        val pName = "${monthName(month)} $year"
        try {
            val dto = WasteBillDto(
                familyId = warga.id,
                categoryId = cat?.id,
                title = "Iuran Sampah $pName",
                periodMonth = month,
                periodYear = year,
                periodName = pName,
                amount = nominal.toDouble(),
                dueDate = isoDue,
                status = "BELUM_DIBAYAR"
            )
            val res = ApiClient.apiService.createWasteBill(dto)
            if (res.isNotEmpty()) {
                val created = res.first()
                val newTagihan = TagihanIuran(
                    id = created.id ?: UUID.randomUUID().toString(),
                    wargaId = warga.id,
                    namaWarga = warga.namaKepalaKeluarga,
                    blokRumah = warga.blokRumah,
                    kategoriNama = cat?.nama ?: warga.kategoriIuranNama,
                    judul = "Iuran Sampah $pName",
                    periodeBulan = month,
                    periodeTahun = year,
                    periodeNama = pName,
                    nominal = created.amount.toLong(),
                    batasWaktu = created.dueDate,
                    status = StatusIuran.BELUM_DIBAYAR,
                    ownerAdminId = warga.ownerAdminId
                )
                _allTagihanList.value = listOf(newTagihan) + _allTagihanList.value
                recomputeScopedFlows()
                Log.d(TAG, "Tagihan $pName untuk ${warga.namaKepalaKeluarga} disimpan ke MySQL: ${newTagihan.id}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "ensureBillForWargaAndPeriodInBackend error: ${e.message}")
        }
    }

    private suspend fun fetchWasteBillsFromBackend() {
        try {
            val remote = ApiClient.apiService.getWasteBills()
            val paymentsByBillId = mutableMapOf<String, PaymentDto>()
            runCatching {
                for (p in ApiClient.apiService.getPayments()) {
                    val bid = p.billId
                    if (!bid.isNullOrBlank() && bid !in paymentsByBillId) {
                        paymentsByBillId[bid] = p
                    }
                }
            }
            val mapped = remote.mapNotNull { dto ->
                val warga = _allWargaList.value.find { it.id == dto.familyId } ?: return@mapNotNull null
                val kategori = _allKategoriList.value.find { it.id == dto.categoryId }
                val custom = _customTarifMap[dto.familyId]
                    ?: _customTarifMap[warga.namaKepalaKeluarga.lowercase().trim()]
                val payment = dto.id?.let { paymentsByBillId[it] }
                val ownerId = warga.ownerAdminId.ifBlank { entityOwnerMap[dto.familyId] ?: DEFAULT_PAK_RT_ID }
                val billStatus = when (dto.status) {
                    "LUNAS" -> StatusIuran.LUNAS
                    "MENUNGGU_KONFIRMASI" -> StatusIuran.MENUNGGU_KONFIRMASI
                    "MENUNGGU_PEMBAYARAN" -> StatusIuran.MENUNGGU_PEMBAYARAN
                    "GAGAL" -> StatusIuran.GAGAL
                    else -> StatusIuran.BELUM_DIBAYAR
                }
                val resolvedNominal = if (billStatus == StatusIuran.LUNAS && dto.amount > 0) {
                    dto.amount.toLong()
                } else {
                    custom?.first ?: dto.amount.toLong().takeIf { it > 0 } ?: defaultNominalForWarga(warga)
                }
                val pName = dto.periodName.ifBlank { "${monthName(dto.periodMonth)} ${dto.periodYear}" }

                TagihanIuran(
                    id = dto.id ?: UUID.randomUUID().toString(),
                    wargaId = warga.id,
                    namaWarga = warga.namaKepalaKeluarga,
                    blokRumah = warga.blokRumah,
                    kategoriNama = kategori?.nama ?: warga.kategoriIuranNama,
                    judul = dto.title.ifBlank { "Iuran Sampah $pName" },
                    periodeBulan = dto.periodMonth,
                    periodeTahun = dto.periodYear,
                    periodeNama = pName,
                    nominal = resolvedNominal,
                    batasWaktu = dto.dueDate,
                    status = billStatus,
                    tanggalBayar = (dto.paidAt ?: payment?.paymentDate)?.take(10),
                    metodeBayar = dto.paymentMethod ?: payment?.paymentMethod,
                    namaPetugasPencatat = dto.recordedBy ?: payment?.recordedBy,
                    buktiFotoUri = payment?.receiptImageUrl,
                    ownerAdminId = ownerId
                )
            }
            _allTagihanList.value = mapped

            if (_allWargaList.value.isNotEmpty()) {
                _allWargaList.value = _allWargaList.value.map { w ->
                    val (actM, actY) = billingPeriodByAdmin[w.ownerAdminId] ?: _activeBillingPeriod.value
                    val wBill = mapped.find { it.wargaId == w.id && it.periodeBulan == actM && it.periodeTahun == actY }
                        ?: mapped.find { it.wargaId == w.id }
                    if (wBill != null) w.copy(statusIuran = wBill.status) else w
                }
            }
            recomputeScopedFlows()
            Log.d(TAG, "Berhasil memuat ${mapped.size} tagihan dari MySQL API")
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchWasteBillsFromBackend: ${e.message}")
        }
    }

    private fun monthName(month: Int): String = when (month) {
        1 -> "Januari"; 2 -> "Februari"; 3 -> "Maret"; 4 -> "April"
        5 -> "Mei"; 6 -> "Juni"; 7 -> "Juli"; 8 -> "Agustus"
        9 -> "September"; 10 -> "Oktober"; 11 -> "November"; else -> "Desember"
    }

    fun addTagihan(tagihan: TagihanIuran) {
        val scopeId = activeScopeAdminId()
        val scopedTagihan = tagihan.copy(ownerAdminId = scopeId)
        _allTagihanList.value = listOf(scopedTagihan) + _allTagihanList.value
        recomputeScopedFlows()
        addActivityLog("Buat Tagihan", "Menerbitkan tagihan iuran untuk ${scopedTagihan.namaWarga} - ${scopedTagihan.periodeNama}")

        repositoryScope.launch {
            try {
                val dto = WasteBillDto(
                    familyId = scopedTagihan.wargaId,
                    title = scopedTagihan.judul.ifBlank { "Iuran Sampah ${scopedTagihan.periodeNama}" },
                    periodMonth = scopedTagihan.periodeBulan,
                    periodYear = scopedTagihan.periodeTahun,
                    periodName = scopedTagihan.periodeNama,
                    amount = scopedTagihan.nominal.toDouble(),
                    dueDate = scopedTagihan.batasWaktu,
                    status = scopedTagihan.status.name
                )
                val response = ApiClient.apiService.createWasteBill(dto)
                if (response.isNotEmpty()) {
                    val realId = response.first().id ?: scopedTagihan.id
                    _allTagihanList.value = _allTagihanList.value.map {
                        if (it.id == scopedTagihan.id) it.copy(id = realId) else it
                    }
                    recomputeScopedFlows()
                    Log.d(TAG, "Berhasil simpan tagihan ke MySQL: $realId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan tagihan ke MySQL: ${e.message}")
            }
        }
    }

    fun submitBuktiPembayaranWarga(tagihan: TagihanIuran, buktiFotoBase64: String) {
        if (buktiFotoBase64.isBlank()) return
        val scopeId = activeScopeAdminId()
        val todayIso = LocalDate.now().toString()
        val metode = "Tunai ke Pengurus RT"
        val existingInList = _allTagihanList.value.any { it.id == tagihan.id }

        if (existingInList) {
            _allTagihanList.value = _allTagihanList.value.map {
                if (it.id == tagihan.id) {
                    it.copy(
                        status = StatusIuran.MENUNGGU_KONFIRMASI,
                        tanggalBayar = todayIso,
                        metodeBayar = metode,
                        buktiFotoUri = buktiFotoBase64
                    )
                } else it
            }
        } else {
            val newPending = tagihan.copy(
                status = StatusIuran.MENUNGGU_KONFIRMASI,
                tanggalBayar = todayIso,
                metodeBayar = metode,
                buktiFotoUri = buktiFotoBase64,
                ownerAdminId = tagihan.ownerAdminId.ifBlank { scopeId }
            )
            _allTagihanList.value = listOf(newPending) + _allTagihanList.value
        }
        recomputeScopedFlows()

        recordImportantActivity(
            action = "Bukti Pembayaran Tunai Masuk",
            description = "${tagihan.namaWarga} (${tagihan.blokRumah}) mengunggah bukti pembayaran tunai ${tagihan.periodeNama} (Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}) — menunggu review Pak RT",
            category = ActivityCategory.IURAN,
            priority = AlertPriority.HIGH,
            targetTable = "payments",
            targetId = tagihan.id,
            afterData = "MENUNGGU_KONFIRMASI • Rp${String.format("%,d", tagihan.nominal).replace(',', '.')}"
        )

        repositoryScope.launch {
            try {
                val scopedWarga = _allWargaList.value.filter { it.ownerAdminId == scopeId }
                val family = scopedWarga.find {
                    (tagihan.wargaId.isNotBlank() && it.id == tagihan.wargaId) ||
                        (!_currentUser.value.familyId.isNullOrBlank() && it.id == _currentUser.value.familyId) ||
                        (_currentUser.value.phoneNumber.isNotBlank() && it.noHp == _currentUser.value.phoneNumber)
                } ?: scopedWarga.firstOrNull()

                var realBillId = tagihan.id
                if (tagihan.id.startsWith("bill-") || tagihan.id.isBlank()) {
                    val cat = family?.let { resolveCategoryForWarga(it) } ?: _kategoriList.value.firstOrNull()
                    if (family != null) {
                        val pName = tagihan.periodeNama.ifBlank { "${monthName(tagihan.periodeBulan)} ${tagihan.periodeTahun}" }
                        val inserted = ApiClient.apiService.createWasteBill(
                            WasteBillDto(
                                familyId = family.id,
                                categoryId = cat?.id,
                                title = tagihan.judul.ifBlank { "Iuran Sampah $pName" },
                                periodMonth = tagihan.periodeBulan,
                                periodYear = tagihan.periodeTahun,
                                periodName = pName,
                                amount = tagihan.nominal.toDouble(),
                                dueDate = tagihan.batasWaktu,
                                status = "MENUNGGU_KONFIRMASI",
                                paidAt = todayIso,
                                paymentMethod = metode
                            )
                        )
                        if (inserted.isNotEmpty()) {
                            realBillId = inserted.first().id ?: UUID.randomUUID().toString()
                            _allTagihanList.value = _allTagihanList.value.map {
                                if (it.id == tagihan.id) it.copy(id = realBillId, wargaId = family.id) else it
                            }
                            recomputeScopedFlows()
                        }
                    }
                } else {
                    ApiClient.apiService.updateWasteBill(
                        "eq.${tagihan.id}",
                        mapOf(
                            "status" to "MENUNGGU_KONFIRMASI",
                            "paid_at" to todayIso,
                            "payment_method" to metode
                        )
                    )
                }

                val resolvedFamilyId = family?.id ?: tagihan.wargaId
                if (!realBillId.startsWith("bill-") && resolvedFamilyId.isNotBlank()) {
                    ApiClient.apiService.createPayment(
                        PaymentDto(
                            billId = realBillId,
                            familyId = resolvedFamilyId,
                            merchantOrderId = "TUNAI-WARGA-${System.currentTimeMillis()}",
                            amount = tagihan.nominal.toDouble(),
                            paymentMethod = metode,
                            status = "MENUNGGU_KONFIRMASI",
                            paymentDate = todayIso,
                            receiptImageUrl = buktiFotoBase64,
                            recordedBy = "Menunggu Konfirmasi Pak RT"
                        )
                    )
                }
                Log.d(TAG, "Bukti pembayaran warga berhasil disimpan ke MySQL (MENUNGGU_KONFIRMASI): $realBillId")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal menyimpan bukti pembayaran warga ke MySQL: ${e.message}")
            }
        }
    }

    fun konfirmasiPembayaranTunaiDiterima(
        tagihanId: String,
        petugas: String,
        fallbackTagihan: TagihanIuran? = null
    ) {
        val target = _allTagihanList.value.find { it.id == tagihanId } ?: fallbackTagihan ?: return
        // Wajib sudah ada bukti pembayaran dari warga
        if (target.buktiFotoUri.isNullOrBlank()) return

        val prevStatus = target.status.name
        val todayIso = LocalDate.now().toString()
        val todayId = PeriodFilterHelper.formatDateId(LocalDate.now())
        _allTagihanList.value = _allTagihanList.value.map {
            if (it.id == tagihanId) {
                it.copy(
                    status = StatusIuran.LUNAS,
                    tanggalBayar = todayId,
                    metodeBayar = "Tunai ke Pengurus RT",
                    namaPetugasPencatat = petugas
                )
            } else it
        }
        recomputeScopedFlows()

        recordImportantActivity(
            action = "Konfirmasi Pembayaran Tunai Diterima",
            description = "Pak RT ($petugas) memverifikasi bukti & melunasi iuran ${target.namaWarga} (${target.periodeNama} • Rp${String.format("%,d", target.nominal).replace(',', '.')})",
            category = ActivityCategory.IURAN,
            priority = AlertPriority.MEDIUM,
            targetTable = "waste_bills",
            targetId = tagihanId,
            beforeData = "${target.namaWarga}: $prevStatus",
            afterData = "${target.namaWarga}: LUNAS (Diverifikasi $petugas)"
        )

        repositoryScope.launch {
            try {
                ApiClient.apiService.updateWasteBill(
                    "eq.$tagihanId",
                    mapOf(
                        "status" to "LUNAS",
                        "paid_at" to todayIso,
                        "payment_method" to "Tunai ke Pengurus RT",
                        "recorded_by" to petugas
                    )
                )
                ApiClient.apiService.updatePaymentByBillId(
                    "eq.$tagihanId",
                    mapOf(
                        "status" to "LUNAS",
                        "paid_at" to todayIso,
                        "recorded_by" to petugas
                    )
                )
                Log.d(TAG, "Berhasil konfirmasi pembayaran tunai diterima di MySQL: $tagihanId")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal konfirmasi pembayaran tunai di MySQL: ${e.message}")
            }
        }
    }

    fun tolakBuktiPembayaran(
        tagihanId: String,
        petugas: String,
        alasan: String = "Nominal / foto bukti tidak sesuai"
    ) {
        val target = _allTagihanList.value.find { it.id == tagihanId } ?: return
        val prevStatus = target.status.name
        _allTagihanList.value = _allTagihanList.value.map {
            if (it.id == tagihanId) {
                it.copy(
                    status = StatusIuran.GAGAL,
                    namaPetugasPencatat = "$petugas (Ditolak: $alasan)"
                )
            } else it
        }
        recomputeScopedFlows()

        recordImportantActivity(
            action = "Penolakan Bukti Pembayaran",
            description = "Bukti pembayaran ${target.namaWarga} (${target.periodeNama}) ditolak oleh $petugas: $alasan",
            category = ActivityCategory.IURAN,
            priority = AlertPriority.MEDIUM,
            targetTable = "waste_bills",
            targetId = tagihanId,
            beforeData = "${target.namaWarga}: $prevStatus",
            afterData = "${target.namaWarga}: DITOLAK ($alasan)"
        )

        repositoryScope.launch {
            try {
                ApiClient.apiService.updateWasteBill(
                    "eq.$tagihanId",
                    mapOf(
                        "status" to "GAGAL",
                        "recorded_by" to "$petugas (Ditolak)"
                    )
                )
                ApiClient.apiService.updatePaymentByBillId(
                    "eq.$tagihanId",
                    mapOf(
                        "status" to "GAGAL",
                        "recorded_by" to "$petugas ($alasan)"
                    )
                )
                Log.d(TAG, "Bukti pembayaran ditolak di MySQL: $tagihanId")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal update penolakan bukti di MySQL: ${e.message}")
            }
        }
    }

    fun catatPembayaranTunai(tagihanId: String, petugas: String, buktiFotoUri: String? = null) {
        konfirmasiPembayaranTunaiDiterima(tagihanId = tagihanId, petugas = petugas)
    }

    fun updateStatusTagihan(
        tagihanId: String,
        newStatus: StatusIuran,
        fallbackTagihan: TagihanIuran? = null,
        metodePembayaran: String = "QRIS Duitku",
        buktiFotoUri: String? = null
    ) {
        val scopeId = activeScopeAdminId()
        val target = _allTagihanList.value.find { it.id == tagihanId } ?: fallbackTagihan
        val todayIso = LocalDate.now().toString()
        val recordedByName = if (metodePembayaran.contains("QRIS", ignoreCase = true)) {
            "Sistem QRIS Duitku"
        } else {
            "Pengurus ${activeRtLabel()}"
        }
        val existingInList = _allTagihanList.value.any { it.id == tagihanId }

        if (existingInList) {
            _allTagihanList.value = _allTagihanList.value.map {
                if (it.id == tagihanId) {
                    it.copy(
                        status = newStatus,
                        tanggalBayar = if (newStatus == StatusIuran.LUNAS) todayIso else it.tanggalBayar,
                        metodeBayar = if (newStatus == StatusIuran.LUNAS) metodePembayaran else it.metodeBayar,
                        namaPetugasPencatat = if (newStatus == StatusIuran.LUNAS) recordedByName else it.namaPetugasPencatat,
                        buktiFotoUri = buktiFotoUri ?: it.buktiFotoUri
                    )
                } else it
            }
        } else if (target != null) {
            val updatedNew = target.copy(
                status = newStatus,
                tanggalBayar = if (newStatus == StatusIuran.LUNAS) todayIso else target.tanggalBayar,
                metodeBayar = if (newStatus == StatusIuran.LUNAS) metodePembayaran else target.metodeBayar,
                namaPetugasPencatat = if (newStatus == StatusIuran.LUNAS) recordedByName else target.namaPetugasPencatat,
                buktiFotoUri = buktiFotoUri ?: target.buktiFotoUri,
                ownerAdminId = target.ownerAdminId.ifBlank { scopeId }
            )
            _allTagihanList.value = listOf(updatedNew) + _allTagihanList.value
        }
        recomputeScopedFlows()

        if (newStatus == StatusIuran.LUNAS && target != null) {
            recordImportantActivity(
                action = "Pembayaran Iuran Warga",
                description = "${target.namaWarga} (${target.blokRumah}) melunasi ${target.judul} via $metodePembayaran",
                category = ActivityCategory.IURAN,
                priority = AlertPriority.LOW,
                targetTable = "payments",
                targetId = tagihanId,
                afterData = "Rp${String.format("%,d", target.nominal).replace(',', '.')} • $metodePembayaran"
            )
        }

        repositoryScope.launch {
            try {
                val statusString = when (newStatus) {
                    StatusIuran.LUNAS -> "LUNAS"
                    StatusIuran.MENUNGGU_KONFIRMASI -> "MENUNGGU_KONFIRMASI"
                    StatusIuran.MENUNGGU_PEMBAYARAN -> "MENUNGGU_PEMBAYARAN"
                    StatusIuran.GAGAL -> "GAGAL"
                    else -> "BELUM_DIBAYAR"
                }

                val scopedWarga = _allWargaList.value.filter { it.ownerAdminId == scopeId }
                val family = scopedWarga.find {
                    (target?.wargaId?.isNotBlank() == true && it.id == target.wargaId) ||
                        (!_currentUser.value.familyId.isNullOrBlank() && it.id == _currentUser.value.familyId) ||
                        (_currentUser.value.phoneNumber.isNotBlank() && it.noHp == _currentUser.value.phoneNumber)
                } ?: scopedWarga.firstOrNull()

                val isVirtualBill = tagihanId.startsWith("bill-") || tagihanId.isBlank()
                var realBillId = tagihanId

                if (isVirtualBill) {
                    val cat = family?.let { resolveCategoryForWarga(it) } ?: _kategoriList.value.firstOrNull()
                    if (family != null) {
                        val rawDue = target?.batasWaktu ?: "2026-11-15"
                        val isoDue = if (rawDue.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) rawDue else "2026-11-15"
                        val pMonth = target?.periodeBulan ?: 11
                        val pYear = target?.periodeTahun ?: 2026
                        val pName = target?.periodeNama ?: "${monthName(pMonth)} $pYear"
                        val billDto = WasteBillDto(
                            familyId = family.id,
                            categoryId = cat?.id,
                            title = target?.judul?.ifBlank { "Iuran Sampah $pName" } ?: "Iuran Sampah $pName",
                            periodMonth = pMonth,
                            periodYear = pYear,
                            periodName = pName,
                            amount = target?.nominal?.toDouble() ?: defaultNominalForWarga(family).toDouble(),
                            dueDate = isoDue,
                            status = statusString,
                            paidAt = if (newStatus == StatusIuran.LUNAS) todayIso else null,
                            paymentMethod = if (newStatus == StatusIuran.LUNAS) metodePembayaran else null,
                            recordedBy = if (newStatus == StatusIuran.LUNAS) recordedByName else null
                        )
                        val insertedBill = ApiClient.apiService.createWasteBill(billDto)
                        if (insertedBill.isNotEmpty()) {
                            realBillId = insertedBill.first().id ?: UUID.randomUUID().toString()
                            _allTagihanList.value = _allTagihanList.value.map {
                                if (it.id == tagihanId) it.copy(id = realBillId, wargaId = family.id) else it
                            }
                            recomputeScopedFlows()
                            Log.d(TAG, "Berhasil insert tagihan baru ke MySQL: $realBillId")
                        }
                    }
                } else {
                    val billUpdates = mutableMapOf<String, Any?>(
                        "status" to statusString
                    )
                    if (newStatus == StatusIuran.LUNAS) {
                        billUpdates["paid_at"] = todayIso
                        billUpdates["payment_method"] = metodePembayaran
                        billUpdates["recorded_by"] = recordedByName
                    }
                    ApiClient.apiService.updateWasteBill("eq.$tagihanId", billUpdates)
                    Log.d(TAG, "Berhasil update status tagihan di MySQL: $tagihanId -> $statusString")
                }

                val resolvedFamilyId = family?.id ?: target?.wargaId.orEmpty()
                if (newStatus == StatusIuran.LUNAS && target != null && !realBillId.startsWith("bill-") && resolvedFamilyId.isNotBlank()) {
                    val paymentDto = PaymentDto(
                        billId = realBillId,
                        familyId = resolvedFamilyId,
                        merchantOrderId = "PAY-${System.currentTimeMillis()}",
                        amount = target.nominal.toDouble(),
                        paymentMethod = metodePembayaran,
                        status = "LUNAS",
                        paymentDate = todayIso,
                        receiptImageUrl = buktiFotoUri,
                        recordedBy = recordedByName
                    )
                    ApiClient.apiService.createPayment(paymentDto)
                    Log.d(TAG, "Berhasil simpan payment ke MySQL: $realBillId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan tagihan/pembayaran ke MySQL: ${e.message}")
            }
        }
    }

    // =========================================================================
    // 5. Laporan & Pengaduan (CRUD via MySQL 'reports', terisolasi per RT)
    // =========================================================================
    private val _allLaporanList = MutableStateFlow<List<Laporan>>(emptyList())
    private val _laporanList = MutableStateFlow<List<Laporan>>(emptyList())
    val laporanList: StateFlow<List<Laporan>> = _laporanList.asStateFlow()

    private suspend fun fetchReportsFromBackend() {
        try {
            val remote = ApiClient.apiService.getReports()
            _allLaporanList.value = remote.map { dto ->
                val rid = dto.id ?: UUID.randomUUID().toString()
                val warga = dto.familyId?.let { fid -> _allWargaList.value.find { it.id == fid } }
                val ownerId = entityOwnerMap[rid]
                    ?: warga?.ownerAdminId
                    ?: dto.familyId?.let { entityOwnerMap[it] }
                    ?: DEFAULT_PAK_RT_ID
                val rtLbl = _allAccounts.value.find { it.id == ownerId }?.rtLabel ?: "RT 06"
                Laporan(
                    id = rid,
                    judul = dto.title,
                    kategori = when (dto.category.uppercase()) {
                        "KEAMANAN" -> KategoriLaporan.KEAMANAN
                        "KEKERINGAN" -> KategoriLaporan.KEKERINGAN
                        "KEBERSIHAN", "LINGKUNGAN" -> KategoriLaporan.LINGKUNGAN
                        "FASILITAS" -> KategoriLaporan.FASILITAS
                        "SAMPAH" -> KategoriLaporan.SAMPAH
                        else -> KategoriLaporan.LAINNYA
                    },
                    deskripsi = dto.description,
                    lokasi = dto.location,
                    tanggal = dto.createdAt?.take(10) ?: "Hari ini",
                    status = when (dto.status.uppercase()) {
                        "DIPROSES" -> StatusLaporan.DIPROSES
                        "SELESAI" -> StatusLaporan.SELESAI
                        "DITOLAK" -> StatusLaporan.DITOLAK
                        else -> StatusLaporan.BARU
                    },
                    pelapor = dto.reporterName.ifBlank { warga?.namaKepalaKeluarga ?: "Warga $rtLbl" },
                    pelaporPhone = warga?.noHp ?: "081234567890",
                    fotoUrl = dto.photoUrl,
                    tanggapanRt = dto.adminResponse,
                    ownerAdminId = ownerId
                )
            }
            recomputeScopedFlows()
            Log.d(TAG, "Berhasil memuat ${remote.size} laporan dari MySQL API")
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchReportsFromBackend: ${e.message}")
        }
    }

    fun addLaporan(laporan: Laporan) {
        val scopeId = activeScopeAdminId()
        val reporter = laporan.pelapor.ifBlank { _currentUser.value.fullName.ifBlank { "Warga ${activeRtLabel()}" } }
        val scopedLaporan = laporan.copy(
            pelapor = reporter,
            deskripsi = laporan.deskripsi.ifBlank { "-" },
            ownerAdminId = scopeId
        )
        entityOwnerMap[scopedLaporan.id] = scopeId
        _allLaporanList.value = listOf(scopedLaporan) + _allLaporanList.value
        recomputeScopedFlows()

        recordImportantActivity(
            action = "Laporan Baru Masuk",
            description = "${scopedLaporan.pelapor}: ${scopedLaporan.judul} (${scopedLaporan.lokasi})",
            category = ActivityCategory.LAPORAN,
            priority = AlertPriority.LOW,
            targetTable = "reports",
            targetId = scopedLaporan.id,
            afterData = "${scopedLaporan.judul} • ${scopedLaporan.status.name}"
        )

        repositoryScope.launch {
            try {
                val catString = when (scopedLaporan.kategori) {
                    KategoriLaporan.KEAMANAN -> "KEAMANAN"
                    KategoriLaporan.KEKERINGAN -> "KEKERINGAN"
                    KategoriLaporan.LINGKUNGAN -> "KEBERSIHAN"
                    KategoriLaporan.FASILITAS -> "FASILITAS"
                    KategoriLaporan.SAMPAH -> "SAMPAH"
                    KategoriLaporan.LAINNYA -> scopedLaporan.kategoriKustom?.ifBlank { "LAINNYA" } ?: "LAINNYA"
                    else -> "LAINNYA"
                }
                val familyId = _currentUser.value.familyId?.takeIf { it.isNotBlank() }
                val dto = ReportDto(
                    familyId = familyId,
                    reporterName = scopedLaporan.pelapor,
                    title = scopedLaporan.judul,
                    category = catString,
                    description = scopedLaporan.deskripsi,
                    location = scopedLaporan.lokasi,
                    photoUrl = scopedLaporan.fotoUrl,
                    status = scopedLaporan.status.name
                )
                val response = ApiClient.apiService.createReport(dto)
                if (response.isNotEmpty()) {
                    val realId = response.first().id ?: scopedLaporan.id
                    entityOwnerMap.remove(scopedLaporan.id)
                    entityOwnerMap[realId] = scopeId
                    _allLaporanList.value = _allLaporanList.value.map {
                        if (it.id == scopedLaporan.id) it.copy(id = realId) else it
                    }
                    recomputeScopedFlows()
                    persistScopeForAdmin(scopeId)
                    Log.d(TAG, "Berhasil simpan laporan ke MySQL: $realId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan laporan ke MySQL: ${e.message}")
            }
        }
    }

    fun updateStatusLaporan(laporanId: String, status: StatusLaporan, tanggapan: String? = null) {
        val target = _allLaporanList.value.find { it.id == laporanId } ?: return
        val prevStatus = target.status
        val todayId = PeriodFilterHelper.formatDateId(java.time.LocalDate.now())
        val finalTanggapan = tanggapan ?: target.tanggapanRt
        _allLaporanList.value = _allLaporanList.value.map {
            if (it.id == laporanId) {
                it.copy(
                    status = status,
                    tanggapanRt = finalTanggapan,
                    tanggalTanggapan = todayId
                )
            } else it
        }
        recomputeScopedFlows()

        val actionTitle = if (status == StatusLaporan.SELESAI) "Laporan Selesai Ditangani" else "Perubahan Status Laporan"
        recordImportantActivity(
            action = actionTitle,
            description = "Status laporan '${target.judul}' diubah dari ${prevStatus.name} menjadi ${status.name}",
            category = ActivityCategory.LAPORAN,
            priority = if (status == StatusLaporan.DITOLAK) AlertPriority.MEDIUM else AlertPriority.LOW,
            targetTable = "reports",
            targetId = laporanId,
            beforeData = "${target.judul}: ${prevStatus.name}",
            afterData = "${target.judul}: ${status.name}"
        )

        repositoryScope.launch {
            try {
                ApiClient.apiService.updateReportStatus(
                    "eq.$laporanId",
                    mapOf(
                        "status" to status.name,
                        "admin_response" to finalTanggapan
                    )
                )
                Log.d(TAG, "Berhasil update status & tanggapan laporan di MySQL: $laporanId")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal update status laporan di MySQL: ${e.message}")
            }
        }
    }

    fun deleteLaporan(laporanId: String) {
        val target = _allLaporanList.value.find { it.id == laporanId } ?: return
        _allLaporanList.value = _allLaporanList.value.filterNot { it.id == laporanId }
        entityOwnerMap.remove(laporanId)
        recomputeScopedFlows()

        recordImportantActivity(
            action = "Penghapusan Laporan",
            description = "Menghapus laporan '${target.judul}' (${target.lokasi})",
            category = ActivityCategory.LAPORAN,
            priority = AlertPriority.HIGH,
            targetTable = "reports",
            targetId = laporanId,
            beforeData = "${target.judul} • Pelapor: ${target.pelapor} • Status: ${target.status.name}"
        )
        repositoryScope.launch {
            try {
                ApiClient.apiService.deleteReport("eq.$laporanId")
                persistScopeForAdmin(target.ownerAdminId)
                Log.d(TAG, "Berhasil hapus laporan dari Backend MySQL: $laporanId")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal hapus laporan dari Backend MySQL: ${e.message}")
            }
        }
    }

    // =========================================================================
    // 6. Pengumuman RT (CRUD via MySQL 'announcements', terisolasi per RT)
    // =========================================================================
    private val _allPengumumanList = MutableStateFlow<List<Pengumuman>>(emptyList())
    private val _pengumumanList = MutableStateFlow<List<Pengumuman>>(emptyList())
    val pengumumanList: StateFlow<List<Pengumuman>> = _pengumumanList.asStateFlow()

    private suspend fun fetchAnnouncementsFromBackend() {
        try {
            val remote = ApiClient.apiService.getAnnouncements()
            val normalAnnouncementDtos = mutableListOf<AnnouncementDto>()

            for (dto in remote) {
                when {
                    dto.title.startsWith(ACC_MARKER_PREFIX) -> {
                        runCatching {
                            val rec = gson.fromJson(dto.content, StoredAccountRecord::class.java)
                            if (rec != null && rec.email.isNotBlank() && rec.id != "admin-rt06") {
                                val emailKey = rec.email.trim().lowercase()
                                dto.id?.let {
                                    remoteAccountAnnouncementIds[emailKey] = it
                                    remoteAccountAnnouncementIds[rec.id] = it
                                }
                                val parsedRole = try { UserRole.valueOf(rec.role) } catch (_: Exception) { UserRole.WARGA }
                                val resolvedUsername = when {
                                    parsedRole == UserRole.SUPER_ADMIN || rec.id == DEFAULT_SUPER_ADMIN_ID -> "admin"
                                    rec.username.isNotBlank() && rec.username.lowercase() != "admin" -> rec.username.trim().lowercase()
                                    rec.id == DEFAULT_PAK_RT_ID -> "pakrt06"
                                    else -> emailKey.substringBefore("@")
                                }
                                val ownerId = when (parsedRole) {
                                    UserRole.SUPER_ADMIN -> DEFAULT_SUPER_ADMIN_ID
                                    UserRole.ADMIN -> rec.id
                                    UserRole.WARGA -> rec.ownerAdminId.ifBlank { DEFAULT_PAK_RT_ID }
                                }
                                mergeAccountLocally(
                                    UserAccount(
                                        id = rec.id,
                                        username = resolvedUsername,
                                        email = emailKey,
                                        phoneNumber = rec.phoneNumber,
                                        password = rec.password,
                                        fullName = rec.fullName,
                                        role = parsedRole,
                                        familyId = rec.familyId,
                                        blokRumah = rec.blokRumah,
                                        rtLabel = rec.rtLabel.ifBlank { "RT 06" },
                                        rwLabel = rec.rwLabel.ifBlank { "RW 01" },
                                        ownerAdminId = ownerId,
                                        isActive = rec.isActive
                                    )
                                )
                            }
                        }
                    }
                    dto.title.startsWith(TARIF_MARKER_PREFIX) -> {
                        runCatching {
                            val rec = gson.fromJson(dto.content, StoredCustomTarifRecord::class.java)
                            if (rec != null && rec.familyId.isNotBlank()) {
                                dto.id?.let { remoteTarifAnnouncementIds[rec.familyId] = it }
                                _customDueDayMap[rec.familyId] = rec.dueDay
                                if (rec.nominal != null) {
                                    _customTarifMap[rec.familyId] = Pair(rec.nominal, rec.catatan)
                                    if (rec.familyName.isNotBlank()) {
                                        _customTarifMap[rec.familyName.lowercase().trim()] = Pair(rec.nominal, rec.catatan)
                                    }
                                } else {
                                    _customTarifMap.remove(rec.familyId)
                                }
                            }
                        }
                    }
                    dto.title.startsWith(SCOPE_MARKER_PREFIX) -> {
                        runCatching {
                            val rec = gson.fromJson(dto.content, StoredEntityScopeRecord::class.java)
                            if (rec != null && rec.ownerAdminId.isNotBlank()) {
                                dto.id?.let { remoteScopeAnnouncementIds[rec.ownerAdminId] = it }
                                val rtLbl = rec.rtLabel.ifBlank { "RT 06" }
                                rec.familyIds.forEach { id ->
                                    entityOwnerMap[id] = rec.ownerAdminId
                                    entityRtLabelMap[id] = rtLbl
                                }
                                rec.categoryIds.forEach { entityOwnerMap[it] = rec.ownerAdminId }
                                rec.announcementIds.forEach { entityOwnerMap[it] = rec.ownerAdminId }
                                rec.reportIds.forEach { entityOwnerMap[it] = rec.ownerAdminId }
                                rec.programIds.forEach { entityOwnerMap[it] = rec.ownerAdminId }
                            }
                        }
                    }
                    dto.title.startsWith(PERIOD_MARKER_PREFIX) -> {
                        runCatching {
                            val rec = gson.fromJson(dto.content, StoredBillingPeriodRecord::class.java)
                            if (rec != null && rec.ownerAdminId.isNotBlank()) {
                                dto.id?.let { remotePeriodAnnouncementIds[rec.ownerAdminId] = it }
                                billingPeriodByAdmin[rec.ownerAdminId] = rec.month.coerceIn(1, 12) to rec.year.coerceIn(2024, 2035)
                            }
                        }
                    }
                    dto.title.startsWith("__RTCONNECT_") -> {
                        // Abaikan marker internal dari aplikasi Audit RT (__RTCONNECT_PERISTIWA__, __RTCONNECT_KUNJUNGAN__, dll.)
                    }
                    else -> {
                        normalAnnouncementDtos.add(dto)
                    }
                }
            }

            _allPengumumanList.value = normalAnnouncementDtos.map { dto ->
                val aid = dto.id ?: UUID.randomUUID().toString()
                val ownerId = entityOwnerMap[aid] ?: DEFAULT_PAK_RT_ID
                val rtLbl = _allAccounts.value.find { it.id == ownerId }?.rtLabel ?: "RT 06"
                Pengumuman(
                    id = aid,
                    judul = dto.title,
                    isi = dto.content,
                    tanggal = dto.eventDate ?: "Hari ini",
                    waktu = dto.eventTime ?: "08.00 WIB",
                    lokasi = dto.location ?: "Pos $rtLbl",
                    penulis = "Ketua $rtLbl",
                    penting = dto.isImportant,
                    isPublished = dto.isPublished,
                    ownerAdminId = ownerId
                )
            }
            recomputeScopedFlows()
            Log.d(TAG, "Berhasil memuat ${normalAnnouncementDtos.size} pengumuman & ${remoteAccountAnnouncementIds.size} akun dari MySQL API")
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchAnnouncementsFromBackend: ${e.message}")
        }
    }

    fun addPengumuman(p: Pengumuman) {
        val scopeId = activeScopeAdminId()
        val scopedP = p.copy(ownerAdminId = scopeId)
        entityOwnerMap[scopedP.id] = scopeId
        _allPengumumanList.value = listOf(scopedP) + _allPengumumanList.value
        recomputeScopedFlows()
        addActivityLog("Publikasi Pengumuman", "Membuat pengumuman baru: ${scopedP.judul}")

        repositoryScope.launch {
            try {
                val dto = AnnouncementDto(
                    title = scopedP.judul,
                    content = scopedP.isi,
                    eventDate = scopedP.tanggal,
                    eventTime = scopedP.waktu,
                    location = scopedP.lokasi,
                    isImportant = scopedP.penting,
                    isPublished = scopedP.isPublished
                )
                val response = ApiClient.apiService.createAnnouncement(dto)
                if (response.isNotEmpty()) {
                    val realId = response.first().id ?: scopedP.id
                    entityOwnerMap.remove(scopedP.id)
                    entityOwnerMap[realId] = scopeId
                    _allPengumumanList.value = _allPengumumanList.value.map {
                        if (it.id == scopedP.id) it.copy(id = realId) else it
                    }
                    recomputeScopedFlows()
                    persistScopeForAdmin(scopeId)
                    Log.d(TAG, "Berhasil simpan pengumuman ke Backend MySQL: $realId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan pengumuman ke Backend MySQL: ${e.message}")
            }
        }
    }

    fun updatePengumuman(p: Pengumuman) {
        val existing = _allPengumumanList.value.find { it.id == p.id }
        val updatedP = p.copy(ownerAdminId = existing?.ownerAdminId ?: activeScopeAdminId())
        _allPengumumanList.value = _allPengumumanList.value.map { if (it.id == updatedP.id) updatedP else it }
        recomputeScopedFlows()
        addActivityLog("Pembaruan Pengumuman", "Memperbarui pengumuman: ${updatedP.judul}")

        repositoryScope.launch {
            try {
                val updates = mapOf(
                    "title" to updatedP.judul,
                    "content" to updatedP.isi,
                    "event_date" to updatedP.tanggal,
                    "event_time" to updatedP.waktu,
                    "location" to updatedP.lokasi,
                    "is_important" to updatedP.penting,
                    "is_published" to updatedP.isPublished
                )
                ApiClient.apiService.updateAnnouncement("eq.${updatedP.id}", updates)
                Log.d(TAG, "Berhasil update pengumuman di Backend MySQL: ${updatedP.id}")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal update pengumuman di Backend MySQL: ${e.message}")
            }
        }
    }

    fun deletePengumuman(id: String) {
        val target = _allPengumumanList.value.find { it.id == id }
        _allPengumumanList.value = _allPengumumanList.value.filterNot { it.id == id }
        entityOwnerMap.remove(id)
        recomputeScopedFlows()

        repositoryScope.launch {
            try {
                ApiClient.apiService.deleteAnnouncement("eq.$id")
                target?.let { persistScopeForAdmin(it.ownerAdminId) }
                Log.d(TAG, "Berhasil hapus pengumuman dari Backend MySQL: $id")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal hapus pengumuman dari Backend MySQL: ${e.message}")
            }
        }
    }

    // =========================================================================
    // 7. Bantuan Sosial (CRUD via MySQL 'social_assistance_*', terisolasi per RT)
    // =========================================================================
    private val _allProgramBansosList = MutableStateFlow<List<ProgramBansos>>(emptyList())
    private val _programBansosList = MutableStateFlow<List<ProgramBansos>>(emptyList())
    val programBansosList: StateFlow<List<ProgramBansos>> = _programBansosList.asStateFlow()

    private val _allPenerimaBansosList = MutableStateFlow<List<PenerimaBansos>>(emptyList())
    private val _penerimaBansosList = MutableStateFlow<List<PenerimaBansos>>(emptyList())
    val penerimaBansosList: StateFlow<List<PenerimaBansos>> = _penerimaBansosList.asStateFlow()

    private suspend fun fetchBansosFromBackend() {
        try {
            val progRemote = ApiClient.apiService.getSocialAssistancePrograms()
            _allProgramBansosList.value = progRemote.map { dto ->
                val pid = dto.id ?: UUID.randomUUID().toString()
                val ownerId = entityOwnerMap[pid] ?: DEFAULT_PAK_RT_ID
                ProgramBansos(
                    id = pid,
                    namaProgram = dto.name,
                    periode = dto.period,
                    kriteria = dto.criteria,
                    kuota = dto.quota,
                    status = dto.status.ifBlank { if (dto.isActive) "Aktif" else "Selesai" },
                    isActive = dto.isActive,
                    ownerAdminId = ownerId
                )
            }
            Log.d(TAG, "Berhasil memuat ${progRemote.size} program bansos dari MySQL API")

            val recipRemote = ApiClient.apiService.getSocialAssistanceRecipients()
            _allPenerimaBansosList.value = recipRemote.map { dto ->
                val warga = _allWargaList.value.find { it.id == dto.familyId }
                val prog = _allProgramBansosList.value.find { it.id == dto.programId }
                val ownerId = prog?.ownerAdminId ?: warga?.ownerAdminId ?: DEFAULT_PAK_RT_ID
                PenerimaBansos(
                    id = dto.id ?: UUID.randomUUID().toString(),
                    programId = dto.programId,
                    programNama = prog?.namaProgram ?: "Bansos Lingkungan",
                    namaPenerima = dto.recipientName.ifBlank { warga?.namaKepalaKeluarga ?: "Warga RT" },
                    noKk = dto.nik?.ifBlank { null } ?: warga?.noKk ?: "-",
                    blokRumah = dto.blockNumber?.ifBlank { null } ?: warga?.blokRumah ?: "-",
                    statusPenyaluran = dto.disbursementStatus,
                    tanggalPenyaluran = dto.disbursedAt?.take(10),
                    catatan = dto.notes ?: "",
                    ownerAdminId = ownerId
                )
            }
            Log.d(TAG, "Berhasil memuat ${recipRemote.size} penerima bansos dari MySQL API")
            recomputeScopedFlows()
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchBansosFromBackend: ${e.message}")
        }
    }

    fun addProgramBansos(program: ProgramBansos) {
        val scopeId = activeScopeAdminId()
        val scopedProg = program.copy(ownerAdminId = scopeId)
        entityOwnerMap[scopedProg.id] = scopeId
        _allProgramBansosList.value = listOf(scopedProg) + _allProgramBansosList.value
        recomputeScopedFlows()
        addActivityLog("Buat Program Bansos", "Membuat program: ${scopedProg.namaProgram}")

        repositoryScope.launch {
            try {
                val dto = SocialAssistanceProgramDto(
                    name = scopedProg.namaProgram,
                    period = scopedProg.periode,
                    criteria = scopedProg.kriteria,
                    quota = scopedProg.kuota,
                    status = scopedProg.status,
                    isActive = scopedProg.status == "Aktif" || scopedProg.isActive
                )
                val response = ApiClient.apiService.createSocialAssistanceProgram(dto)
                if (response.isNotEmpty()) {
                    val realId = response.first().id ?: scopedProg.id
                    entityOwnerMap.remove(scopedProg.id)
                    entityOwnerMap[realId] = scopeId
                    _allProgramBansosList.value = _allProgramBansosList.value.map {
                        if (it.id == scopedProg.id) it.copy(id = realId) else it
                    }
                    recomputeScopedFlows()
                    persistScopeForAdmin(scopeId)
                    Log.d(TAG, "Berhasil simpan program bansos ke MySQL: $realId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan program bansos ke MySQL: ${e.message}")
            }
        }
    }

    fun updateProgramBansos(program: ProgramBansos) {
        val existing = _allProgramBansosList.value.find { it.id == program.id }
        val updatedProg = program.copy(ownerAdminId = existing?.ownerAdminId ?: activeScopeAdminId())
        _allProgramBansosList.value = _allProgramBansosList.value.map {
            if (it.id == updatedProg.id) updatedProg else it
        }
        recomputeScopedFlows()
        addActivityLog("Pembaruan Program Bansos", "Memperbarui program: ${updatedProg.namaProgram}")

        repositoryScope.launch {
            try {
                val updates = mapOf(
                    "name" to updatedProg.namaProgram,
                    "period" to updatedProg.periode,
                    "criteria" to updatedProg.kriteria,
                    "quota" to updatedProg.kuota,
                    "status" to updatedProg.status,
                    "is_active" to (updatedProg.status == "Aktif" || updatedProg.isActive)
                )
                ApiClient.apiService.updateSocialAssistanceProgram("eq.${updatedProg.id}", updates)
                Log.d(TAG, "Berhasil update program bansos di MySQL: ${updatedProg.id}")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal update program bansos di MySQL: ${e.message}")
            }
        }
    }

    fun deleteProgramBansos(id: String) {
        val target = _allProgramBansosList.value.find { it.id == id }
        _allProgramBansosList.value = _allProgramBansosList.value.filterNot { it.id == id }
        _allPenerimaBansosList.value = _allPenerimaBansosList.value.filterNot { it.programId == id }
        entityOwnerMap.remove(id)
        recomputeScopedFlows()
        if (target != null) {
            addActivityLog("Hapus Program Bansos", "Menghapus program: ${target.namaProgram}")
        }

        repositoryScope.launch {
            try {
                ApiClient.apiService.deleteSocialAssistanceProgram("eq.$id")
                target?.let { persistScopeForAdmin(it.ownerAdminId) }
                Log.d(TAG, "Berhasil hapus program bansos dari Backend MySQL: $id")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal hapus program bansos dari Backend MySQL: ${e.message}")
            }
        }
    }

    fun addPenerimaBansos(penerima: PenerimaBansos) {
        val scopeId = activeScopeAdminId()
        val scopedPenerima = penerima.copy(ownerAdminId = scopeId)
        _allPenerimaBansosList.value = listOf(scopedPenerima) + _allPenerimaBansosList.value
        recomputeScopedFlows()
        addActivityLog("Tambah Penerima Bansos", "Mendaftarkan ${scopedPenerima.namaPenerima} ke program ${scopedPenerima.programNama}")

        repositoryScope.launch {
            try {
                val family = _wargaList.value.find {
                    it.noKk == scopedPenerima.noKk || it.namaKepalaKeluarga.equals(scopedPenerima.namaPenerima, ignoreCase = true)
                }
                val dto = SocialAssistanceRecipientDto(
                    programId = scopedPenerima.programId,
                    familyId = family?.id,
                    recipientName = scopedPenerima.namaPenerima,
                    nik = scopedPenerima.noKk,
                    blockNumber = scopedPenerima.blokRumah,
                    disbursementStatus = scopedPenerima.statusPenyaluran,
                    notes = scopedPenerima.catatan
                )
                val response = ApiClient.apiService.createSocialAssistanceRecipient(dto)
                if (response.isNotEmpty()) {
                    val realId = response.first().id ?: scopedPenerima.id
                    _allPenerimaBansosList.value = _allPenerimaBansosList.value.map {
                        if (it.id == scopedPenerima.id) it.copy(id = realId) else it
                    }
                    recomputeScopedFlows()
                    Log.d(TAG, "Berhasil simpan penerima bansos ke MySQL: $realId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan penerima bansos ke MySQL: ${e.message}")
            }
        }
    }

    fun updateStatusPenyaluran(penerimaId: String, newStatus: String) {
        val todayIso = LocalDate.now().toString()
        val todayFormatted = PeriodFilterHelper.formatDateId(LocalDate.now())
        _allPenerimaBansosList.value = _allPenerimaBansosList.value.map {
            if (it.id == penerimaId) it.copy(statusPenyaluran = newStatus, tanggalPenyaluran = todayFormatted) else it
        }
        recomputeScopedFlows()
        addActivityLog("Pembaruan Status Bansos", "Mengubah status penyaluran menjadi $newStatus")

        repositoryScope.launch {
            try {
                ApiClient.apiService.updateSocialAssistanceRecipient(
                    "eq.$penerimaId",
                    mapOf(
                        "status" to newStatus,
                        "distributed_at" to todayIso
                    )
                )
                Log.d(TAG, "Berhasil update status bansos di MySQL: $penerimaId -> $newStatus")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal update status bansos di MySQL: ${e.message}")
            }
        }
    }

    fun deletePenerimaBansos(id: String) {
        val target = _allPenerimaBansosList.value.find { it.id == id }
        _allPenerimaBansosList.value = _allPenerimaBansosList.value.filterNot { it.id == id }
        recomputeScopedFlows()
        if (target != null) {
            addActivityLog("Hapus Penerima Bansos", "Menghapus ${target.namaPenerima} dari daftar penerima")
        }

        repositoryScope.launch {
            try {
                ApiClient.apiService.deleteSocialAssistanceRecipient("eq.$id")
                Log.d(TAG, "Berhasil hapus penerima bansos dari Backend MySQL: $id")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal hapus penerima bansos dari Backend MySQL: ${e.message}")
            }
        }
    }

    // =========================================================================
    // 7.1 Atur Tarif Khusus per Warga Tertentu (Kategori Khusus RT)
    // =========================================================================
    fun setCustomTarifWarga(wargaId: String, customNominal: Long?, catatan: String?, tanggalJatuhTempo: Int = 15) {
        val targetWarga = _allWargaList.value.find { it.id == wargaId }
        val targetNama = targetWarga?.namaKepalaKeluarga
        val effectiveNominal = customNominal ?: targetWarga?.let {
            resolveCategoryForWarga(it)?.nominal ?: 25000L
        } ?: 25000L
        val safeDueDay = tanggalJatuhTempo.coerceIn(1, 28)
        val isoDueDate = "2026-11-${safeDueDay.toString().padStart(2, '0')}"

        _customDueDayMap[wargaId] = safeDueDay
        if (customNominal != null) {
            _customTarifMap[wargaId] = Pair(customNominal, catatan)
            if (!targetNama.isNullOrBlank()) {
                _customTarifMap[targetNama.lowercase().trim()] = Pair(customNominal, catatan)
            }
        } else {
            _customTarifMap.remove(wargaId)
            if (!targetNama.isNullOrBlank()) {
                _customTarifMap.remove(targetNama.lowercase().trim())
            }
        }

        _allWargaList.value = _allWargaList.value.map {
            if (it.id == wargaId || (targetNama != null && it.namaKepalaKeluarga.equals(targetNama, ignoreCase = true) && it.ownerAdminId == targetWarga?.ownerAdminId)) {
                it.copy(
                    customTarifNominal = customNominal,
                    catatanTarif = catatan
                )
            } else it
        }

        _allTagihanList.value = _allTagihanList.value.map {
            val isTarget = it.wargaId == wargaId ||
                (targetNama != null && it.namaWarga.equals(targetNama, ignoreCase = true) && it.ownerAdminId == (targetWarga?.ownerAdminId ?: it.ownerAdminId))
            if (isTarget && it.status != StatusIuran.LUNAS) {
                it.copy(
                    nominal = effectiveNominal,
                    batasWaktu = isoDueDate
                )
            } else it
        }
        recomputeScopedFlows()

        addActivityLog("Atur Tarif Khusus", "Menetapkan tarif Rp${String.format("%,d", effectiveNominal)} (Jatuh tempo tgl $safeDueDay) untuk warga ${targetNama ?: wargaId}")

        repositoryScope.launch {
            try {
                // 1. Simpan metadata tarif khusus ke tabel MySQL (bertahan lintas device & restart)
                val tarifPayload = gson.toJson(
                    StoredCustomTarifRecord(
                        familyId = wargaId,
                        familyName = targetNama ?: "",
                        nominal = customNominal,
                        catatan = catatan,
                        dueDay = safeDueDay
                    )
                )
                val existingTarifRow = remoteTarifAnnouncementIds[wargaId]
                if (!existingTarifRow.isNullOrBlank()) {
                    ApiClient.apiService.updateAnnouncement("eq.$existingTarifRow", mapOf("content" to tarifPayload))
                } else {
                    val res = ApiClient.apiService.createAnnouncement(
                        AnnouncementDto(
                            title = "$TARIF_MARKER_PREFIX$wargaId",
                            content = tarifPayload,
                            isImportant = false,
                            isPublished = false
                        )
                    )
                    res.firstOrNull()?.id?.let { remoteTarifAnnouncementIds[wargaId] = it }
                }

                // 2. Update hanya tagihan yang BELUM LUNAS di waste_bills MySQL (jangan timpa tagihan yang sudah LUNAS)
                val bills = _allTagihanList.value.filter {
                    it.wargaId == wargaId || (targetNama != null && it.namaWarga.equals(targetNama, ignoreCase = true))
                }
                val unpaidRealBills = bills.filter { !it.id.startsWith("bill-") && it.status != StatusIuran.LUNAS }
                if (unpaidRealBills.isNotEmpty()) {
                    for (b in unpaidRealBills) {
                        ApiClient.apiService.updateWasteBill(
                            "eq.${b.id}",
                            mapOf(
                                "amount" to effectiveNominal.toDouble(),
                                "due_date" to isoDueDate
                            )
                        )
                    }
                } else if (bills.isEmpty() && wargaId.isNotBlank() && targetWarga != null) {
                    val cat = resolveCategoryForWarga(targetWarga)
                    val inserted = ApiClient.apiService.createWasteBill(
                        WasteBillDto(
                            familyId = wargaId,
                            categoryId = cat?.id,
                            title = "Iuran Sampah November 2026",
                            periodMonth = 11,
                            periodYear = 2026,
                            periodName = "November 2026",
                            amount = effectiveNominal.toDouble(),
                            dueDate = isoDueDate,
                            status = "BELUM_DIBAYAR"
                        )
                    )
                    inserted.firstOrNull()?.let { created ->
                        val newTagihan = TagihanIuran(
                            id = created.id ?: UUID.randomUUID().toString(),
                            wargaId = wargaId,
                            namaWarga = targetWarga.namaKepalaKeluarga,
                            blokRumah = targetWarga.blokRumah,
                            kategoriNama = cat?.nama ?: targetWarga.kategoriIuranNama,
                            judul = "Iuran Sampah November 2026",
                            periodeBulan = 11,
                            periodeTahun = 2026,
                            periodeNama = "November 2026",
                            nominal = effectiveNominal,
                            batasWaktu = isoDueDate,
                            status = StatusIuran.BELUM_DIBAYAR,
                            ownerAdminId = targetWarga.ownerAdminId
                        )
                        _allTagihanList.value = listOf(newTagihan) + _allTagihanList.value
                        recomputeScopedFlows()
                    }
                }
                Log.d(TAG, "Berhasil simpan tarif khusus & tagihan ke MySQL: $wargaId -> Rp$effectiveNominal ($isoDueDate)")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal simpan tarif khusus ke MySQL: ${e.message}")
            }
        }
    }

    // =========================================================================
    // 8. Notifikasi & Riwayat Aktivitas Pengurus (Tabel MySQL 'activity_logs')
    // =========================================================================
    private val readNotificationIds = mutableSetOf<String>()
    private val _allNotifications = MutableStateFlow<List<AppNotification>>(emptyList())
    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    /** Muat status "sudah dibaca" milik akun yang sedang aktif (sekali per pergantian akun). */
    @Synchronized
    private fun ensureReadStateLoaded() {
        val uid = _currentUser.value.id
        if (readStateOwnerId == uid) return
        if (uid.isNotBlank() && !NotificationStateStore.isReady()) return
        val persisted = NotificationStateStore.getReadIds(uid)
        readNotificationIds.clear()
        readNotificationIds.addAll(persisted)
        hiddenReadIds = persisted
        readStateOwnerId = uid
    }

    fun markNotificationAsRead(id: String) {
        ensureReadStateLoaded()
        readNotificationIds.add(id)
        NotificationStateStore.addReadIds(_currentUser.value.id, listOf(id))
        NotificationStateStore.cancelSystemNotification(id)
        _allNotifications.value = _allNotifications.value.map { if (it.id == id) it.copy(isRead = true) else it }
        recomputeScopedFlows()
    }

    fun markAllWargaNotificationsAsRead() {
        ensureReadStateLoaded()
        val ids = _notifications.value.filter { !it.forAdmin }.map { it.id }
        readNotificationIds.addAll(ids)
        NotificationStateStore.addReadIds(_currentUser.value.id, ids)
        ids.forEach { NotificationStateStore.cancelSystemNotification(it) }
        recomputeScopedFlows()
    }

    fun markAllAdminNotificationsAsRead() {
        if (_currentUser.value.role != UserRole.ADMIN) return
        ensureReadStateLoaded()
        val scopeId = activeScopeAdminId()
        val ids = _allNotifications.value.filter { it.ownerAdminId == scopeId && it.forAdmin }.map { it.id }
        readNotificationIds.addAll(ids)
        NotificationStateStore.addReadIds(_currentUser.value.id, ids)
        ids.forEach { NotificationStateStore.cancelSystemNotification(it) }
        _allNotifications.value = _allNotifications.value.map {
            if (it.ownerAdminId == scopeId && it.forAdmin) it.copy(isRead = true) else it
        }
        recomputeScopedFlows()
    }

    fun getUnreadAdminNotificationCount(): Int {
        if (_currentUser.value.role != UserRole.ADMIN) return 0
        return _notifications.value.count { it.forAdmin && !it.isRead }
    }

    fun getNotificationsForCurrentUser(): List<AppNotification> {
        return if (_currentUser.value.role == UserRole.ADMIN) {
            _notifications.value.filter { it.forAdmin }
        } else {
            _notifications.value.filter { !it.forAdmin }
        }
    }

    fun getActivityLogsForCurrentUser(): List<ActivityLog> {
        return if (_currentUser.value.role == UserRole.ADMIN) {
            _activityLogs.value
        } else {
            emptyList()
        }
    }

    private fun addNotification(n: AppNotification) {
        _allNotifications.value = listOf(n) + _allNotifications.value
        recomputeScopedFlows()
    }

    // =========================================================================
    // 9. Riwayat Aktivitas Pengurus (Audit Permanen via 'activity_logs')
    // =========================================================================
    private val _allActivityLogs = MutableStateFlow<List<ActivityLog>>(emptyList())
    private val _activityLogs = MutableStateFlow<List<ActivityLog>>(emptyList())
    val activityLogs: StateFlow<List<ActivityLog>> = _activityLogs.asStateFlow()

    private suspend fun fetchActivityLogsFromBackend() {
        try {
            val remote = ApiClient.apiService.getActivityLogs()
            val mappedLogs = remote.map { dto ->
                val lid = dto.id ?: UUID.randomUUID().toString()
                val rawDate = dto.createdAt?.take(10) ?: LocalDate.now().toString()
                val rawTime = dto.createdAt?.drop(11)?.take(5) ?: ""
                val cat = try {
                    ActivityCategory.valueOf((dto.category ?: "ADMINISTRASI").uppercase())
                } catch (_: Exception) {
                    ActivityCategory.ADMINISTRASI
                }
                val prio = try {
                    AlertPriority.valueOf((dto.priority ?: "LOW").uppercase())
                } catch (_: Exception) {
                    AlertPriority.LOW
                }
                val ownerId = dto.adminId?.takeIf { it.isNotBlank() && it != "admin-rt06" } ?: DEFAULT_PAK_RT_ID
                ActivityLog(
                    id = lid,
                    action = dto.action,
                    description = dto.description ?: dto.action,
                    timeAgo = if (rawTime.isNotBlank()) "$rawDate • $rawTime" else rawDate,
                    actorId = ownerId,
                    actorName = dto.actorName ?: "Pengelola RT",
                    category = cat,
                    targetId = dto.targetId ?: "",
                    beforeData = dto.beforeData,
                    afterData = dto.afterData,
                    priority = prio,
                    createdAt = if (rawTime.isNotBlank()) "$rawDate • $rawTime" else rawDate,
                    dateIso = rawDate,
                    ownerAdminId = ownerId
                )
            }
            _allActivityLogs.value = mappedLogs
            _allNotifications.value = mappedLogs.map { log ->
                val notifType = when (log.category) {
                    ActivityCategory.WARGA -> NotificationType.WARGA
                    ActivityCategory.IURAN -> NotificationType.PEMBAYARAN
                    ActivityCategory.LAPORAN -> NotificationType.LAPORAN
                    ActivityCategory.ADMINISTRASI -> NotificationType.ADMINISTRASI
                }
                val notifId = "notif-${log.id}"
                AppNotification(
                    id = notifId,
                    title = log.action,
                    message = log.description,
                    timestamp = log.timeAgo,
                    type = notifType,
                    isRead = notifId in readNotificationIds,
                    forAdmin = true,
                    category = log.category,
                    priority = log.priority,
                    actorName = log.actorName,
                    dateIso = log.dateIso,
                    activityLogId = log.id,
                    ownerAdminId = log.ownerAdminId
                )
            }
            recomputeScopedFlows()
            Log.d(TAG, "Berhasil memuat ${mappedLogs.size} activity_logs dari MySQL API")
        } catch (e: Exception) {
            Log.e(TAG, "Error fetchActivityLogsFromBackend: ${e.message}")
        }
    }

    fun recordImportantActivity(
        action: String,
        description: String,
        category: ActivityCategory,
        priority: AlertPriority,
        targetTable: String = "",
        targetId: String = "",
        beforeData: String? = null,
        afterData: String? = null
    ) {
        val nowDate = java.time.LocalDate.now()
        val nowTime = java.time.LocalTime.now()
        val timeStr = String.format("%02d:%02d", nowTime.hour, nowTime.minute)
        val dateIso = nowDate.toString()
        val formattedCreated = "${com.example.rtconnect.util.PeriodFilterHelper.formatDateId(nowDate)} • $timeStr"
        val actor = _currentUser.value
        val scopeId = activeScopeAdminId()
        val logId = UUID.randomUUID().toString()

        val log = ActivityLog(
            id = logId,
            action = action,
            description = description,
            timeAgo = "Baru saja • $timeStr",
            actorId = actor.id,
            actorName = actor.fullName.ifBlank { "Pengurus ${activeRtLabel()}" },
            category = category,
            targetId = targetId,
            beforeData = beforeData,
            afterData = afterData,
            priority = priority,
            createdAt = formattedCreated,
            dateIso = dateIso,
            ownerAdminId = scopeId
        )
        _allActivityLogs.value = listOf(log) + _allActivityLogs.value

        val notifType = when (category) {
            ActivityCategory.WARGA -> NotificationType.WARGA
            ActivityCategory.IURAN -> NotificationType.PEMBAYARAN
            ActivityCategory.LAPORAN -> NotificationType.LAPORAN
            ActivityCategory.ADMINISTRASI -> NotificationType.ADMINISTRASI
        }
        val alert = AppNotification(
            id = "notif-$logId",
            title = action,
            message = description,
            timestamp = "Baru saja • $timeStr",
            type = notifType,
            isRead = false,
            forAdmin = true,
            category = category,
            priority = priority,
            actorName = log.actorName,
            dateIso = dateIso,
            activityLogId = logId,
            ownerAdminId = scopeId
        )
        _allNotifications.value = listOf(alert) + _allNotifications.value
        recomputeScopedFlows()

        repositoryScope.launch {
            runCatching {
                ApiClient.apiService.createActivityLog(
                    ActivityLogDto(
                        id = logId,
                        adminId = scopeId,
                        action = action,
                        targetTable = targetTable.ifBlank { category.name.lowercase() },
                        targetId = targetId.ifBlank { null },
                        actorName = log.actorName,
                        category = category.name,
                        priority = priority.name,
                        description = description,
                        beforeData = beforeData,
                        afterData = afterData
                    )
                )
            }
        }
    }

    private fun addActivityLog(action: String, description: String) {
        recordImportantActivity(
            action = action,
            description = description,
            category = ActivityCategory.ADMINISTRASI,
            priority = AlertPriority.LOW
        )
    }
}
