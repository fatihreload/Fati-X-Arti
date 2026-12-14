# Daftar pengujian (wajib sebelum klaim "berhasil")

Status awal: **semua BELUM DIUJI** pada perangkat fisik. Isi kolom setelah diuji.
Unit test otomatis (`CoreLogicTest`: daftar bahasa, normalisasi kode, pivot, pemecah teks) hanya akan terbukti setelah workflow dijalankan.

| # | Pengujian | Cara | Status |
|---|---|---|---|
| 1 | Indonesia → Inggris | Unduh id+en, terjemahkan "Selamat pagi, apa kabar?" | BELUM DIUJI |
| 2 | Inggris → Indonesia | Kebalikannya | BELUM DIUJI |
| 3 | Bahasa lain (fr, ja, ar, zh) + pasangan pivot | Unduh model, uji, cek catatan pivot | BELUM DIUJI |
| 4 | Tanpa internet | Mode pesawat, terjemahkan teks | BELUM DIUJI |
| 5 | Unduh & hapus model | Unduh lalu hapus; status berubah; terjemahan diblokir dengan pesan jelas | BELUM DIUJI |
| 6 | Input suara offline | Mode pesawat, mic di tab Terjemah (id & en); cek Pengaturan → Pengenalan suara | BELUM DIUJI |
| 7 | Percakapan dua arah | Dua orang bergantian, auto-bacakan, ulangi, hapus | BELUM DIUJI |
| 8 | Kamera & OCR | Foto teks Latin/Mandarin, galeri, mode pesawat | BELUM DIUJI |
| 9 | Riwayat | Muncul, favorit, hapus satu, hapus semua | BELUM DIUJI |
| 10 | Performa & RAM | Android Studio Profiler / `adb shell dumpsys meminfo com.fatix.arti` saat terjemah teks panjang | BELUM DIUJI |
| 11 | Tema gelap/terang, rotasi, layar kecil | Tidak ada elemen terpotong | BELUM DIUJI |
| 12 | Workflow GitHub Actions | Run manual; artifact terbentuk; uji tanpa & dengan secrets | BELUM DIUJI |
