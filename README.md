# Fati-X Arti — Penerjemah Offline untuk Android

Package: `com.fatix.arti` · Kotlin + Jetpack Compose · MVVM + Coroutines · minSdk 26 · targetSdk 35

![icon](docs/icon-512.png)

## Status jujur proyek ini

Kode sumber, workflow, dan ikon sudah lengkap. **Namun proyek ini belum pernah dikompilasi maupun dijalankan di perangkat** oleh pembuatnya (lingkungan pembuatan tidak punya Android SDK/Gradle). Semua item di [docs/TESTING.md](docs/TESTING.md) berstatus **BELUM DIUJI**. Build pertama di GitHub Actions kemungkinan menampilkan beberapa error kompilasi kecil yang perlu diperbaiki — itu normal; kirim lognya untuk diperbaiki.

## Fitur

| Fitur | Implementasi |
|---|---|
| Terjemah teks | Dua arah, deteksi bahasa otomatis, tukar bahasa, salin, bagikan, TTS, riwayat & favorit, kalimat panjang dipecah otomatis |
| Terjemah suara | Tombol mikrofon di tab Terjemah → STT → terjemah → baca; pengaturan kecepatan, volume, pilihan suara |
| Percakapan 2 arah | Dua mikrofon terpisah, tampilan chat, bacakan otomatis, ulangi suara, hapus percakapan |
| Kamera | CameraX kamera belakang atau galeri → OCR on-device → terjemah; menampilkan teks asli & terjemahan |
| Bahasa offline | 59 bahasa; unduh/hapus; status Belum Diunduh / Mengunduh / Siap Offline / Error; ukuran ±30 MB per bahasa |
| Penyimpanan | Room (riwayat), DataStore (pengaturan), model di penyimpanan aplikasi |

Daftar bahasa: [docs/LANGUAGES.md](docs/LANGUAGES.md).

## Mesin penerjemah (keputusan & keterbatasan)

Spesifikasi menyarankan NLLB-200 + ONNX Runtime. Proyek ini memakai **ML Kit Translate (NMT on-device)** karena:

- model ber-quantization, ±30 MB per bahasa, dikelola sistem (unduh/hapus resmi),
- berjalan sepenuhnya di perangkat setelah model diunduh; teks tidak pernah dikirim ke server,
- NLLB-200 berlisensi CC-BY-NC 4.0 (non-komersial) sehingga **tidak aman untuk distribusi umum**, dan integrasi tokenizer + decoding ONNX tanpa bisa diuji terlalu berisiko.

Mesin dipisah lewat interface `TranslationEngine` (`translation/TranslationEngine.kt`). Engine lain (mis. ONNX/NLLB) cukup mengimplementasikan interface itu dan diganti di `AppContainer` tanpa mengubah UI.

Keterbatasan yang ditampilkan juga ke pengguna:

1. Terjemahan non-Inggris ↔ non-Inggris memakai **bahasa Inggris sebagai perantara** (kualitas bisa lebih rendah; model Inggris wajib diunduh).
2. Internet **hanya** dipakai untuk mengunduh model. ML Kit menyediakan persentase unduhan tidak; indikator berupa progress tak-tentu.
3. Ukuran model "±30 MB" adalah perkiraan.

## Suara

- **STT**: Android 12+ memakai `createOnDeviceSpeechRecognizer` (offline penuh) bila paket suara tersedia. Android 8–11 tidak punya API on-device yang bisa dipastikan; aplikasi meminta `EXTRA_PREFER_OFFLINE` dan memberi peringatan di Pengaturan. Pasang paket suara offline bahasa Anda pada pengaturan layanan suara perangkat.
- **TTS**: mesin Text-to-Speech bawaan perangkat; data suara bahasa tertentu mungkin perlu dipasang di Pengaturan Android.

## OCR

ML Kit Text Recognition on-device (model ikut di APK): aksara Latin, Mandarin, Jepang, Korea, Devanagari (Hindi/Marathi). **Aksara Sirilik, Arab, Thai, dll. belum didukung OCR** (terjemahan teksnya tetap bisa lewat input manual).

## Build

Lokal: buka folder ini di Android Studio (Ladybug+) dan jalankan, atau:

```
./gradlew assembleDebug        # APK debug
./gradlew testDebugUnitTest    # unit test
```

### GitHub Actions
`.github/workflows/android-build.yml` — berjalan pada push, tag `v*`, dan manual (**Actions → Android Build → Run workflow**). Langkah: checkout, JDK 17, Android SDK, chmod gradlew, kompilasi, unit test, assembleDebug, assembleRelease, upload artifact `Fati-X-Arti-APK`; tag `v*` membuat GitHub Release.

Hasil APK:

| File | Keterangan |
|---|---|
| `Fati-X-Arti-debug.apk` | Bisa langsung dipasang (ditandatangani kunci debug) |
| `Fati-X-Arti.apk` | Release **bertanda tangan** — hanya jika keempat secret diisi |
| `Fati-X-Arti-unsigned.apk` | Release **tanpa tanda tangan** jika secret kosong (tidak bisa dipasang langsung; workflow memberi warning) |

### Signing release (GitHub Secrets)
Buat keystore lalu isi **Settings → Secrets and variables → Actions**:

```
keytool -genkeypair -v -keystore fatix.jks -alias fatix -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 fatix.jks      # hasilnya → secret KEYSTORE_BASE64
```

| Secret | Isi |
|---|---|
| `KEYSTORE_BASE64` | keystore ter-base64 |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | alias kunci (mis. `fatix`) |
| `KEY_PASSWORD` | password kunci |

Jika hanya sebagian secret terisi, workflow **gagal** dengan pesan yang menyebut secret yang kurang. Keystore tidak pernah disimpan di repository (`*.jks` ada di `.gitignore`).

## Memasang di HP
1. Unduh `Fati-X-Arti-debug.apk` dari Artifacts, kirim ke HP, izinkan "instal dari sumber ini", pasang.
2. Buka **Pengaturan → Kelola Bahasa Offline**, unduh minimal **Inggris** dan **Indonesia** (saat ada internet).
3. Setelah itu terjemahan bisa dipakai dalam mode pesawat.

## Struktur kode
```
app/src/main/java/com/fatix/arti/
  ui/ (theme, components)  navigation/  data/ (bahasa, DataStore)  database/ (Room)
  translation/ (engine, deteksi, layar Terjemah)  speech/ (STT, TTS)
  camera/ (CameraX + OCR)  conversation/  offline/ (ModelManager + layar)
  settings/  history/
```

## Lisensi & privasi
- ML Kit dan CameraX: Apache 2.0 / ketentuan ML Kit. Tidak ada model pihak ketiga yang dimasukkan ke repository.
- Tidak ada akun, analitik, atau pengumpulan teks.
