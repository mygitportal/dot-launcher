# Handoff: Dot Launcher

Diperbarui 28 Desember 2026. `main` berisi versi 4.1.1 (versionCode 26), tag `v4.1.1-beta` (lihat bagian 2 dan 10). Pekerjaan yang belum di-merge: tema Black Hole, Sun dan Earth (PR #21) dan UI bahasa Inggris (branch lokal `english-ui`); lihat bagian 2 dan 12.

Dokumen ini untuk siapa pun (orang atau agen) yang melanjutkan proyek. Baca bagian 3 (aturan produk) sebelum mengubah apa pun.

## 1. Ringkasan

- **Apa:** launcher Android native untuk satu orang, pemilik repo. Java, view dibuat lewat kode (tanpa XML layout, tanpa AndroidX, tanpa library pihak ketiga), sepenuhnya offline.
- **Paket:** `id.dot.launcher`. Repo publik: `mygitportal/dot-launcher`.
- **Perangkat satu-satunya:** POCO F7 (model 25053PC47G), HyperOS 3, Android 16 (API 36), navigasi 3 tombol, Dual Apps aktif (Dot melihat 2 profil).
- **Bahasa:** teks UI ikut bahasa HP: Indonesia kalau bahasa sistem Indonesia, Inggris untuk bahasa lain (`Lang`, gaya gettext). Teks Indonesia di kode adalah kuncinya, terjemahan Inggris ada di `LangEn`. Teks baru ditulis `Lang.t("...")`, `Lang.f` untuk teks dengan nilai, `Lang.n` untuk jumlah, `Lang.key` untuk teks di data; jangan di field static. `LangTest` gagal kalau ada kunci tanpa Inggris. Changelog README dalam bahasa Indonesia; kode, komentar, commit dan deskripsi PR dalam bahasa Inggris.

## 2. Status saat ini

| Hal | Status |
|---|---|
| Versi di `main` | 4.1.1 (versionCode 26). minSdk 26, targetSdk 34, compileSdk 35 |
| Tag | `v3.8-uitest` (pre-release lama milik pemilik), `v3.9-beta` (8d8153d), `v4.1-beta`, `v4.1.1-beta`. Tidak ada `v4.0-beta`: 4.0 hanya dibangun pemilik sendiri |
| Rilis | Tag `v4.1-beta` dan `v4.1.1-beta` menjalankan workflow Release; job "Sign APK" menunggu persetujuan pemilik, lalu GitHub Release pre-release dibuat. Run 4.0 (`52233562553`) dibatalkan |
| Environment `release` | Ada. Required reviewer: `mygitportal`. Deployment: branch `main` dan tag `v*`. Daftar secret tidak bisa dibaca dari sesi sebelumnya |
| Variabel `DOT_CERT_SHA256` | Tersimpan (`0e3af227…2e9c`); run `v4.1-beta` lulus pemeriksaan ini |
| Branch remote | `main`, plus `blackhole-theme`, `english-ui` dan `dock-drawer-icon` yang sudah di-merge (belum dihapus) |
| Branch lokal | Sama dengan remote |
| PR terbuka | Tidak ada. #21 (tema Black Hole, Sun, Earth), #22 (UI ikut bahasa HP) dan #23 (tombol drawer galaksi, komet di atas Dock) di-merge ke `main` 29 Desember 2026 (`d0f5d95`), belum dirilis |
| Di HP pemilik | Dot Test 4.1-dev22 (`id.dot.launcher.uitest`, versionCode 65) jadi launcher utama (dipilih pemilik), paket Sun dengan jam Dot matrix, tata letak Grid, Buka Drawer Swipe up, bar pencarian Home mati. Izin ADB Dual Apps untuk Dot Test diberikan lagi 29 Desember 2026 (`INTERACT_ACROSS_USERS`, `WRITE_SECURE_SETTINGS`; `hidden_api_policy` 1). Dot Launcher 4.1.1 (`id.dot.launcher`) tidak terpasang lagi. Bahasa per aplikasi Dot Test kosong (ikut HP) |
| CI di `main` | Lulus |
| Build tes terakhir | "Dot Test" 4.1-dev22 (versionCode 65) dari `space-clocks` (di atas `dock-cold-start`): ikon Home langsung tampil setelah Bersihkan semua, empat model jam angkasa. Kunci tes di PC pemilik (bagian 7) |

## 3. Aturan produk

Jangan dilanggar tanpa persetujuan eksplisit pemilik.

- **Offline.** Tidak ada izin `INTERNET`, telemetry atau analytics. Pencarian Drawer hanya mencari aplikasi (keputusan pemilik, Desember 2026): tanpa shortcut, setelan, kalkulator, web, Play Store atau riwayat pencarian.
- **Izin minimal.** Izin yang dipakai sendiri: `BIND_APPWIDGET` dan `EXPAND_STATUS_BAR` (izin biasa, untuk Swipe turun buka notifikasi). Dua izin hanya bisa diberikan pemilik lewat ADB untuk Dual Apps: `INTERACT_ACROSS_USERS` dan `WRITE_SECURE_SETTINGS` (`DualApps`; Dot hanya menulis pilihan XSpace HyperOS untuk activity yang dibukanya). `<queries>` dibatasi: activity launcher dan intent icon pack. Tidak ada `QUERY_ALL_PACKAGES`. Dijaga oleh `ManifestTest` dan `DualLaunchTest`.
- **Tanpa jalur berisiko.** Tidak ada Accessibility Service, Notification Listener, overlay, root, Shizuku, maupun device admin.
  - **ADB sekali jalan boleh** (persetujuan pemilik, Desember 2026): perintah yang dijalankan pemilik sekali dari PC, misalnya `pm grant`, asal fitur tetap jalan tanpa ADB (hanya kurang lengkap). Shizuku tetap tidak boleh.
  - **API tersembunyi** hanya di dua tempat yang disetujui pemilik (Desember 2026): jalur "Langsung" Dual Apps (`Activity.startActivityAsUser` lewat refleksi, aktif hanya setelah `settings put global hidden_api_policy 1`) dan Swipe turun buka notifikasi (`StatusBarManager.expandNotificationsPanel`, daftar unsupported, tanpa ADB; mati secara default). Fitur lain tetap tanpa API tersembunyi kecuali pemilik setuju.
  - Alasan: v2.7 memakai Accessibility dan diblokir Play Protect. Enhanced Fraud Protection Google (diumumkan aktif di Indonesia sejak Februari 2025) memblokir instalasi sideload yang meminta `RECEIVE_SMS`, `READ_SMS`, akses notifikasi atau Accessibility ([panduan Play Protect untuk developer](https://developers.google.com/android/play-protect/warning-dev-guidance)).
  - Jangan pernah menyarankan pemilik mematikan Play Protect.
- **Hemat baterai.** Tidak ada timer, wakelock, alarm, job, foreground service, atau animasi yang berjalan terus. Kerja latar dibatasi oleh visibilitas (`BatteryPolicy`). Saat Home diam, Dot tidak bekerja.
- **Tanpa perubahan saat upgrade.** Setelan baru menurunkan nilai awalnya dari state lama, sehingga tampilan dan perilaku tidak berubah sampai pengguna memilih sendiri. Contoh: `decor`, `backdrop_mode`, `motion_style`, `record_searches`. Ikuti pola ini untuk setiap setelan baru.
- **Home Klasik tetap ada.** Mode Grid tidak pernah menulis ulang data Klasik, jadi pengguna bisa kembali kapan saja.
- **Kontras teks** minimal 4.5:1 di semua palet. Dijaga oleh tes (`LauncherUxTest`, `UiOverhaulTest`, `WallpaperColors.legible`).
- **Fokus perangkat:** `.kiro/steering/target-device.md`. Desain dan uji untuk POCO F7; jangan buang minSdk atau kode kompatibilitas tanpa diminta.
- **Kunci tanda tangan rilis milik pemilik.** Jangan pernah meminta, menerima atau menyimpan kunci atau password di chat maupun repo. `.gitignore` sudah menolak `*.jks`, `*.keystore`, `*.p12`, `*.b64` dan sejenisnya.

## 4. Arsitektur

### Pola umum

- `MainActivity` (518 baris) hanya mengatur lifecycle, state bersama, perpindahan layar, peluncuran aplikasi, permintaan refresh rate dan inset. Fitur ada di "part" package-private yang meng-extend `Ui` dan memegang referensi `activity`. Semua part dibuat sebagai field final di awal `MainActivity`.
- **Satu layar terpasang** di `screenHost` (FrameLayout): Home, Drawer atau halaman Pengaturan. `homeRoot` dan `drawerRoot` di-cache, halaman Pengaturan dibangun ulang. Latar (foto, langit atau warna) digambar oleh `screenHost`; window tetap opaque.
- **Edge-to-edge:** bar status dan navigasi transparan, inset dipasang sebagai padding host. Inset keyboard hanya dipakai di Drawer dan hub Pengaturan; Home dan widget tidak pernah mengecil karena keyboard.
- **Thread:** main; `loader` (single thread: scan aplikasi, shortcut, katalog widget, indeks); `documents` (single thread: backup, foto); `iconLoader` (2 thread, antrean 96); `Dot-frame-metrics` (HandlerThread, hanya selama pengukuran).
- **Logika murni** (tanpa import Android) dipisah ke kelas sendiri supaya bisa dites di JVM. `scripts/check.sh` otomatis memasukkan semua berkas tanpa import Android ke kompilasi tes.
- **Penyimpanan:** SharedPreferences `dot_home`; file `wallpaper.jpg` di filesDir; `cacheDir/home-snapshot/` (ikon Home untuk mulai dingin, boleh dihapus sistem kapan saja); AppWidgetHost id 181.
- **Request code:** 50 (peran Home), 71 dan 72 (bind dan konfigurasi widget), 73 dan 74 (simpan dan buka backup), 75 (pilih foto wallpaper).

### Modul

Total sekitar 10.500 baris kode aplikasi dan 4.600 baris tes.

| Area | Kelas (baris) |
|---|---|
| Inti | `MainActivity` (518), `Ui` (324: token desain, helper view, dialog bertema, bottom sheet, helper getar), `SetupActivity` (87), `App` (17), `AppCatalog` (196: scan aplikasi semua profil, perubahan paket), `AppIcons` (141), `AppCategories` (26), `ProfileKey` (7), `IconPack` (103), `IconPackMap` (31), `Lang` (35, murni: bahasa UI), `LangEn` (628: terjemahan Inggris, berpasangan) |
| Home | `HomeScreen` (204: Home Klasik dan bagian bersama), `HomeGridScreen` (1215: Home grid), `HomeGridDrag` (108), `HomePages` (202), `HomeGrid` (631, murni), `HomeGridLayout` (113, murni), `Widgets` (187), `WidgetSearchIndex` (20) |
| Jam | `ClockStyle` (10), `DotMatrixClock` (43), `AnalogClock` (32), `OrbitClock` (30), `MoonView` (25), `GalaxyClock`, `SaturnClock`, `ConstellationClock`, `EclipseClock`, `MoonPhase` (13), `ClockGlassStyle` (148, murni: hiasan kaca jam Kosmos, Nebula, Mars, Black Hole, Sun, Earth), `ClockGlassDrawable` (53) |
| Dock | `DockBar` (252), `DockModel` (71), `DockLayout` (31), `DockPreview` (143), `DrawerGlyph` (18) |
| Drawer dan pencarian | `DrawerScreen` (298), `DrawerSearch` (74: tombol cari dan ringkasan TalkBack), `SearchIndex` (161, murni), `DrawerFolders` (54), `DrawerTabs` (29), `DrawerAccess` (14), `ScrollRail` (30), `ScrollProgress` (16), `FolderSheets` (242), `AppActions` (panel tahan ikon) |
| Dual Apps | `DualApps` (151: jalur buka clone dan aslinya, tulis dan kembalikan pilihan XSpace), `DualLaunch` (106, murni: urutan jalur, status, perintah ADB, validasi kunci) |
| Pengaturan | `SettingsScreen` (588: hub dan enam halaman), `SettingsIndex` (362: pencarian Pengaturan), `ThemePackSettings` (176), `LookPreviews` (189) |
| Tampilan | `LauncherPalette` (100), `WallpaperColors` (111), `PhotoPalette` (85), `ThemePacks` (95), `Look` (50), `PackPreview` (202), `Decor` (13), `Wallpapers` (368), `WallpaperPolicy` (57), `WallpaperDrawable` (35), `GlassDrawable` (49), `BoxBlur` (24), `SkyStyle` (101), `SkyRequests` (73), `SpaceBackdrop` (54), `StarField` (19), `PlanetDrawable` (33), `EdgeGlowDrawable` (27), `ConstellationLayout` (49), `KosmosShapes` (19) |
| Gerak, kembali, getar | `Gestures` (208), `MotionPolicy` (30), `SpringCurve` (22), `MotionStyle` (25), `BackNavigation` (262), `BackProgress` (150, murni), `Haptics` (58, murni), `RefreshRates` (84, murni) |
| Data dan diagnostik | `BackupFiles` (96), `BackupRules` (73), `BatteryPolicy` (22), `LauncherOptions` (22), `Diagnostics` (124), `FrameStats` (91), `TransitionStats` (97), `LaunchStats` (26) |

### Halaman Pengaturan

Hub (dengan kolom Cari pengaturan), Home & Dock, App Drawer, Tampilan, Jam, Aplikasi & data, Sistem & performa. Buka dengan menahan area kosong di Home atau tulisan "dot.".

## 5. Preferensi dan data

- **Ikut backup** (`BackupRules`):
  - boolean: `extra_saver show_clock drawer_labels record_history labels show_shortcuts show_recents mono_icons reduce_motion home_search drawer_search fav_initialized dock_labels dock_left dock_secondary smooth_motion alternate_theme wallpaper_drawer dock_glass clock_glass parallax haptics show_dual_apps notification_swipe`
  - int: `drawer_icon_mode theme_mode drawer_access drawer_tabs selected_category columns dock_count widget_height clock_style wallpaper_dim dock_transparency home_layout decor backdrop_mode motion_style`
  - string (JSON atau teks): `category_overrides favorites recent hidden dock_swipe_actions dock_slots dock_folders icon_pack drawer_folders home_grid photo_palette`
- **Tidak ikut backup:** `xspace_restore` (pilihan XSpace yang menunggu dikembalikan), `pack_undo`, `widget_id`, `pending_widget`, `reset_epoch`, `last_error`, `frame_report`, `idle_report`. Foto wallpaper dan widget juga tidak ikut.
- **Aturan restore:** semua nilai divalidasi dulu (tipe, bentuk JSON, kedalaman), lalu tujuh kunci tampilan yang tidak ada di file dihapus supaya nilai turunan mengembalikan tampilan persis seperti di file. `photo_palette` hanya dipulihkan kalau `theme_mode` di file adalah Dari foto. `pack_undo` selalu dibersihkan.
- **Dihapus saat update:** `search_history` dan `record_searches` (pencarian Drawer hanya aplikasi). Backup lama yang masih memuatnya tetap bisa dipulihkan; kunci itu diabaikan.
- **Nilai enum disimpan sebagai angka. Jangan pernah mengubah urutan, hanya menambah di akhir:**
  - `LauncherPalette`: 0 Midnight, 1 Forest, 2 Dot Mono, 3 AMOLED, 4 Kosmos, 5 Nebula, 6 Mars, 7 Dari foto (bukan anggota `THEMES`), 8 Black Hole, 9 Sun, 10 Earth (di `LATER`, sesudah Dari foto supaya nilai lama tetap). Urutan daftar Warna ada di `FIXED`. Dari foto hanya memilih gaya dialog Midnight sampai Mars.
  - `ClockStyle`: 0 Klasik sampai 8 Fase bulan, 9 Galaksi, 10 Saturnus, 11 Rasi bintang, 12 Gerhana
  - `MotionStyle`: Lembut, Standar, Cepat. Standar harus identik dengan perilaku lama
  - `Decor`: Polos, Kosmik
  - `backdrop_mode`: Warna tema, Langit, Foto saya
  - `home_layout`: Klasik, Grid
- **`home_grid`:** teks berversi (`dot-home 1 …`). Parsing toleran: baris rusak dilewati, tidak pernah melempar exception, dengan batas ukuran.
- **Paket tema** hanya menulis tujuh kunci: `theme_mode clock_style backdrop_mode decor dock_glass dock_transparency motion_style`.

## 6. Build, tes, CI dan rilis

### Perintah

```bash
# Build APK tanpa tanda tangan dan jalankan semua tes JVM (yang dipakai CI)
ANDROID_HOME=/path/ke/sdk bash scripts/check.sh [folder-output]

# APK rilis tanpa tanda tangan
DOT_UNSIGNED_ONLY=1 ANDROID_HOME=/path/ke/sdk ./build-apk.sh

# APK rilis bertanda tangan (meminta password, atau pakai DOT_KEYSTORE_PASSWORD / DOT_KEY_PASSWORD)
ANDROID_HOME=/path/ke/sdk DOT_KEYSTORE=/path/kunci.jks DOT_KEY_ALIAS=alias ./build-apk.sh
```

- **Butuh:** `platforms;android-35`, `build-tools;35.0.0`, JDK 17 atau lebih baru (CI memakai Temurin 17), dan `zip`. Tidak ada Gradle wrapper; alur utama adalah skrip di atas.
- **SDK tanpa Android Studio:** unduh `https://dl.google.com/android/repository/platform-35_r02.zip` dan `https://dl.google.com/android/repository/build-tools_r35_linux.zip`, ekstrak ke `platforms/android-35` dan `build-tools/35.0.0`.
- **Folder output `check.sh`** harus kosong atau dibuat oleh `check.sh` sendiri. Skrip menolak menghapus folder lain.
- **Versi diubah di dua tempat:** `app/build.gradle` dan baris manifest di `build-apk.sh`. Workflow Release gagal kalau keduanya beda.

### Tes

- 46 berkas di `tests/`. Masing-masing program `main` dengan helper `check` yang mencetak `Nama: N checks passed`, dan gagal di pemeriksaan pertama.
- Beberapa tes membaca kode sumber dan sengaja gagal kalau aturan dilanggar:
  - `UiOverhaulTest`: tidak ada ikon berupa karakter teks, tidak ada dialog bawaan tanpa tema, semua drawable ada, gaya dialog cocok dengan palet.
  - `SettingsIndexTest`: setiap judul baris di Pengaturan harus terindeks di `SettingsIndex`, dan sebaliknya.
  - `DrawerSearchTest`, `ThemePacksTest`, `PhotoPaletteTest`: memeriksa kabel kode tertentu. `DrawerSearchTest` juga memastikan Drawer tidak lagi memuat shortcut, setelan, web, Play Store, kalkulator atau riwayat pencarian.
  - `ManifestTest`: daftar izin persis, tanpa `INTERNET`, `<queries>` hanya launcher dan icon pack, tanpa API jaringan.
  - `DualLaunchTest`: urutan jalur Dual Apps, nilai yang boleh ditulis ke Settings.Secure, dan bahwa aplikasi tanpa clone tidak berubah.
  - `ClockGlassTest`: kontras teks jam di atas kaca dan hiasan Kosmos, Nebula, Mars.
- Menambah baris Pengaturan berarti juga menambah entrinya di `SettingsIndex.build()`.

### CI dan rilis

- **`ci.yml`:** setiap push dan PR menjalankan `scripts/check.sh` dan build rilis tanpa tanda tangan. Token hanya baca.
- **`release.yml`:** tombol Run workflow atau tag `v*`, tidak pernah untuk PR atau fork. Tiga job:
  1. **build:** checkout, tes, APK tanpa tanda tangan. Tidak memegang secret.
  2. **sign:** environment `release` (menunggu persetujuan pemilik). Tidak menjalankan kode repo. Membuka keystore, menandatangani, memverifikasi, lalu menghapus keystore apa pun hasilnya.
  3. **publish:** hanya untuk tag, membuat GitHub Release. Satu-satunya job dengan izin tulis.
- **Secret** di environment `release`: `DOT_KEYSTORE_BASE64`, `DOT_KEYSTORE_PASSWORD`, `DOT_KEY_ALIAS`, opsional `DOT_KEY_PASSWORD`.
- **Variabel repo opsional `DOT_CERT_SHA256`:** kalau diisi, run gagal bila APK ditandatangani dengan kunci lain. Nilainya ada di ringkasan run setelah rilis pertama.
- **Tag** harus `v<versionName>` atau `v<versionName>-<akhiran>`, dengan commit yang ada di `main`. Tag berakhiran apa pun (`-beta`, `-rc1`) menjadi pre-release. Untuk rilis ini: `v4.0-beta`.
- Semua action di-pin ke SHA commit. Dependabot membuka PR bulanan untuk action.
- Langkah lengkap untuk pemilik (dari HP) ada di README, bagian "Rilis lewat GitHub Actions".

## 7. Build tes "Dot Test"

Selama pengembangan, pemilik menguji build terpisah yang terpasang berdampingan dengan Dot asli:

- Paket `id.dot.launcher.uitest`, label "Dot Test", versionName `4.1-devN`. versionCode harus naik setiap build; terakhir 65 (`4.1-dev22`). Berikutnya `4.1-dev23`, versionCode 66.
- Ditandatangani **kunci tes sementara**. Sejak 4.1-dev3 kunci ada di PC Windows pemilik (`%USERPROFILE%\.dot-test-key\test.jks`, password di `pass`, alias `dottest`), tidak di repo. Kunci baru berarti Dot Test lama harus di-uninstall dulu. Di PC itu SDK ada di `C:\android`; build dengan `scripts\build-test.ps1 -Code 66 -Name 4.1-dev23`. HyperOS meminta konfirmasi "Install via USB" di HP untuk `adb install` paket baru atau kunci baru; pemilik harus menekan Install. Checkout Windows memakai CRLF (`core.autocrlf=true`), sehingga tes yang membaca kode sumber gagal di sana; jalankan `scripts\jvm-test.ps1`, yang menyalin ke LF dulu.
- Izin ADB Dual Apps diberikan per paket: untuk Dot Test, pakai `id.dot.launcher.uitest` (baris "Buka clone tanpa pemilih" menampilkan perintah untuk paketnya sendiri).
- Izin itu hilang kalau Dot Test di-uninstall lalu dipasang ulang (`adb install -r` mempertahankannya). Gejalanya: clone memunculkan pemilih HyperOS lagi. Cek dengan `adb shell dumpsys package id.dot.launcher.uitest | findstr granted`. Ini terjadi setelah pemasangan baru 28 Desember 2026 21:51, lalu izinnya diberikan lagi 29 Desember.
- Data Dot Test terpisah dari Dot Launcher, jadi build tes tidak menguji upgrade dengan data asli.
- **Dot Test adalah launcher harian pemilik** (sejak 29 Desember 2026, sengaja, karena masih sering dites). Setelah tes lewat ADB, biarkan Dot Test sebagai Home; jangan kembalikan launcher Mi. Pasang build baru dengan `adb install -r` supaya data dan izin ADB tetap ada.

```bash
BT=$ANDROID_HOME/build-tools/35.0.0; PL=$ANDROID_HOME/platforms/android-35/android.jar; O=build/test-apk
mkdir -p $O/{classes,dex,gen}
sed -e 's/<manifest /<manifest package="id.dot.launcher" android:versionCode="46" android:versionName="4.1-dev3" /' \
    -e 's/android:label="Dot Launcher"/android:label="Dot Test"/' app/src/main/AndroidManifest.xml > $O/AndroidManifest.xml
$BT/aapt2 compile --dir app/src/main/res -o $O/res.zip
$BT/aapt2 link -I $PL --manifest $O/AndroidManifest.xml --rename-manifest-package id.dot.launcher.uitest \
    -o $O/base.apk --java $O/gen $O/res.zip
javac -source 8 -target 8 -bootclasspath "$PL:$BT/core-lambda-stubs.jar" -d $O/classes $(find app/src/main/java $O/gen -name '*.java')
$BT/d8 --release --lib $PL --min-api 26 --output $O/dex $(find $O/classes -name '*.class')
cp $O/base.apk $O/unsigned.apk && (cd $O/dex && zip -q ../unsigned.apk classes.dex)
$BT/zipalign -f 4 $O/unsigned.apk $O/aligned.apk
$BT/apksigner sign --ks test.jks --ks-key-alias dottest --ks-pass file:pass --out DotLauncher-uitest.apk $O/aligned.apk
```

**Membagikan ke HP pemilik:** commit APK ke branch `apk-test` (orphan, tanpa riwayat kode), lalu kirim link raw berkode commit, misalnya `https://github.com/mygitportal/dot-launcher/raw/<commit>/DotLauncher-uitest.apk`. Link berkode commit tidak terkena cache seperti `raw/apk-test/...`. Repo publik, jadi branch itu terbuka untuk siapa pun: hapus setelah tes selesai.

```bash
APK=$(git hash-object -w DotLauncher-uitest.apk)
TREE=$(printf '100644 blob %s\tDotLauncher-uitest.apk\n' $APK | git mktree)
C=$(git commit-tree $TREE -m "Test APK")      # tambahkan -p <commit lama> kalau branch sudah ada
git push origin $C:refs/heads/apk-test
```

## 8. Alur kerja yang dipakai

1. Satu branch per fitur. Jalur yang bisa paralel dikerjakan di git worktree terpisah, lalu digabung di branch integrasi.
2. Setiap perubahan besar direview oleh peninjau independen (agen `semantic_reviewer` dengan konteks bersih). Temuan diperbaiki dengan keputusan yang ditulis eksplisit, lalu `check.sh` dijalankan ulang.
3. PR berisi ringkasan perubahan dan bagian "Validation". Selalu tulis jujur kalau belum dicoba di POCO F7.
4. Kalau PR bertumpuk, gabungkan berurutan: setiap PR diarahkan ulang ke `main` sebelum digabung.
5. Build tes dikirim ke pemilik. Pemilik mengujinya di HP, lalu membalas "merge".
6. Hasil review tersimpan di folder artifacts sesi Kiro sebelumnya, tidak di repo. Sesi baru tidak bisa membukanya; temuan yang belum diperbaiki dirangkum di bagian 11.

## 9. Preferensi pemilik

- Berbahasa Indonesia santai dan suka jawaban singkat.
- "direct link" atau "link aja" berarti: kirim link APK saja, tanpa penjelasan.
- Minta pekerjaan dikerjakan paralel kalau memungkinkan.
- Mengutamakan rasa halus (animasi, gestur). Melaporkan masalah dengan screenshot.
- Pernah meminta "skill code-review"; skill itu tidak ada, jadi dipakai peninjau independen seperti di bagian 8.

## 10. Riwayat

| Versi | Isi |
|---|---|
| 3.8 beta | Titik awal sesi ini |
| 3.9 beta | PR #1: overhaul UI dan UX (ikon vektor, panel bawah, dialog bertema, Pengaturan baru), animasi pegas, icon pack, model jam, backup, folder drawer, pencarian pintar, wallpaper dalam aplikasi, kaca Dock dan jam. PR #2: tema Kosmos tahap 1–2, edge-to-edge |
| 4.0 beta | PR #3: Kosmos tahap 3–5 dan parallax. PR #4: `MainActivity` dipecah dari 2.572 baris menjadi modul. PR #5: CI dan rilis bertanda tangan. PR #6: fondasi `HomeGrid` dan `WallpaperColors`. PR #8: empat perbaikan bug lama dan label versi dinamis. PR #9: Home grid bebas multi-halaman. PR #10: gestur kembali prediktif, getaran seragam, 120 Hz, profiler per transisi. PR #11: paket tema (Kosmos, Nebula, Mars, dan tema klasik). PR #12: warna dari foto, pratinjau langsung, cari Pengaturan. PR #13: pencarian drawer dengan shortcut, setelan, web dan Play Store, dan riwayat. PR #14: versi 4.0. PR #7: `setup-java` 6.3.0 |

| 4.1 beta | PR #16: pencarian Drawer hanya aplikasi, Dual Apps tanpa pemilih HyperOS (ADB sekali jalan), kaca jam bertema Kosmos, Nebula, Mars, swipe turun buka notifikasi, perbaikan keyboard pencarian dan ikon clone, versi 4.1 |
| 4.1.1 beta | PR #17: bar tab Drawer 36 dp, label clone "Dual", aplikasi asli di depan clone-nya, README Fitur, skrip Windows. PR #18: laporan Ukur kelancaran menghitung satu frame per vsync, baris anggaran 13,7 ms, ketuk tab tercatat |
| Berikutnya | Branch `blackhole-theme`: paket tema Black Hole, Sun dan Earth (palet, langit, kaca jam, gaya dialog). Perbaikan `SpaceBackdrop`: matahari, lubang hitam dan planet digambar dengan alpha penuh, sebelumnya ikut alpha bintang terakhir (planet Mars tembus bintang). Branch `english-ui` (di atas `blackhole-theme`): UI ikut bahasa HP, Indonesia atau Inggris (`Lang`, `LangEn`, `LangTest`; tes yang membaca kode memakai `LangTest.plain`) |

Rincian perubahan untuk pengguna ada di README, bagian "Berikutnya", "4.0 Beta" dan sebelumnya.

## 11. Masalah dan batasan yang diketahui

Belum diverifikasi di POCO F7 kecuali disebut lain.

- **Home grid**
  - Anggota folder yang aplikasinya tidak lagi bisa ditemukan tetap tersembunyi di dalam folder; tidak dipangkas otomatis.
  - Kalau aplikasi penyedia widget di-uninstall saat proses Dot mati, kartu "Widget tidak tersedia" tetap ada.
  - Sebelum layout pertama, perkiraan ukuran sel menentukan pegangan resize mana yang tampil.
  - Home grid terkunci potret. Mengganti layout saat landscape membuat activity dibuat ulang.
  - Membuka konfigurasi widget atau pemilih foto dari mode edit menutup mode edit.
- **Gestur kembali dan getaran**
  - Belum dipastikan HyperOS mengirim progres gestur kembali dan inset `systemGestures` ke aplikasi.
  - Konstanta getar API 34 di HyperOS, dan kemungkinan getaran ganda pada switch, belum dicek.
  - Slider di Pengaturan yang berada di zona gestur kembali bisa terpotong pada sensitivitas kembali tertinggi.
- **Tema dan desain**
  - Langit yang belum siap digambar di thread utama saat pertama dibutuhkan; perkiraannya satu frame panjang (20–40 ms).
  - Panel dan dialog yang sedang terbuka tetap memakai warna lama setelah warna Dari foto berubah.
  - Label switch bisa terbungkus pada ukuran teks sangat besar; "Standar" bisa terpotong pada skala font 2.0.
  - Cari Pengaturan: untuk "w" dan "wa", Warna muncul di atas Latar.
  - Reset dari layar Setup saat split screen bisa mewarnai ulang Dot yang masih tampil (spekulatif).
- **Dual Apps** (dicoba di POCO F7, HyperOS OS3.0.304, 4.1-dev2: tanpa izin, ikon asli terbuka langsung dan clone memunculkan pemilih; Pilih otomatis membuka clone tanpa pemilih terlihat; Langsung membuka clone tanpa pemilih dan tanpa menulis Settings.Secure)
  - HyperOS (`XSpaceManagerServiceImpl.checkXSpaceControl`) memunculkan pemilih "asli atau ganda" untuk setiap pembukaan dari launcher pihak ketiga ke paket yang punya clone, baik ikon asli maupun clone. Pemilik memastikan pemilih muncul untuk keduanya. Intent dengan `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` dilewatkan; itu dasar jalur ikon asli dan jalur Langsung.
  - Perlu dicek: kunci aplikasi (App Lock) HyperOS tetap muncul untuk aplikasi yang dibuka dengan flag itu.
  - Pilih otomatis tetap menjalankan XSpaceResolveActivity (memilih sendiri karena nilai 2), dan HyperOS meninggalkan notifikasi "Using dual app · Tap to change". Dot tidak bisa menghapusnya tanpa akses notifikasi; jalur Langsung tidak memunculkannya.
  - Ikon clone diambil dari profil utama (PackageManager.getActivityIcon), karena ikon clone dari HyperOS berbentuk kotak dan sudah berlencana sendiri.
  - Pilihan XSpace disimpan per nama activity di Settings.Secure (0 tanya, 1 asli, 2 ganda), tanpa nomor profil. Pilih otomatis menulis 2 sesaat dan mengembalikan nilai lama saat Dot resume. Saat split screen, Dot mungkin tidak pause, jadi pilihan bisa tetap 2 sampai Dot resume berikutnya. Kalau izin dicabut, pilihan yang menunggu tidak bisa dikembalikan; dialog menyebut jumlahnya.
  - Profil tambahan apa pun (profil kerja, Private Space) diperlakukan sama seperti Dual Apps. Pemilik tidak punya profil lain, jadi belum ditangani.
  - Diagnostik menghitung jalur ikon asli dan Langsung sebagai "fallback".
  - Jalur Langsung butuh Dot dimulai ulang setelah `hidden_api_policy` diubah (perintah `am force-stop` ada di daftar perintah).
- **Swipe turun buka notifikasi**
  - Dipastikan di POCO F7 (4.1-dev2): HyperOS 3 membuka panel notifikasi, di Grid dan Klasik.
  - Di Klasik, area tengah hanya menerima usapan saat sudah di atas scroll dan tidak di atas widget.
- **Kaca jam bertema**
  - Kontras diuji di atas warna tema dan langit; di atas Foto saya belum diuji (sama seperti kaca polos sebelumnya).
  - Bintang di area teks sangat redup; bintang terang hanya di tepi. Nebula cukup halus.
- **Umum**
  - Update 3.9 ke 4.0 dengan data asli belum dipastikan: cek favorit, Dock, folder, widget, dan migrasi ke Home grid.
  - Notifikasi aplikasi yang telat (misalnya WhatsApp) disebabkan penghemat baterai HyperOS per aplikasi, bukan Dot. Saran ke pemilik: Mulai otomatis aktif, Penghemat baterai "Tidak ada batasan", kunci aplikasi di layar aplikasi terbaru.

- **Bersihkan semua di Recents HyperOS menutup Dot** (launcher pihak ketiga, pid berganti), jadi Home mulai dingin dan scan aplikasi butuh sekitar 0,3 detik. Sejak 4.1-dev19, `ColdStart` menyimpan aplikasi Home (Dock dan foldernya, halaman Grid atau baris Klasik, 4 terakhir dibuka; maks 48) saat `onStop` ke `cacheDir/home-snapshot/`: `index` (`HomeSnapshot`, teks) dan satu PNG per ikon. Proses baru membacanya sebelum frame pertama (log "Cold start: N Home apps and M icons in X ms", 4 ms di POCO F7) sebagai `App` pengganti (`App.stub()`, tanpa ResolveInfo, tidak men-decode ikon). Scan menggantinya; tanda tangan Home menyertakan `stub()` supaya Home digambar ulang. Ikon ditulis ulang hanya kalau berubah (`Bitmap.sameAs`).

## 12. Langkah berikutnya

**Pending dari sesi 28 Desember 2026, urut:**

A. **Selesai (29 Desember 2026): bahasa Inggris dicek di HP** dengan Dot Test 4.1-dev13. Hasilnya bersih di Home, Drawer (tab muat), panel tahan ikon dan keenam halaman Pengaturan (`build\poco\en.ps1 -Step walk`: 0 baris berbahasa Indonesia dari 244), dan Cari pengaturan "dock transparency" berjalan. Tidak ada teks terpotong di Tampilan dan Home & Dock. Bahasa Indonesia dicek lewat bahasa per aplikasi (`adb shell cmd locale set-app-locales id.dot.launcher.uitest --locales in-ID`, lalu dikosongkan lagi), bukan dengan mengganti bahasa HP. Teks langsung berganti, dan "transparansi dock" tetap ditemukan. Belum dibuka di HP: Setup, Dual Apps, folder dan laporan diagnostik. Helper `en.ps1` memakai content-desc Inggris (`-Step packdlg:<Paket>:<shot>` memasang paket lalu membuka dialog Ukuran grid).
B. **Selesai: PR bahasa Inggris** #22 (https://github.com/mygitportal/dot-launcher/pull/22), base `blackhole-theme`, CI lulus. Kalau #21 di-merge dan branch-nya dihapus, GitHub memindahkan base #22 ke `main`; cek lagi CI-nya.
C. **Selesai (29 Desember 2026): merge** #21, #22 dan #23 ke `main` atas permintaan pemilik, dengan merge commit. Base #22 dan #23 dipindah ke `main` dulu. CI `main` lulus. Rilis berikutnya memuat ketiganya (langkah 2 di bawah, versionCode 27).
D. **Selesai (29 Desember 2026): tema baru di Pengaturan dan Klasik.** Dialog Ukuran grid dengan Black Hole (aksen amber), Sun (kuning) dan Earth (hijau di panel navy) rapi. Kartu pratinjau paket Black Hole dan Sun benar. Home Klasik dengan Earth menampilkan tepi Bumi dan Bulan di belakang Dock. Tidak ada perubahan kode.
G. **Model jam angkasa (29 Desember 2026)**: `ClockStyle` GALAXY=9, SATURN=10, CONSTELLATION=11, ECLIPSE=12 ("Galaksi", "Saturnus", "Rasi bintang", "Gerhana"). Masing-masing `TextClock` yang digambar sendiri (`GalaxyClock`, `SaturnClock`, `ConstellationClock`, `EclipseClock`), digambar ulang sekali semenit tanpa timer. Bentuk dan shader dibuat di `onSizeChanged`. Tidak dipakai paket tema mana pun, jadi `PackPreview` tidak menggambarnya. Dicek di POCO F7 (Dot Test 4.1-dev22, paket Sun) di halaman Jam dan di Home Grid; jam pemilik dikembalikan ke Dot matrix.
F. **Ikon drawer di Dock (29 Desember 2026)**, branch `dock-drawer-icon` (PR #23). `DrawerGlyph` menggambar tombol drawer sebagai ubin seukuran ikon aplikasi dengan sudut 0,29 dari lebarnya (diukur dari ikon HyperOS di screenshot POCO F7), gradasi warna aksen dan galaksi spiral; `DrawerGlyph.Art` dipakai Dock di Home dan pratinjau `DockPreview`. Mode Swipe up tidak punya sel di Dock: `CometDrawable`, komet kecil 30 x 22 dp, menggantikan anak panah di petunjuk di atas Dock, dan kini muncul juga saat bar pencarian Home nyala (tanpa tulisan). Pemilik menolak versi pertama yang menaruh komet sebagai sel di Dock ("sama aja pake drawer"). Belum dicek: Dock vertikal (landscape), Klasik dengan label Dock, petunjuk dengan tulisan (bar pencarian mati).
E. **Catatan terjemahan:**
   - Kunci "Aplikasi" jadi "Apps" (judul Drawer, label tombol Drawer di Dock). Kunci yang sama juga dipakai sebagai nama sementara satu ikon Home selama daftar aplikasi dimuat.
   - Dua belas terjemahan yang berbeda antar kelompok diselesaikan dengan memakai teks halaman Pengaturan. Bahasa Inggrisnya belum dibaca ulang oleh penutur asli.
   - `build\i18n\` (di-ignore git) menyimpan brief, glosarium, file pasangan per kelompok dan `merge.ps1`. Sekarang `LangEn.java` yang jadi sumbernya. Jangan jalankan `merge.ps1` lagi, karena skrip itu menimpa `LangEn.java`.

**Lainnya:**

1. **App Lock** HyperOS tidak dites; pemilik memutuskan tidak perlu.
2. **Rilis berikutnya:** naikkan versi di `app/build.gradle` dan `build-apk.sh` (versionCode 27, misalnya 4.2 karena ada tema dan bahasa baru), ubah "Berikutnya (belum dirilis)" di README menjadi nomor versi, lalu tag `v<versi>-beta`. Job "Sign APK" hanya disetujui dengan izin pemilik.
3. **Verifikasi upgrade** 3.9 ke 4.0 dengan data asli. Minta pemilik menyimpan backup dulu.
4. **Penyetelan animasi**: diukur lewat ADB di POCO F7 (Dot Test 4.1-dev3, Midnight, 28 Desember 2026). Layar bertahan di 120 Hz, frame telat 0,14% (`dumpsys gfxinfo`), frame terburuk per transisi: buka Drawer 24,6 ms, kembali ke Home 20,7 ms, ganti tab 15,8 ms, panel 27,7 ms. Kecepatan animasi tidak diubah karena tidak ada transisi yang patah-patah. Tema Kosmos dan folder belum diukur. Laporan Dot sendiri salah di HyperOS 3 (setiap frame dilaporkan dua kali, baris anggaran 4151 ms, ketuk tab tidak tercatat); diperbaiki di PR #18. Diukur ulang dengan Kosmos (4.1-dev7): frame telat 0,10 sampai 0,17% (gfxinfo), Deadline terlewat 2 dari sekitar 1320, frame terburuk per transisi 19 sampai 45 ms.
5. **Usulan lama.** Swipe turun membuka notifikasi sudah disetujui dan dibuat (`NotificationShade`, Home & Dock → Gestur Home). Kunci layar tetap tidak dibuat: `lockNow` butuh `DEVICE_POWER` (signature, tidak bisa lewat ADB); sarankan tile "Kunci layar" atau pintasan gerakan HyperOS. Catatan aslinya:
   - **Swipe turun membuka notifikasi:** izin biasa `EXPAND_STATUS_BAR` plus `StatusBarManager.expandNotificationsPanel` lewat refleksi (API tersembunyi). Opsional, mati secara default, dengan pesan kalau HyperOS menolak. Bisa berhenti bekerja setelah update.
   - **Ketuk dua kali di Home:** aksi yang bisa dipilih. Satu pilihannya kunci layar lewat Admin perangkat (`DevicePolicyManager.lockNow`): setelah itu sidik jari dan wajah tidak bisa dipakai sampai PIN dimasukkan, dan Admin harus dicabut sebelum Dot bisa di-uninstall.
   - **Shizuku** bisa melakukan keduanya tanpa kompromi sidik jari, tapi harus diaktifkan ulang setiap restart dan melanggar aturan tanpa Shizuku.
6. **Tidak akan dibuat:** titik notifikasi di ikon. Satu-satunya cara resmi adalah akses notifikasi, yang diblokir Play Protect untuk aplikasi sideload.
