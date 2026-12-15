package com.example.rtconnect.util

import com.example.rtconnect.data.model.KategoriLaporan
import com.example.rtconnect.data.model.Laporan
import com.example.rtconnect.data.model.StatusIuran
import com.example.rtconnect.data.model.StatusLaporan
import com.example.rtconnect.data.model.TagihanIuran
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class StatistikPeriodMode(val label: String) {
    SEMUA("Semua"),
    HARIAN("Harian"),
    BULANAN("Bulanan"),
    TAHUNAN("Tahunan"),
    KUSTOM("Kustom")
}

data class StatistikFilterState(
    val mode: StatistikPeriodMode = StatistikPeriodMode.SEMUA,
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedMonth: Int = LocalDate.now().monthValue,
    val selectedYear: Int = LocalDate.now().year,
    val customStartDate: LocalDate = LocalDate.now().withDayOfMonth(1),
    val customEndDate: LocalDate = LocalDate.now()
) {
    companion object {
        fun defaultState(): StatistikFilterState = StatistikFilterState()
    }
}

data class ChartBarPoint(
    val label: String,
    val ratio: Float,
    val valueLabel: String,
    val count: Int
)

data class FilteredStatistikSummary(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val periodLabel: String,
    val totalTagihan: Int,
    val jumlahLunas: Int,
    val jumlahProses: Int,
    val jumlahBelumBayar: Int,
    val totalPemasukan: Long,
    val totalBelumTerbayarNominal: Long,
    val kepatuhanPersen: Int,
    val totalLaporan: Int,
    val laporanSelesai: Int,
    val laporanDiproses: Int,
    val laporanBaru: Int,
    val laporanDitolak: Int,
    val laporanPerKategori: List<Pair<String, Int>>,
    val chartPoints: List<ChartBarPoint>,
    val chartTitle: String,
    val chartSubtitle: String,
    val chartBadge: String
)

object PeriodFilterHelper {

    private val indonesianLocale = Locale("id", "ID")

    private val monthMap = mapOf(
        "jan" to 1, "januari" to 1,
        "feb" to 2, "februari" to 2,
        "mar" to 3, "maret" to 3,
        "apr" to 4, "april" to 4,
        "mei" to 5,
        "jun" to 6, "juni" to 6,
        "jul" to 7, "juli" to 7,
        "agu" to 8, "agustus" to 8, "agt" to 8,
        "sep" to 9, "september" to 9,
        "okt" to 10, "oktober" to 10,
        "nov" to 11, "november" to 11,
        "des" to 12, "desember" to 12
    )

    private val monthNamesFull = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    private val monthNamesShort = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    fun monthName(month: Int): String = monthNamesFull.getOrElse(month - 1) { "November" }

    fun monthShortName(month: Int): String = monthNamesShort.getOrElse(month - 1) { "Nov" }

    fun formatDateId(date: LocalDate): String {
        return "${date.dayOfMonth} ${monthShortName(date.monthValue)} ${date.year}"
    }

    fun formatDateFullId(date: LocalDate): String {
        return "${date.dayOfMonth} ${monthName(date.monthValue)} ${date.year}"
    }

    fun formatRupiah(amount: Long): String {
        return "Rp${String.format(indonesianLocale, "%,d", amount).replace(',', '.')}"
    }

    /**
     * Parses ISO ("2026-11-10", "2026-11-10T08:15:00Z") and Indonesian dates
     * ("10 Nov 2026", "15 November 2026", "11 Nov 2026 (Hari ini)", "Hari ini").
     */
    fun parseFlexibleDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
        if (cleaned.equals("Hari ini", ignoreCase = true)) {
            return LocalDate.now()
        }

        // 1. ISO date prefix yyyy-MM-dd
        if (cleaned.length >= 10 && cleaned[4] == '-' && cleaned[7] == '-') {
            runCatching {
                return LocalDate.parse(cleaned.substring(0, 10), DateTimeFormatter.ISO_LOCAL_DATE)
            }
        }

