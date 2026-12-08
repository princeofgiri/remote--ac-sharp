# Sharp AC Remote

Aplikasi Android native untuk menggantikan remote fisik **Sharp Plasma
Cluster** model **CRMC-A901JBEZ**. Remote ini merupakan pengganti resmi untuk
**CRMC-A903JBEZ** yang sudah dihentikan produksinya, dan dipakai antara lain
oleh unit AH-PR13. Tampilan dibuat meniru remote pada `remote.jpg`, lengkap
dengan layar LCD tersegmentasi dan tombol berbentuk bulan sabit. Seluruh
antarmuka memakai Bahasa Indonesia.

APK siap pasang: [`dist/sharp-ac-remote-1.0.0-debug.apk`](dist/sharp-ac-remote-1.0.0-debug.apk)

> Aplikasi tidak resmi. Tidak berafiliasi dengan Sharp Corporation.

## Fitur

- Daya, suhu 15–30 °C, mode Cool/Dry/Fan, dan Auto/Heat pada varian A907.
- Kecepatan kipas Auto, Low, Med, High, serta MAX pada A907.
- **SWING** untuk ayunan atas–bawah; tekan lama untuk memilih posisi tetap
  (Highest, Middle, Low, Coanda).
- **AIR DIRECTION** untuk arah kiri–kanan (Kiri, Tengah, Kanan, Ayun, Diam);
  tekan lama untuk menyalakan atau menghentikan ayunan kiri–kanan.
- Arah kiri–kanan sudah terverifikasi pada unit uji; diagnostik H1–H8 tetap
  tersedia untuk memeriksa unit Sharp lain.
- JET (turbo), Ion/Plasma Cluster, CLEAN, DISPLAY, CANCEL, dan RESET.
- Timer nyala/mati bawaan AC, kelipatan 30 menit hingga 12 jam.
- Preset **Comfort** dan **Baby** untuk pengaturan cepat.
- Tiga varian protokol Sharp: **A903** (default), **A907**, dan **A705**.
- Opsi kirim kode dua kali untuk AC yang kadang melewatkan perintah.
- Getaran saat tombol ditekan, status tersimpan otomatis.
- Teks lisensi pihak ketiga dapat dibaca langsung di dalam aplikasi.
- Hanya memakai izin normal `TRANSMIT_IR`; tanpa iklan, internet, atau izin runtime.

## Persyaratan

- Android 6.0 (API 23) atau lebih baru.
- Ponsel dengan **IR blaster** yang mendukung 38 kHz.
- Jarak tembak yang baik: 1–5 meter, tanpa penghalang di antara ponsel dan
  penerima AC.

Tidak semua ponsel memiliki IR blaster. Jika perangkat tidak memilikinya,
aplikasi tetap dapat dibuka dan menyimpan status, tetapi tidak dapat
mengirim perintah. Banner peringatan akan muncul di layar utama.

## Instalasi

### Dari APK

1. Unduh [`dist/sharp-ac-remote-1.0.0-debug.apk`](dist/sharp-ac-remote-1.0.0-debug.apk)
   ke ponsel.
2. Izinkan pemasangan dari sumber tidak dikenal untuk aplikasi pengelola
   berkas atau browser yang dipakai.
3. Buka APK dan pilih **Install**.
4. Jalankan **Sharp AC Remote**, lalu arahkan lubang IR ke AC dan tekan
   tombol Daya.

### Lewat ADB

```bash
adb install -r dist/sharp-ac-remote-1.0.0-debug.apk
```

APK ini ditandatangani dengan debug key. Ukuran sekitar 2,9 MB, mendukung
Android 6.0 ke atas (minSdk 23, targetSdk 33), dan hanya berorientasi portrait.

SHA-256 APK:

```text
27296c0719fd76edf56ea0238adb77384cbf232989364a754606c1918fb22cf9
```

## Cara pakai

1. Arahkan bagian atas ponsel ke jendela penerima di unit AC.
2. Tekan tombol daya. Jika AC tidak merespons, buka **Pengaturan** dan coba
   model protokol lain.
3. Gulir ke bawah untuk mencapai baris SWING, AIR DIRECTION, timer, CLEAN,
   CANCEL, DISPLAY, dan RESET.
