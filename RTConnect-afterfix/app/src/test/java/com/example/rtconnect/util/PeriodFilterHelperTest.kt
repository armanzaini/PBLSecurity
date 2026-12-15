package com.example.rtconnect.util

import com.example.rtconnect.data.model.KategoriLaporan
import com.example.rtconnect.data.model.Laporan
import com.example.rtconnect.data.model.StatusIuran
import com.example.rtconnect.data.model.StatusLaporan
import com.example.rtconnect.data.model.TagihanIuran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodFilterHelperTest {

    private val sampleTagihan = listOf(
        TagihanIuran(
            id = "t1",
            judul = "Iuran Nov",
            periodeBulan = 11,
            periodeTahun = 2026,
            periodeNama = "November 2026",
            nominal = 25000,
            batasWaktu = "15 Nov 2026",
            status = StatusIuran.LUNAS,
            tanggalBayar = "05 Nov 2026"
        ),
        TagihanIuran(
            id = "t2",
            judul = "Iuran Nov",
            periodeBulan = 11,
            periodeTahun = 2026,
            periodeNama = "November 2026",
            nominal = 25000,
            batasWaktu = "15 Nov 2026",
            status = StatusIuran.BELUM_DIBAYAR
        ),
        TagihanIuran(
            id = "t3",
            judul = "Iuran Okt",
            periodeBulan = 10,
            periodeTahun = 2026,
            periodeNama = "Oktober 2026",
            nominal = 20000,
            batasWaktu = "15 Okt 2026",
            status = StatusIuran.LUNAS,
            tanggalBayar = "10 Okt 2026"
        )
    )

    private val sampleLaporan = listOf(
        Laporan("l1", "Lampu Mati", KategoriLaporan.KEAMANAN, "Gelap", "Blok B", "05 Nov 2026", StatusLaporan.SELESAI, "Budi"),
        Laporan("l2", "Saluran Air", KategoriLaporan.LINGKUNGAN, "Mampet", "Blok C", "2026-11-20", StatusLaporan.DIPROSES, "Joko"),
        Laporan("l3", "Sampah", KategoriLaporan.SAMPAH, "Menumpuk", "Blok A", "10 Okt 2026", StatusLaporan.BARU, "Siti")
    )

    @Test
    fun parseFlexibleDate_handlesIsoAndIndonesian() {
        assertEquals(LocalDate.of(2026, 11, 10), PeriodFilterHelper.parseFlexibleDate("2026-11-10T08:15:00Z"))
        assertEquals(LocalDate.of(2026, 11, 5), PeriodFilterHelper.parseFlexibleDate("05 Nov 2026"))
        assertEquals(LocalDate.of(2026, 11, 15), PeriodFilterHelper.parseFlexibleDate("15 November 2026"))
        assertEquals(LocalDate.of(2026, 11, 11), PeriodFilterHelper.parseFlexibleDate("11 Nov 2026 (Hari ini)"))
    }

    @Test
    fun filterHarian_filtersExactDateInclusive() {
        val filter = StatistikFilterState(
            mode = StatistikPeriodMode.HARIAN,
            selectedDate = LocalDate.of(2026, 11, 5)
        )
        val result = PeriodFilterHelper.computeFilteredStatistik(filter, sampleTagihan, sampleLaporan)
        assertEquals(1, result.totalTagihan)
        assertEquals(1, result.jumlahLunas)
        assertEquals(25000L, result.totalPemasukan)
        assertEquals(1, result.totalLaporan)
        assertEquals(1, result.laporanSelesai)
    }

    @Test
    fun filterBulanan_filtersMonthAndYear() {
        val filter = StatistikFilterState(
            mode = StatistikPeriodMode.BULANAN,
            selectedMonth = 11,
            selectedYear = 2026
        )
        val result = PeriodFilterHelper.computeFilteredStatistik(filter, sampleTagihan, sampleLaporan)
        assertEquals(2, result.totalTagihan)
        assertEquals(1, result.jumlahLunas)
        assertEquals(1, result.jumlahBelumBayar)
        assertEquals(50, result.kepatuhanPersen)
        assertEquals(2, result.totalLaporan)
        assertEquals(4, result.chartPoints.size)
    }

    @Test
    fun filterTahunan_returns12Months() {
        val filter = StatistikFilterState(
            mode = StatistikPeriodMode.TAHUNAN,
            selectedYear = 2026
        )
        val result = PeriodFilterHelper.computeFilteredStatistik(filter, sampleTagihan, sampleLaporan)
        assertEquals(3, result.totalTagihan)
        assertEquals(2, result.jumlahLunas)
        assertEquals(45000L, result.totalPemasukan)
        assertEquals(3, result.totalLaporan)
        assertEquals(12, result.chartPoints.size)
    }

    @Test
    fun filterKustom_inclusiveBoundariesAndEmptyRange() {
        val filter = StatistikFilterState(
            mode = StatistikPeriodMode.KUSTOM,
            customStartDate = LocalDate.of(2026, 11, 5),
            customEndDate = LocalDate.of(2026, 11, 20)
        )
        val result = PeriodFilterHelper.computeFilteredStatistik(filter, sampleTagihan, sampleLaporan)
        assertEquals(2, result.totalTagihan)
        assertEquals(2, result.totalLaporan)

        val emptyFilter = StatistikFilterState(
            mode = StatistikPeriodMode.KUSTOM,
            customStartDate = LocalDate.of(2025, 1, 1),
            customEndDate = LocalDate.of(2025, 1, 10)
        )
        val emptyResult = PeriodFilterHelper.computeFilteredStatistik(emptyFilter, sampleTagihan, sampleLaporan)
        assertEquals(0, emptyResult.totalTagihan)
        assertEquals(0, emptyResult.totalLaporan)
        assertTrue(emptyResult.chartPoints.isEmpty())
    }
}
