package com.example.rtconnect.util

import com.example.rtconnect.data.model.ActivityCategory
import com.example.rtconnect.data.model.AlertPriority
import com.example.rtconnect.data.model.KategoriIuran
import com.example.rtconnect.data.model.KategoriLaporan
import com.example.rtconnect.data.model.Laporan
import com.example.rtconnect.data.model.StatusIuran
import com.example.rtconnect.data.model.StatusLaporan
import com.example.rtconnect.data.model.UserRole
import com.example.rtconnect.data.model.Warga
import com.example.rtconnect.data.repository.AppRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

class ImportantActivityAlertTest {

    @Before
    fun setup() {
        AppRepository.switchUserRole(UserRole.ADMIN)
    }

    @Test
    fun addUpdateDeleteWarga_recordsAlertsAndLogs() {
        val id = "test-warga-${UUID.randomUUID()}"
        val warga = Warga(
            id = id,
            noKk = "3273010101999999",
            namaKepalaKeluarga = "Test Warga Baru",
            blokRumah = "Blok Z No. 99",
            noHp = "081200009999",
            jumlahAnggota = 3
        )

        // 1. Add warga -> LOW alert
        AppRepository.addWarga(warga)
        val addLog = AppRepository.activityLogs.value.firstOrNull { it.targetId == id && it.action == "Penambahan Data Warga" }
        assertNotNull(addLog)
        assertEquals(AlertPriority.LOW, addLog?.priority)
        assertEquals(ActivityCategory.WARGA, addLog?.category)

        // 2. Update warga head of family -> MEDIUM alert with before/after
        AppRepository.updateWarga(warga.copy(namaKepalaKeluarga = "Test Warga Diubah"))
        val updateLog = AppRepository.activityLogs.value.firstOrNull { it.targetId == id && it.priority == AlertPriority.MEDIUM }
        assertNotNull(updateLog)
        assertTrue(updateLog?.beforeData?.contains("Test Warga Baru") == true)
        assertTrue(updateLog?.afterData?.contains("Test Warga Diubah") == true)

        // 3. Delete warga -> HIGH alert with snapshot
        AppRepository.deleteWarga(id)
        val deleteLog = AppRepository.activityLogs.value.firstOrNull { it.targetId == id && it.priority == AlertPriority.HIGH }
        assertNotNull(deleteLog)
        assertEquals("Penghapusan Data Warga", deleteLog?.action)
        assertTrue(deleteLog?.beforeData?.contains("Test Warga Diubah") == true)
    }

    @Test
    fun updateKategoriNominal_recordsBeforeAndAfter() {
        val existing = AppRepository.kategoriList.value.first()
        val oldNominal = existing.nominal
        val newNominal = oldNominal + 5000L

        AppRepository.updateKategori(existing.copy(nominal = newNominal))
        val log = AppRepository.activityLogs.value.firstOrNull {
            it.targetId == existing.id && it.action == "Perubahan Nominal Iuran"
        }
        assertNotNull(log)
        assertEquals(AlertPriority.MEDIUM, log?.priority)
        assertNotNull(log?.beforeData)
        assertNotNull(log?.afterData)

        // Restore original nominal
        AppRepository.updateKategori(existing.copy(nominal = oldNominal))
    }

    @Test
    fun catatPembayaranTunai_recordsMediumAlert() {
        val tagihan = AppRepository.tagihanList.value.first()
        AppRepository.catatPembayaranTunai(tagihan.id, "Bendahara Test")
        val log = AppRepository.activityLogs.value.firstOrNull {
            it.targetId == tagihan.id && it.action == "Perubahan Status Pembayaran Manual"
        }
        assertNotNull(log)
        assertEquals(AlertPriority.MEDIUM, log?.priority)
        assertEquals(ActivityCategory.IURAN, log?.category)
    }

    @Test
    fun addLaporan_createsAdminNotification() {
        val lapId = "test-lap-${UUID.randomUUID()}"
        val laporan = Laporan(
            id = lapId,
            judul = "Test Lampu Mati",
            kategori = KategoriLaporan.KEAMANAN,
            deskripsi = "Lampu padam",
            lokasi = "Blok Z",
            tanggal = "Hari ini",
            status = StatusLaporan.BARU,
            pelapor = "Warga Test"
        )
        AppRepository.addLaporan(laporan)
        val notif = AppRepository.notifications.value.firstOrNull { it.title == "Laporan Baru Masuk" && it.message.contains("Test Lampu Mati") }
        assertNotNull(notif)
        assertTrue(notif?.forAdmin == true)
        assertFalse(notif?.isRead == true)
    }

    @Test
    fun markReadAndUnreadCount_behavesAccuratelyWithoutDeletingLogs() {
        val logsCountBefore = AppRepository.activityLogs.value.size
        AppRepository.markAllAdminNotificationsAsRead()
        assertEquals(0, AppRepository.getUnreadAdminNotificationCount())

        // Aksi admin sendiri (mis. tambah warga) TIDAK menambah notifikasi admin (hanya masuk riwayat aktivitas)
        AppRepository.addWarga(Warga(id = "test-unread-${UUID.randomUUID()}", namaKepalaKeluarga = "Unread Test", blokRumah = "Blok U"))
        assertEquals(0, AppRepository.getUnreadAdminNotificationCount())

        // Laporan yang masuk dari warga menambah unread count sebanyak 1
        AppRepository.addLaporan(
            Laporan(
                id = "test-lap-${UUID.randomUUID()}",
                judul = "Test Unread",
                kategori = KategoriLaporan.KEAMANAN,
                deskripsi = "Uji notifikasi",
                lokasi = "Blok U",
                tanggal = "Hari ini",
                status = StatusLaporan.BARU,
                pelapor = "Warga Test"
            )
        )
        assertEquals(1, AppRepository.getUnreadAdminNotificationCount())

        val newest = AppRepository.notifications.value.first { it.forAdmin && !it.isRead }
        AppRepository.markNotificationAsRead(newest.id)
        assertEquals(0, AppRepository.getUnreadAdminNotificationCount())

        // Permanent activity log is preserved
        assertTrue(AppRepository.activityLogs.value.size > logsCountBefore)
    }

    @Test
    fun roleBasedAccess_restrictsWargaFromAdminAlertsAndLogs() {
        AppRepository.switchUserRole(UserRole.WARGA)
        assertTrue(AppRepository.getActivityLogsForCurrentUser().isEmpty())
        assertTrue(AppRepository.getNotificationsForCurrentUser().none { it.forAdmin })
        assertEquals(0, AppRepository.getUnreadAdminNotificationCount())

        AppRepository.switchUserRole(UserRole.ADMIN)
        assertTrue(AppRepository.getActivityLogsForCurrentUser().isNotEmpty())
    }

    @Test
    fun failedOrNonExistentAction_doesNotCreateFakeLog() {
        val beforeCount = AppRepository.activityLogs.value.size
        AppRepository.deleteWarga("non-existent-id-999999")
        AppRepository.deleteLaporan("non-existent-laporan-999999")
        assertEquals(beforeCount, AppRepository.activityLogs.value.size)
    }
}