4. Tekan **SWING** untuk menyalakan/menghentikan ayunan atas–bawah. Tekan
   lama **SWING** untuk memilih posisi vertikal tetap.
5. Tekan **AIR DIRECTION** untuk memilih arah kiri–kanan. Tekan lama untuk
   menyalakan/menghentikan ayunan kiri–kanan tanpa membuka dialog.
6. Tekan lama tombol **MODE** atau **FAN** untuk memilih mode/kecepatan
   langsung tanpa memutar siklus.

| Kontrol | Fungsi |
| --- | --- |
| Comfort | Preset Cool 25 °C, fan Auto, swing Auto, Ion aktif |
| Baby | Preset Cool 27 °C, fan Low, aliran udara ke atas, Ion aktif |
| JET | Turbo; fan naik ke High (A903/A705) atau MAX (A907) |
| Ion | Mengaktifkan Plasma Cluster |
| D | Mode Dry |
| MODE | Siklus Cool → Dry → Fan (A903/A705) atau Cool → Dry → Heat → Auto (A907) |
| Fan | Siklus kecepatan kipas |
| SWING | Ayunan atas–bawah nyala/mati; tekan lama untuk posisi tetap (Highest, Middle, Low, Coanda) |
| AIR DIRECTION | Pilihan arah kiri–kanan (Kiri, Tengah, Kanan, Ayun, Diam); tekan lama untuk ayunan nyala/mati |
| Timer | Timer nyala dan timer mati |
| CLEAN | Mode pembersihan Sharp |
| CANCEL | Membatalkan timer dan turbo |
| DISPLAY | Lampu layar AC; pada A907 menjadi Econo |
| RESET | Mengembalikan status aplikasi, tidak mengirim kode ke AC |

Preset Comfort dan Baby adalah rangkaian perintah praktis buatan aplikasi,
bukan kode khusus dari remote asli. Keduanya mengirim satu frame status
lengkap seperti tombol lainnya.

## Model protokol

| Model | Mode | Kipas | Catatan |
| --- | --- | --- | --- |
| **A903** | Cool, Dry, Fan | Auto, Low, Med, High | Default; paling umum untuk unit Sharp di Indonesia |
| **A907** | Auto, Cool, Dry, Heat | Auto, Low, Med, High, MAX | Menambah Heat/Auto; bit DISPLAY berfungsi sebagai Econo |
| **A705** | Cool, Dry, Fan | Auto, Low, Med, High | Varian protokol lebih lama, skala suhu berbeda |

Remote asli **CRMC-A901JBEZ** adalah pengganti resmi **CRMC-A903JBEZ**;
keduanya memakai keluarga protokol A903. Karena itu **A903 tetap menjadi
default** dan sudah terbukti mengontrol daya, suhu, mode, serta kipas pada unit
yang diuji. Gunakan A907/A705 hanya bila unit Anda merespons protokol lain.

Jika hanya daya yang bekerja tetapi tombol lain tidak, ganti model di
**Pengaturan → Model protokol AC**. Setelah mengganti model, tekan
**Kirim ulang status** agar AC menerima seluruh status terbaru.

## Protokol IR

- Frame Sharp AC 13 byte, dikirim LSB-first pada 38 kHz.
- Header 3800 µs mark / 1900 µs space; bit mark 470 µs; space 1400 µs untuk
  bit 1 dan 500 µs untuk bit 0; gap akhir 100 ms.
- Checksum 4-bit (folded XOR) disimpan di nibble atas byte terakhir.
- Arah vertikal memakai 3 bit bawah byte 8; bit 3 selalu bernilai 1.
- Arah horizontal memakai nibble atas byte 8: `0x20` kiri, `0x10` tengah,
  `0x30` kanan, dan `0xF0` ayun. Encoding ini berasal dari varian Sharp/J-Tech
  dan tidak didokumentasikan di IRremoteESP8266, tetapi **sudah terverifikasi
  pada unit uji** dengan remote CRMC-A901JBEZ: H1–H8 menggerakkan louver.