        // 2. Strip parenthetical suffix like " (Hari ini)"
        val base = cleaned.substringBefore("(").trim()
        val parts = base.split(Regex("\\s+"))
        if (parts.size >= 3) {
            val day = parts[0].toIntOrNull()
            val month = monthMap[parts[1].lowercase()]
            val year = parts[2].toIntOrNull()
            if (day != null && month != null && year != null) {
                runCatching {
                    return LocalDate.of(year, month, day)
                }
            }
        }

        return null
    }

    fun getInclusiveDateRange(filter: StatistikFilterState): Pair<LocalDate, LocalDate> {
        return when (filter.mode) {
            StatistikPeriodMode.SEMUA -> LocalDate.of(2020, 1, 1) to LocalDate.of(2035, 12, 31)
            StatistikPeriodMode.HARIAN -> filter.selectedDate to filter.selectedDate
            StatistikPeriodMode.BULANAN -> {
                val ym = YearMonth.of(filter.selectedYear, filter.selectedMonth)
                ym.atDay(1) to ym.atEndOfMonth()
            }
            StatistikPeriodMode.TAHUNAN -> {
                LocalDate.of(filter.selectedYear, 1, 1) to LocalDate.of(filter.selectedYear, 12, 31)
            }
            StatistikPeriodMode.KUSTOM -> {
                if (filter.customEndDate.isBefore(filter.customStartDate)) {
                    filter.customStartDate to filter.customStartDate
                } else {
                    filter.customStartDate to filter.customEndDate
                }
            }
        }
    }

    fun formatActivePeriodLabel(filter: StatistikFilterState): String {
        val (start, end) = getInclusiveDateRange(filter)
        return when (filter.mode) {
            StatistikPeriodMode.SEMUA -> "Semua Data Terkini"
            StatistikPeriodMode.HARIAN -> formatDateFullId(start)
            StatistikPeriodMode.BULANAN -> "${monthName(filter.selectedMonth)} ${filter.selectedYear} (1–${end.dayOfMonth})"
            StatistikPeriodMode.TAHUNAN -> "Tahun ${filter.selectedYear} (Jan–Des)"
            StatistikPeriodMode.KUSTOM -> "${formatDateId(start)} – ${formatDateId(end)}"
        }
    }

    private fun LocalDate.isInInclusiveRange(start: LocalDate, end: LocalDate): Boolean {
        return !this.isBefore(start) && !this.isAfter(end)
    }

    private fun resolveTagihanDate(tagihan: TagihanIuran): LocalDate {
        // Paid bills use payment date if available, otherwise due date, otherwise period 1st
        if (tagihan.status == StatusIuran.LUNAS) {
            parseFlexibleDate(tagihan.tanggalBayar)?.let { return it }
        }
        parseFlexibleDate(tagihan.batasWaktu)?.let { return it }
        return LocalDate.of(tagihan.periodeTahun, tagihan.periodeBulan.coerceIn(1, 12), 1)
    }

    fun computeFilteredStatistik(
        filter: StatistikFilterState,
        tagihanList: List<TagihanIuran>,
        laporanList: List<Laporan>
    ): FilteredStatistikSummary {
        val (startDate, endDate) = getInclusiveDateRange(filter)

        // Filter tagihan without double counting
        val filteredTagihan = tagihanList.filter { tagihan ->
            when (filter.mode) {
                StatistikPeriodMode.SEMUA -> true
                StatistikPeriodMode.BULANAN -> {
                    tagihan.periodeBulan == filter.selectedMonth && tagihan.periodeTahun == filter.selectedYear
                }
                StatistikPeriodMode.TAHUNAN -> {
                    tagihan.periodeTahun == filter.selectedYear
                }
                StatistikPeriodMode.HARIAN, StatistikPeriodMode.KUSTOM -> {
                    resolveTagihanDate(tagihan).isInInclusiveRange(startDate, endDate)
                }
            }
        }

        val lunasList = filteredTagihan.filter { it.status == StatusIuran.LUNAS }
        val prosesList = filteredTagihan.filter { it.status == StatusIuran.MENUNGGU_KONFIRMASI }
        val belumBayarList = filteredTagihan.filter { it.status != StatusIuran.LUNAS }
        val totalTagihan = filteredTagihan.size
        val jumlahLunas = lunasList.size
        val jumlahProses = prosesList.size
        val jumlahBelumBayar = belumBayarList.size
        val totalPemasukan = lunasList.sumOf { it.nominal }
        val totalBelumNominal = belumBayarList.sumOf { it.nominal }
        val kepatuhanPersen = if (totalTagihan > 0) (jumlahLunas * 100) / totalTagihan else 0

        // Filter laporan by tanggal within inclusive range
        val filteredLaporan = if (filter.mode == StatistikPeriodMode.SEMUA) {
            laporanList
        } else {
            laporanList.filter { laporan ->
                val tgl = parseFlexibleDate(laporan.tanggal)
                tgl != null && tgl.isInInclusiveRange(startDate, endDate)
            }
        }

        val laporanSelesai = filteredLaporan.count { it.status == StatusLaporan.SELESAI }
        val laporanDiproses = filteredLaporan.count { it.status == StatusLaporan.DIPROSES }
        val laporanBaru = filteredLaporan.count { it.status == StatusLaporan.BARU }
        val laporanDitolak = filteredLaporan.count { it.status == StatusLaporan.DITOLAK }

        val kategoriOrder = listOf(
            "Sampah" to KategoriLaporan.SAMPAH,
            "Keamanan" to KategoriLaporan.KEAMANAN,
            "Kekeringan" to KategoriLaporan.KEKERINGAN,
            "Lingkungan" to KategoriLaporan.LINGKUNGAN,
            "Fasilitas" to KategoriLaporan.FASILITAS,
            "Lainnya" to KategoriLaporan.LAINNYA
        )
        val laporanPerKategori = kategoriOrder.map { (label, kat) ->
            label to filteredLaporan.count { it.kategori == kat }
        }.filter { it.second > 0 || filteredLaporan.isEmpty() }.take(4)

        val (chartPoints, chartTitle, chartSubtitle, chartBadge) = buildChart(
            filter = filter,
            startDate = startDate,
            endDate = endDate,
            filteredTagihan = filteredTagihan,
            filteredLaporan = filteredLaporan,
            kepatuhanPersen = kepatuhanPersen
        )

        return FilteredStatistikSummary(
            startDate = startDate,
            endDate = endDate,
            periodLabel = formatActivePeriodLabel(filter),
            totalTagihan = totalTagihan,
            jumlahLunas = jumlahLunas,
            jumlahProses = jumlahProses,
            jumlahBelumBayar = jumlahBelumBayar,
            totalPemasukan = totalPemasukan,
            totalBelumTerbayarNominal = totalBelumNominal,
            kepatuhanPersen = kepatuhanPersen,
            totalLaporan = filteredLaporan.size,
            laporanSelesai = laporanSelesai,
            laporanDiproses = laporanDiproses,
            laporanBaru = laporanBaru,
            laporanDitolak = laporanDitolak,
            laporanPerKategori = laporanPerKategori,
            chartPoints = chartPoints,
            chartTitle = chartTitle,
            chartSubtitle = chartSubtitle,
            chartBadge = chartBadge
        )
    }

    private data class ChartMeta(
        val points: List<ChartBarPoint>,
        val title: String,
        val subtitle: String,
        val badge: String
    )

    private fun buildChart(
        filter: StatistikFilterState,
        startDate: LocalDate,
        endDate: LocalDate,
        filteredTagihan: List<TagihanIuran>,
        filteredLaporan: List<Laporan>,
        kepatuhanPersen: Int
    ): ChartMeta {
        return when (filter.mode) {
            StatistikPeriodMode.SEMUA -> {
                val lunas = filteredTagihan.count { it.status == StatusIuran.LUNAS }
                val proses = filteredTagihan.count { it.status == StatusIuran.MENUNGGU_KONFIRMASI }
                val belum = filteredTagihan.count { it.status != StatusIuran.LUNAS && it.status != StatusIuran.MENUNGGU_KONFIRMASI }
                val lap = filteredLaporan.size
                val maxCount = maxOf(lunas, proses, belum, lap, 1)
                val points = if (filteredTagihan.isEmpty() && filteredLaporan.isEmpty()) {
                    emptyList()
                } else {
                    listOf(
                        ChartBarPoint("Lunas", lunas.toFloat() / maxCount, "$lunas", lunas),
                        ChartBarPoint("Proses", proses.toFloat() / maxCount, "$proses", proses),
                        ChartBarPoint("Belum", belum.toFloat() / maxCount, "$belum", belum),
                        ChartBarPoint("Laporan", lap.toFloat() / maxCount, "$lap", lap)
                    )
                }
                ChartMeta(
                    points = points,
                    title = "Ringkasan Seluruh Data RT",
                    subtitle = "Perbandingan status tagihan iuran & laporan warga di database",
                    badge = "Kepatuhan $kepatuhanPersen%"
                )
            }

            StatistikPeriodMode.HARIAN -> {
                val lunas = filteredTagihan.count { it.status == StatusIuran.LUNAS }
                val belum = filteredTagihan.count { it.status != StatusIuran.LUNAS }
                val lap = filteredLaporan.size
                val maxCount = maxOf(lunas, belum, lap, 1)
                val points = if (filteredTagihan.isEmpty() && filteredLaporan.isEmpty()) {
                    emptyList()
                } else {
                    listOf(
                        ChartBarPoint("Lunas", lunas.toFloat() / maxCount, "$lunas", lunas),
                        ChartBarPoint("Belum", belum.toFloat() / maxCount, "$belum", belum),
                        ChartBarPoint("Laporan", lap.toFloat() / maxCount, "$lap", lap)
                    )
                }
                ChartMeta(
                    points = points,
                    title = "Aktivitas Harian (${formatDateId(startDate)})",
                    subtitle = "Ringkasan iuran & laporan pada tanggal terpilih",
                    badge = "${filteredTagihan.size + filteredLaporan.size} Data"
                )
            }

            StatistikPeriodMode.BULANAN -> {
                val ym = YearMonth.of(filter.selectedYear, filter.selectedMonth)
                val lastDay = ym.lengthOfMonth()
                val buckets = listOf(
                    1..7 to "1-7",
                    8..14 to "8-14",
                    15..21 to "15-21",
                    22..lastDay to "22-$lastDay"
                )
                val points = if (filteredTagihan.isEmpty() && filteredLaporan.isEmpty()) {
                    emptyList()
                } else {
                    val rawCounts = buckets.map { (range, label) ->
                        val billsInBucket = filteredTagihan.filter {
                            resolveTagihanDate(it).dayOfMonth in range
                        }
                        val paidInBucket = billsInBucket.count { it.status == StatusIuran.LUNAS }
                        val ratio = if (billsInBucket.isNotEmpty()) {
                            paidInBucket.toFloat() / billsInBucket.size.toFloat()
                        } else 0f
                        Triple(label, ratio, billsInBucket.size)
                    }
                    rawCounts.map { (label, ratio, cnt) ->
                        ChartBarPoint(
                            label = label,
                            ratio = ratio,
                            valueLabel = if (cnt > 0) "${(ratio * 100).toInt()}%" else "0%",
                            count = cnt
                        )
                    }
                }
                ChartMeta(
                    points = points,
                    title = "Perkembangan Bulanan (${monthName(filter.selectedMonth)} ${filter.selectedYear})",
                    subtitle = "Persentase kepatuhan iuran per pekan ($lastDay hari)",
                    badge = "Kepatuhan $kepatuhanPersen%"
                )
            }

            StatistikPeriodMode.TAHUNAN -> {
                val hasAny = filteredTagihan.isNotEmpty()
                val points = if (!hasAny) {
                    emptyList()
                } else {
                    (1..12).map { m ->
                        val monthBills = filteredTagihan.filter { it.periodeBulan == m }
                        val paid = monthBills.count { it.status == StatusIuran.LUNAS }
                        val ratio = if (monthBills.isNotEmpty()) paid.toFloat() / monthBills.size else 0f
                        ChartBarPoint(
                            label = monthShortName(m),
                            ratio = ratio,
                            valueLabel = if (monthBills.isNotEmpty()) "${(ratio * 100).toInt()}%" else "-",
                            count = monthBills.size
                        )
                    }
                }
                ChartMeta(
                    points = points,
                    title = "Tren Tahunan ${filter.selectedYear} (Jan–Des)",
                    subtitle = "Perbandingan kepatuhan pembayaran iuran antarbulan",
                    badge = "Rata-rata $kepatuhanPersen%"
                )
            }

            StatistikPeriodMode.KUSTOM -> {
                val days = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1
                val points = if (filteredTagihan.isEmpty() && filteredLaporan.isEmpty()) {
                    emptyList()
                } else if (days <= 7) {
                    (0 until days).map { offset ->
                        val d = startDate.plusDays(offset.toLong())
                        val dayBills = filteredTagihan.filter { resolveTagihanDate(it) == d }
                        val paid = dayBills.count { it.status == StatusIuran.LUNAS }
                        val ratio = if (dayBills.isNotEmpty()) paid.toFloat() / dayBills.size else 0f
                        ChartBarPoint(
                            label = "${d.dayOfMonth}/${d.monthValue}",
                            ratio = ratio,
                            valueLabel = if (dayBills.isNotEmpty()) "${(ratio * 100).toInt()}%" else "0%",
                            count = dayBills.size
                        )
                    }
                } else {
                    // Divide range into 4 equal buckets
                    val bucketSize = maxOf(1, (days + 3) / 4)
                    (0 until 4).mapNotNull { idx ->
                        val bStart = startDate.plusDays((idx * bucketSize).toLong())
                        if (bStart.isAfter(endDate)) return@mapNotNull null
                        val bEndCandidate = bStart.plusDays((bucketSize - 1).toLong())
                        val bEnd = if (bEndCandidate.isAfter(endDate)) endDate else bEndCandidate
                        val bills = filteredTagihan.filter {
                            resolveTagihanDate(it).isInInclusiveRange(bStart, bEnd)
                        }
                        val paid = bills.count { it.status == StatusIuran.LUNAS }
                        val ratio = if (bills.isNotEmpty()) paid.toFloat() / bills.size else 0f
                        ChartBarPoint(
                            label = "${bStart.dayOfMonth}-${bEnd.dayOfMonth}/${bEnd.monthValue}",
                            ratio = ratio,
                            valueLabel = if (bills.isNotEmpty()) "${(ratio * 100).toInt()}%" else "0%",
                            count = bills.size
                        )
                    }
                }
                ChartMeta(
                    points = points,
                    title = "Grafik Rentang Kustom",
                    subtitle = "${formatDateId(startDate)} – ${formatDateId(endDate)}",
                    badge = "Kepatuhan $kepatuhanPersen%"
                )
            }
        }
    }

    fun getAdaptiveGreeting(hour: Int = java.time.LocalTime.now().hour): String = when (hour) {
        in 4..5 -> "Selamat Subuh"
        in 6..11 -> "Selamat Pagi"
        in 12..14 -> "Selamat Siang"
        in 15..17 -> "Selamat Sore"
        else -> "Selamat Malam"
    }
}
