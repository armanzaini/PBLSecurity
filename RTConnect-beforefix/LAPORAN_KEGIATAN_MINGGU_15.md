# LAPORAN KEGIATAN MINGGUAN (SHORT REPORT)
**Minggu ke:** 15  
**Tanggal:** 2 Desember 2026  
**Proyek:** RTConnect (Sistem Layanan Lingkungan & Warga RT Terpadu)

---

### **Nama Kegiatan:**
Pembaruan Ikon & Animasi Pembuka Aplikasi (Splash Screen Video), Penyempurnaan UI/UX Menyeluruh & Konsistensi Dashboard Summary Cards, Perbaikan Placeholder Form Login, Implementasi Filter Periode Statistik & Grafik Dinamis, serta Implementasi Sistem Important Activity Alert & Activity Log Terintegrasi Supabase.

---

### **Penjelasan Kegiatan:**
Pada minggu ke-15 ini dilakukan penyempurnaan identitas visual, peningkatan pengalaman pengguna (UI/UX) di seluruh aplikasi Android RTConnect berbasis Jetpack Compose, serta penambahan dua fitur utama pada sisi administrasi, yaitu Filter Periode Statistik dan Sistem *Important Activity Alert* & *Activity Log*. Kegiatan diawali dengan penggantian ikon *launcher* aplikasi (`ic_launcher`, `ic_launcher_round`, dan adaptive icon `#0A2A37`) serta penerapan animasi pembuka aplikasi berbasis video (`splash_animation.mp4`) pada `SplashScreen` menggunakan `TextureView` dan `MediaPlayer` agar transisi pembukaan aplikasi terasa halus dan menyatu dengan tema sistem.

Selanjutnya dilakukan penyempurnaan UI/UX secara menyeluruh pada komponen bersama, halaman intro & login, halaman warga, dan halaman admin dengan tetap mempertahankan 100% fitur dan alur yang sudah berjalan. Ukuran seluruh *Dashboard Summary Cards* (`StatCard` dan `QuickActionCard`) diseragamkan dengan struktur tiga slot tetap (judul & badge, angka utama, serta deskripsi) agar tampil simetris pada berbagai ukuran layar. Pada halaman Login, teks *placeholder* kolom nomor ponsel/email dan kata sandi disesuaikan agar selalu tampil dalam satu baris yang sejajar dengan ikon tanpa terpotong.

Pada modul analitik dan dashboard pengurus, diimplementasikan sistem filter periode statistik dan grafik dinamis (`PeriodFilterControl` dan `DynamicPeriodBarChart`) yang mendukung empat mode: **Harian**, **Bulanan**, **Tahunan**, dan **Kustom** (rentang tanggal dengan validasi dan tombol Terapkan/Reset). Kontrol filter tersebut disematkan secara minimalis langsung di dalam card Grafik dan card Ringkasan (Iuran Terkumpul) pada Dashboard Admin maupun pada halaman Statistik Lingkungan, serta terhubung langsung dengan data asli tagihan, pembayaran, dan laporan dari `AppRepository` dan Supabase.

Terakhir, dikembangkan sistem **Important Activity Alert & Activity Log** untuk meningkatkan transparansi pengelolaan data RT. Setiap aktivitas administratif penting (penambahan/perubahan/penghapusan data warga, perubahan nominal iuran, pencatatan pembayaran tunai, hingga penanganan laporan) dicatat secara otomatis ke dalam riwayat audit permanen (`ActivityLog`) lengkap dengan data sebelum-sesudah dan tingkat prioritas (`HIGH`, `MEDIUM`, `LOW`), sekaligus memicu notifikasi pada Pusat Aktivitas & Alert Admin (`AdminNotificationScreen`) dengan filter prioritas, kategori, tanggal, fungsi tandai dibaca, serta pembatasan hak akses sesuai role pengguna dan dukungan *database trigger* & RLS pada Supabase. Seluruh perubahan telah diuji melalui unit test (`testDebugUnitTest`) dan dikompilasi (`assembleDebug`) dengan hasil sukses tanpa error.

---

### **Hasil Kegiatan:**
- **Pembaruan Ikon & Animasi Splash Screen Video:** Ikon launcher aplikasi diperbarui sesuai desain terbaru dengan latar `#0A2A37`, disertai pemutaran video animasi pembuka aplikasi secara mulus pada `SplashScreen`.
- **Penyempurnaan UI/UX Menyeluruh:** Tampilan header, bottom navigation, sidebar, tombol, dialog konfirmasi, dan *empty state* di seluruh halaman warga dan admin diperbarui agar lebih minimalis, bersih, responsif, dan ramah bagi pengguna awam.
- **Konsistensi Ukuran & Konten Dashboard Summary Cards:** Seluruh `StatCard` dan `QuickActionCard` memiliki tinggi, lebar, padding, dan perataan internal yang seragam di berbagai resolusi layar.
- **Perbaikan Placeholder Form Login:** Placeholder `"Masukkan nomor ponsel atau email"` dan `"Masukkan kata sandi"` tampil rapi dalam satu baris (`single-line`) sejajar dengan ikon input.
- **Filter Periode Statistik & Grafik Dinamis:** Penambahan filter periode Harian, Bulanan, Tahunan, dan Kustom dengan `DatePickerDialog` dan validasi rentang tanggal yang memperbarui grafik dan ringkasan data asli secara akurat.
- **Filter Minimalis di Dalam Card Dashboard:** Kontrol filter ditempatkan secara ringkas di dalam card Grafik dan card Ringkasan (Iuran Terkumpul) pada Dashboard Admin.
- **Sistem Important Activity Alert & Activity Log:** Pencatatan otomatis aktivitas penting dengan prioritas (`HIGH`, `MEDIUM`, `LOW`), riwayat perubahan sebelum-sesudah, dialog detail, manajemen status baca terpisah dari log permanen, serta pembatasan akses role (Warga tidak dapat mengakses log/alert internal Admin).
- **Integrasi Skema Supabase, RLS & Trigger:** Penambahan kolom dan kebijakan RLS pada tabel `notifications` dan `activity_logs` serta trigger PostgreSQL otomatis pada `supabase_schema.sql`.
- **Pengujian Unit Test & Kompilasi Sukses:** Seluruh unit test pada `PeriodFilterHelperTest` dan `ImportantActivityAlertTest` (`testDebugUnitTest`) serta kompilasi APK (`assembleDebug`) selesai dengan status `BUILD SUCCESSFUL`.

---

### **Link GitHub:**
https://github.com/yusufadiputra/RTConnect

---

### **Rencana Selanjutnya:**
Pengujian end-to-end langsung pada perangkat smartphone Android fisik dengan skenario data Supabase live, finalisasi dokumentasi pengguna, serta persiapan rilis APK produksi untuk evaluasi bersama pengurus dan warga RT 06.

---

### **Lampiran:**

#### **A. Dokumentasi Antarmuka Aplikasi (Mobile UI Real Device):**
*(Silakan lampirkan tangkapan layar tampilan splash screen, ikon aplikasi, dashboard dengan filter minimalis di dalam card, halaman statistik, dan pusat notifikasi & riwayat aktivitas admin)*

---

#### **B. Dokumentasi Pengerjaan & Koordinasi Tim Pengembang:**
*(Dapat dilampirkan foto dokumentasi koordinasi dan pengerjaan kode bersama tim pengembang)*