- Perintah ayunan dapat memakai byte khusus `0x06`. Pada unit uji, frame
  status normal (`0x00`) dan byte khusus (`0x06`) sama-sama berhasil, sehingga
  aplikasi memakai `0x00`; layar diagnostik tetap menguji keduanya.
- Pilihan **Diam** mengirim nibble horizontal `0x00` dan sudah diuji
  menghentikan louver di posisi terakhir. **SWING** vertikal juga sudah diuji
  pada unit fisik.
- Setiap tombol mengirim seluruh status, bukan hanya perubahannya.
- Implementasi: `SharpFrameEncoder.kt`; pola mark/space dibangun oleh
  `SharpIrPattern` dan dikirim lewat `ConsumerIrManager`.

Encoder dan test vector diadaptasi dari proyek open-source
[IRremoteESP8266](https://github.com/crankyoldgit/IRremoteESP8266) yang
berlisensi **GNU LGPL-2.1**. Rincian ada di
[`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md).

## Tangkapan layar

Tangkapan layar diambil di emulator dan ponsel fisik. Panel Pengaturan
menunjukkan status nyata pada ponsel dengan IR blaster: “IR blaster
terdeteksi, 38 kHz didukung.” Pada perangkat tanpa IR, aplikasi menampilkan
banner peringatan dan tidak mengirim perintah.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/main.png" width="270" alt="Layar utama"><br><sub>Layar utama</sub></td>
    <td align="center"><img src="docs/screenshots/lower.png" width="270" alt="Panel bawah"><br><sub>SWING dan AIR DIRECTION</sub></td>
    <td align="center"><img src="docs/screenshots/airflow.png" width="270" alt="Dialog arah kiri–kanan"><br><sub>Arah kiri–kanan</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/settings.png" width="270" alt="Pengaturan"><br><sub>Pengaturan dan diagnostik</sub></td>
    <td align="center"><img src="docs/screenshots/diagnose.png" width="270" alt="Uji arah kiri–kanan"><br><sub>Uji H1–H8</sub></td>
    <td align="center"><img src="docs/screenshots/timer.png" width="270" alt="Dialog timer"><br><sub>Timer nyala/mati</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/modes.png" width="270" alt="Pilih mode"><br><sub>Pemilih mode</sub></td>
    <td align="center"><img src="docs/screenshots/welcome.png" width="270" alt="Selamat datang"><br><sub>Panduan pertama</sub></td>
    <td></td>
  </tr>
</table>

## Build dari sumber

Prasyarat:

- JDK 11 atau lebih baru.
- Android SDK Platform 33 dan Build-Tools 34.0.0.
- Gradle tidak perlu dipasang terpisah; wrapper sudah disertakan.

```bash
cd ac-sharp
echo "sdk.dir=$HOME/Android/Sdk" > local.properties   # sesuaikan lokasi SDK
./gradlew --console=plain assembleDebug
./gradlew --console=plain testDebugUnitTest
```

Hasil build:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Untuk memasang langsung ke perangkat/emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Proyek juga dapat dibuka di Android Studio. Gunakan konfigurasi **app** dan
jalankan pada perangkat fisik yang memiliki IR blaster.

## Struktur proyek

```text
app/src/main/java/com/princeofgiri/sharpac/
├── MainActivity.kt              # UI, dialog, pengiriman IR
├── ir/
│   ├── AcPreferences.kt         # Penyimpanan status dan preferensi
│   └── IrTransmitter.kt         # Pembungkus ConsumerIrManager
├── protocol/
│   ├── AcController.kt          # State machine tombol dan preset
│   ├── AcState.kt               # Model, mode, kipas, timer, swing
│   └── SharpFrameEncoder.kt     # Encoder 13 byte + pola IR
└── ui/
    ├── DialButton.kt            # Tombol bulan sabit + long-press
    ├── LcdDisplayView.kt        # Layar LCD kustom
    └── MaxWidthLinearLayout.kt

app/src/test/java/.../SharpFrameEncoderTest.kt   # 24 test vector protokol
```

## Troubleshooting

**“IR blaster tidak tersedia” muncul terus.**
Ponsel tidak memiliki pemancar IR, atau ROM tidak mengekspos layanan
`ConsumerIrManager`. Tidak ada solusi perangkat lunak untuk perangkat tanpa
hardware IR.

**AC sama sekali tidak merespons.**
Pastikan lubang IR di bagian atas ponsel tidak tertutup casing, jarak tidak
terlalu jauh, dan AC dalam jangkauan. Coba model A907 atau A705 di
Pengaturan.

**Hanya daya yang bekerja.**
Frame terkirim, tetapi varian protokolnya mungkin berbeda. Ganti model, lalu
kirim ulang status.

**Louver kiri–kanan tidak bergerak.**
Arah horizontal sudah terverifikasi pada unit uji dengan remote
CRMC-A901JBEZ, tetapi unit Sharp lain bisa memakai kode berbeda. Pastikan
model A903 dipilih, lalu buka **Pengaturan → Uji arah kiri–kanan
(diagnostik)**, nyalakan AC, dan tekan H1–H8 satu per satu sambil
memperhatikan louver. Jika tidak ada yang berhasil, laporkan kode yang sudah
dicoba agar nilai encoder dapat disesuaikan.

**Perintah kadang terlewat.**
Aktifkan **Kirim kode dua kali**. Setiap tekan akan mengirim dua frame
dengan jeda. Hindari menutupi pemancar selama pengiriman (sekitar 0,25 detik
per frame).

**Timer tidak berjalan.**
Timer ini adalah timer bawaan AC Sharp, bukan timer di ponsel. Gunakan
kelipatan 30 menit dan pastikan unit mendukung timer nyala/mati. Setelah
timer disetel, jangan menekan tombol lain yang mengirim status baru kecuali
memang ingin mengubahnya.

**Status aplikasi berbeda dengan AC.**
Aplikasi tidak dapat membaca status AC. Jika AC diubah memakai remote
fisik, samakan pengaturan di aplikasi lalu tekan **Kirim ulang status**.

**DISPLAY tidak berfungsi seperti yang diharapkan.**
Pada A907, bit yang sama dipakai untuk Econo, sehingga tombol ini
mengaktifkan Econo, bukan lampu layar. Gunakan A903/A705 bila unit Anda
memakai Display.

## Batasan

- Pengujian protokol dilakukan dengan 24 test vector. Aplikasi telah dipasang
  pada ponsel dengan IR blaster dan berhasil mengontrol daya, suhu, mode,
  kipas, ayunan atas–bawah, serta arah kiri–kanan pada unit AC fisik.
  Pilihan **Diam** juga terkonfirmasi menghentikan ayunan kiri–kanan.
- Encoding arah kiri–kanan **sudah diverifikasi pada unit uji**: semua
  kandidat H1–H8 menggerakkan louver. Nilai nibble berasal dari varian
  Sharp/J-Tech dan tidak didokumentasikan di IRremoteESP8266, jadi unit lain
  tetap dapat mencoba diagnostik H1–H8.
- Hanya tiga varian protokol Sharp yang didukung; unit lain mungkin memakai
  kode berbeda.
- Comfort dan Baby bukan kode pabrikan, melainkan preset aplikasi.
- Aplikasi tidak membaca status AC dan tidak memiliki sensor suhu ruangan.
- APK debug belum ditandatangani untuk distribusi Play Store.

## Lisensi dan atribusi

- Port protokol Sharp dan test vector: IRremoteESP8266, **LGPL-2.1**.
- Font LCD: DSEG oleh keshikan, **SIL OFL 1.1**.
- AndroidX dan Kotlin: **Apache 2.0**.
- Ikon dan desain antarmuka dibuat khusus untuk proyek ini.

Teks lisensi lengkap tersedia di
[`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md), di dalam aplikasi melalui
**Pengaturan → Lisensi pihak ketiga**, dan sebagai
`app/src/main/assets/THIRD-PARTY-NOTICES.txt` di dalam APK. Lisensi font DSEG
juga disertakan di `app/src/main/assets/fonts/DSEG-LICENSE.txt`.

SHARP dan Plasma Cluster adalah merek dagang Sharp Corporation. Proyek ini
merupakan aplikasi tidak resmi untuk penggunaan pribadi.
