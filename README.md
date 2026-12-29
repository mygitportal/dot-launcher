# Dot Launcher 4.1.1 Beta — POCO F7 / HyperOS 3

Aplikasi home screen Android native independen. Tidak menggantikan atau memodifikasi launcher sistem. Tidak membutuhkan root, ADB, Accessibility Service, QUERY_ALL_PACKAGES, izin jaringan, izin penyimpanan, akun, atau layanan eksternal.

## Fitur
- **Home**: mode Klasik (jam, Pintasan, widget, Terakhir dibuka) atau Grid bebas beberapa halaman dengan ikon, folder, widget, blok jam dan Terakhir dibuka yang bisa dipindah dan diubah ukurannya. Tahan area kosong untuk mengedit.
- **Jam**: sembilan model jam (termasuk Tebal, Orbit dan Fase bulan), dengan efek kaca yang ikut tema Kosmos, Nebula, Mars, Black Hole, Sun dan Earth.
- **Drawer**: tab Semua, Favorit, Terakhir dan Kategori; folder; lompat A–Z; pencarian khusus aplikasi yang toleran salah ketik.
- **Dock**: jumlah slot bisa diatur, folder, aksi geser per ikon, kaca dan transparansi.
- **Tampilan**: paket tema satu ketukan (Kosmos, Nebula, Mars, Black Hole, Sun, Earth, Midnight, Forest, Dot Mono, AMOLED), warna dari foto wallpaper, latar Warna tema, Langit atau Foto saya, icon pack, dan gaya gerak Lembut, Standar atau Cepat.
- **Dual Apps**: ikon asli dan clone (bertanda "Dual") terbuka tanpa pemilih HyperOS; untuk clone perlu perintah ADB sekali dari PC.
- **Gestur**: geser ke atas membuka Drawer, swipe turun membuka panel notifikasi (opsional), gestur kembali prediktif, getaran seragam, dan 120 Hz saat disentuh.
- **Data**: backup dan pulihkan ke file, cari Pengaturan, ukur kelancaran dan uji idle.
- Offline: tanpa izin Internet, iklan atau telemetry. Tanpa Accessibility, akses notifikasi, root atau Shizuku.

## Instalasi aman pada POCO F7
1. Download DotLauncher-v4.1.1-beta.apk. Instal sebagai aplikasi biasa. Jika diminta, izinkan pemasangan dari aplikasi sumber unduhan hanya selama instalasi. Jangan matikan Play Protect atau proteksi sistem.
2. Buka Dot Launcher dari launcher lama, lalu pilih Buka preview launcher. Coba drawer, search, launch app, long press pin, dan widget jika diperlukan.
3. Jika sudah nyaman, tap Jadikan Dot launcher utama; atau gunakan Settings > Apps > Default apps > Launcher / Home app. Nama menu bisa berbeda antara versi HyperOS. Coba mode navigasi 3 tombol bila gesture bawaan tidak berfungsi.
4. Untuk kembali: buka Settings > Apps > Default apps > Launcher / Home app, pilih POCO Launcher (atau System Launcher). Setelah itu uninstall Dot Launcher seperti aplikasi biasa. Tidak perlu hapus data launcher bawaan.
5. Jika launcher gagal terbuka, buka Settings lewat quick settings/notification shade, lalu pilih launcher bawaan. 

## Kompatibilitas
Compile API 35 (Android 15), target API 34 (Android 14), minimum API 26 (Android 8). APK universal Java/Dex tanpa native library. Home role dan visibility aplikasi menggunakan API Android publik. Ditujukan untuk HyperOS 3 POCO F7 dan diuji di perangkat itu. Widget Android standar dan sembunyikan aplikasi di Dot didukung. Tidak mengimplementasikan widget eksklusif POCO, icon pack proprietary, tema MIUI/HyperOS, gesture Recents/Quickstep, atau work profile; gesture navigasi sistem dapat dibatasi OEM. Jangan menganggap dukungan 120 Hz atau animasi gesture sistem tersertifikasi.

## Build dari sumber
Android Studio: buka direktori ini, install Android SDK 35, JDK 17 atau yang kompatibel dengan AGP 8.7.3, Sync Gradle; Build > Build APK(s). Tidak ada dependensi runtime pihak ketiga.
Alternatif Linux: Android SDK build-tools 35.0.0, platform android-35, JDK, zip. Jalankan build-apk.sh dengan ANDROID_HOME, DOT_KEYSTORE dan DOT_KEY_ALIAS. Script meminta password keystore saat signing. APK beta unduhan menggunakan kunci pengujian lokal; build yang lu sign sendiri mungkin perlu uninstall beta dahulu karena signature berbeda. Jangan gunakan kunci pengujian untuk distribusi publik.

## Rilis lewat GitHub Actions
CI (`.github/workflows/ci.yml`) menjalankan `scripts/check.sh` dan build APK rilis tanpa tanda tangan pada setiap push dan pull request. Release (`.github/workflows/release.yml`) memakai tiga job: build dan tes tanpa kunci, tanda tangan di environment `release` yang harus Anda setujui, lalu GitHub Release untuk tag. Kunci tidak pernah berada di mesin yang menjalankan kode repo. Release hanya untuk branch `main` atau tag `v…` yang commit-nya sudah ada di `main`; tidak pernah untuk pull request atau fork.

Jangan pernah membagikan keystore, teks base64-nya, atau password-nya, dan jangan commit keystore ke repo (`*.jks`, `*.keystore`, `*.p12` dan `*.b64` ada di `.gitignore`). Simpan cadangan keystore di tempat pribadi: tanpa kunci yang sama, APK baru tidak bisa meng-update APK lama tanpa uninstall.

**Penting sebelum rilis pertama:** pakai kunci yang sama dengan Dot yang sudah terpasang di HP. Kalau kuncinya beda, APK tidak bisa dipasang di atasnya dan uninstall menghapus dock, folder dan pengaturan. Simpan backup dulu lewat Pengaturan → Aplikasi & data → Simpan backup.

1. Ubah keystore menjadi teks base64 dan simpan di luar folder repo:
   - Linux atau Termux: `base64 -w0 kunci.jks > ~/kunci.b64`
   - macOS: `base64 -i kunci.jks -o ~/kunci.b64`
   - Windows (Command Prompt, bukan PowerShell): `certutil -encode kunci.jks %USERPROFILE%\kunci.b64`. Baris `-----BEGIN CERTIFICATE-----` dan `-----END CERTIFICATE-----` boleh ikut disalin.
2. Buat environment: Settings → Environments → New environment, beri nama `release`.
   - Centang **Required reviewers** dan pilih akun Anda sendiri, supaya setiap tanda tangan menunggu persetujuan Anda.
   - Di **Deployment branches and tags** pilih *Selected branches and tags*, lalu tambahkan branch `main` dan tag `v*`.
   - Di bagian **Environment secrets** tambahkan:
     - `DOT_KEYSTORE_BASE64`: seluruh isi `kunci.b64`.
     - `DOT_KEYSTORE_PASSWORD`: password keystore.
     - `DOT_KEY_ALIAS`: alias kunci (lihat dengan `keytool -list -keystore kunci.jks`).
     - `DOT_KEY_PASSWORD`: opsional, hanya jika password kunci berbeda.

   Jangan simpan keempatnya sebagai *repository secret*: secret repo bisa dibaca workflow dari branch mana pun. Setelah selesai, hapus `kunci.b64` dan bersihkan riwayat clipboard keyboard (misalnya Gboard) serta sinkronisasi clipboard antar perangkat.
3. Lindungi tag dan `main`: Settings → Rules → Rulesets.
   - Tag ruleset untuk `v*`: batasi pembuatan, perubahan dan penghapusan tag hanya untuk Anda.
   - Branch ruleset untuk `main`: wajib lewat pull request.
4. Rilis pertama: buka tab Actions → Release → Run workflow, pilih branch `main`, lalu Run workflow. Saat job *Sign APK* menunggu, buka run itu dan tekan **Review deployments → Approve**. Setelah selesai, unduh `DotLauncher-v<versi>-<commit>.apk` dari bagian Artifacts (harus login GitHub). Ringkasan run menampilkan SHA-256 sertifikat. Simpan nilai itu sebagai *repository variable* `DOT_CERT_SHA256` (Settings → Secrets and variables → Actions → Variables), supaya rilis berikutnya gagal kalau tidak sengaja memakai kunci lain.
5. Rilis publik lewat tag: naikkan `versionName` dan `versionCode` di `app/build.gradle` dan di baris manifest `build-apk.sh`, gabungkan ke `main`, lalu buat tag `v<versionName>` atau `v<versionName>-<akhiran>` (misalnya `v4.0` atau `v4.0-beta1`) pada commit di `main`. Dari HP tanpa git: Releases → Draft a new release → buat tag baru → Publish release. Tag dengan akhiran (`-beta1`, `-rc1`, `-uitest`) ditandai pre-release. Setelah Anda menyetujui tanda tangan, APK `DotLauncher-<tag>.apk` dilampirkan ke rilis.

Di komputer sendiri, `scripts/check.sh` (output di `build/check`) berjalan tanpa kunci, dan `DOT_UNSIGNED_ONLY=1 ./build-apk.sh` membuat APK rilis tanpa tanda tangan. `build-apk.sh` tetap meminta password. Untuk tanpa prompt, ketik `read -rs DOT_KEYSTORE_PASSWORD; export DOT_KEYSTORE_PASSWORD` supaya password tidak masuk riwayat shell, lalu `unset DOT_KEYSTORE_PASSWORD` setelah selesai.

## Perubahan 1.1
Layar setup terpisah dari Home activity, theme opaque dan penanganan system bars normal untuk startup. Wallpaper tidak aktif secara default; dapat diaktifkan melalui pengaturan Dot. Jika home gagal dimuat, detail exception ditampilkan dan dapat disalin. APK menggunakan sertifikat yang sama dengan v1.0 sehingga dapat di-update. Penyebab crash HyperOS v1.0 belum diketahui tanpa log perangkat.

## Perubahan 1.2
- Screenshot POCO F7 v1.1 menunjukkan home dan app drawer saling bertumpuk. Mode wallpaper sistem/transparan dinonaktifkan; root diganti secara atomik dan setiap screen memakai background opak, tanpa animasi window.
- 293 aplikasi pada perangkat pengguna: cache bitmap ikon maksimal 24 MiB; decode/rasterisasi 2 worker di luar UI, placeholder sementara, GridView mendaur ulang view, dan daftar aplikasi di-refresh saat perubahan paket atau interval 3 menit.
- Android API 35 compile / target 34; belum ada benchmark FPS atau pengujian runtime v1.2 pada HyperOS.
- Beta v1.2 menggunakan sertifikat baru karena sertifikat penandatangan v1.1 tidak tersedia. Pilih POCO Launcher dulu, uninstall Dot 1.1 (hanya data/preferensi Dot), lalu install 1.2. Backup private signing disimpan terpisah untuk pembaruan berikutnya. Jangan share kunci beta.

## Redesign 2.0
- Tema Midnight dan Forest, jam/tanggal dalam card, area pintasan, riwayat lokal dan dock.
- Drawer dengan filter Semua/Favorit/Terakhir, pencarian di bawah untuk penggunaan satu tangan, clear search, fast-scroll alphabet native.
- Pengaturan launcher terpisah dengan pilihan tema, grid, label, reset favorit, hapus riwayat, dan navigasi kembali.
- Mode opak dan cache ikon async 24 MiB dipertahankan. Tidak menggunakan usage access; riwayat hanya aplikasi yang diluncurkan melalui Dot.
- APK 2.0 memakai sertifikat yang sama seperti 1.2, dapat di-update langsung dari 1.2. Dari versi 1.1 masih perlu uninstall sekali setelah beralih ke POCO Launcher.
- Build, signature, package, dan pemeriksaan statis lulus; belum diuji secara fisik pada F7.

## Native integrations 2.1
- Peluncuran app melalui LauncherApps.startMainActivity dengan batas sumber ikon dan fallback Intent MAIN. Home/Setup milik Dot dikecualikan dari Recents. Ini tidak mengganti Quickstep milik HyperOS atau mengubah thumbnail aplikasi lain.
- Widget Android satu slot: Settings > Aplikasi > Widget home, pilih provider, setujui dialog sistem bila diminta, jalankan konfigurasi jika diperlukan. Tinggi 120/180/240 dp; hapus widget hanya menghapus binding instance Dot. Deklarasi BIND_APPWIDGET tidak memberikan privilege sistem; Android mengontrol binding. Beberapa provider OEM bisa menolak.
- Shortcut publik dari aplikasi bila Dot memegang role Home; menu long-press aplikasi, sembunyikan dari Dot (bukan penguncian Android), pulihkan via Settings, pindah favorit ke kiri/kanan.
- Source original menggunakan pola API publik, bukan copy Quickstep, bukan fork Lawnchair. Referensi: AOSP Launcher3 ActivityContext https://android.googlesource.com/platform/packages/apps/Launcher3/+/refs/heads/main/src/com/android/launcher3/views/ActivityContext.java ; Android widget host https://developer.android.com/develop/ui/views/appwidgets/host ; Android LauncherApps https://developer.android.com/reference/android/content/pm/LauncherApps .
- APK signature sama dengan v1.2/v2.0. Belum diuji di HyperOS fisik.

## Performance pass 2.2
- Single opaque frame host; Home and Drawer views stay cached and only one child is attached. Disable crossfade/translucency. Theme/grid/widget changes invalidate the appropriate view.
- Rebuild pinned/recent rows only when content identity changes. Reuse adapter item views and avoid redundant text/bitmap/layout updates.
- Bounded worker queue, cancel queued icon jobs for recycled views, invalidate cache per changed app package, preserve 24 MiB bitmap cache.
- Native FrameMetrics capture: Settings > Ukur kelancaran 20 detik. During the capture, open Home/Drawer repeatedly and scroll; Settings > Hasil pengukuran > Salin. Reports frame-duration P50/P95, thresholds 8.33/16.67/33.33 ms, dropped callbacks, view builds, app scans and cache counters. This measures only the Dot window, not overall FPS, system Recents or apps outside Dot. No telemetry.
- Six standalone FrameStats JVM checks passed, plus native build/signature, source and artifact static checks. Runtime/UI benchmark on F7 remains unverified. No HyperGesture integration, Accessibility, root, ADB or new permissions.
- Update directly from 2.1/2.0/1.2: same beta signing certificate.

## Refined performance 2.3
- Search: Unicode normalization, accent-insensitive, multiple tokens in any order, initials (e.g. GD for Google Drive), exact-name and prefix ranking before package matches. Filter state and hidden apps respected. No auto-launch when multiple results match.
- App model key and search index precomputed during background scan; constant-time key lookup, deterministic order for matching app labels. Package change broadcasts coalesced for 350 ms; background scans deferred until visible. Home role checks cached within a foreground session.
- Adaptive bitmap LRU limit 8–24 MiB based on Android memory class/low-RAM flag; existing rendered tiles keep bitmap after eviction until recycled or invalidated. Bounded workers time out when idle, memory trim callback shrinks cache. No claim of total process RAM cap.
- Native app launch source remains attached during transition; home shown on returning to Dot. Native touch ripple and multi-touch guard. Scroll gestures over widget/scrollable home content are not treated as drawer swipes.
- FrameMetrics report includes scan time, cache reuse and trim counts.
- 16 SearchIndex tests + 6 FrameStats tests passed on JVM. Build, manifest, alignment and signature matched v2.2. Device UI, animation, widget providers and real frame performance still require POCO F7 testing.
- References: Android memory https://developer.android.com/topic/performance/memory/manage-app-memory ; ComponentCallbacks2 https://developer.android.com/reference/android/content/ComponentCallbacks2 .
- Update directly over v1.2–v2.2; no new permissions or HyperGesture.

## Smoke test on physical F7
1. Install over v2.2; verify Home opens and favorites/hidden/theme/widget preserved.
2. Open drawer, scroll top to bottom and back; search exact label, package, two-word partials. Tap app then Home; verify source/icon and recents.
3. Switch Home/Drawer repeatedly, long-press favorites, test Widget scroll and quick swipe outside scroll area. Test settings back.
4. Run Settings > Ukur kelancaran 20 detik; repeat same scroll/toggle sequence used on v2.2. Copy report via Hasil pengukuran. Compare P50/P95, rebuild counts, cache misses, not FPS claims.
5. If app fails, switch to stock POCO launcher from Android settings. Use setup app's error details when available.

## Fluid motion 2.4
- Home upward and drawer downward gestures track finger with a bounded continuous resistance curve. Drawer close gestures work in the header or at the top of the idle list (except fast-scroll edge). Scroll and widget regions keep their normal interactions. Native fling is retained; wrong-direction, horizontal, tiny, multitouch and long-press gestures are rejected.
- A short directional flick or longer swipe commits. Partial swipes settle back over 165 ms. Incoming Home/Drawer content translates over 185 ms using easing. Only one opaque screen is attached; no crossfade, blur, screenshot or extra full-screen layer. System Home return and keyboard search use immediate layout switching to avoid competing animations. No forced 120 Hz display mode.
- Settings > Tampilan > Kurangi animasi launcher disables custom transitions and finger-tracking motion; honors Android animator-disabled setting too. Touch actions stay available. Layout callbacks, gesture tracking and animations reset on pause/new intent.
- Profiler adds transitions, settles, accepted swipes. 22 MotionPolicy, 16 SearchIndex, 6 FrameStats JVM tests pass (44 total). Match signing cert and no new permissions. No physical POCO F7 runtime test or claim of actual 120 Hz.
- Smoke: repeatedly open drawer by swipe, cancel partial swipe, fling up, swipe down from top of list, scroll list while not at top, drag fast-scroll edge, open/return from app, test keyboard, long press and multitouch. Compare both motion modes. Report p50/p95 frame times from Settings > Ukur kelancaran 20 detik. System gesture navigation and Recents remain OEM-controlled.

## Personalize 2.5 — UI/UX audit
- Drawer: swipe left to Semua → Favorit → Terakhir; swipe right reverses. No wrap at edges; partial swipes settle; tap tabs still works. Horizontal motion locks separately from vertical fling/screen gesture, search text and fast-scroll edge are excluded. Only the drawer page translates (including empty state). Per-tab scroll position is saved while query is empty, restored with valid bounds. Search remains consistent across tabs and theme/column changes.
- Settings > Home: independently hide Pintasan and Terakhir Dibuka. Dock, favorite data, and drawer history remain; hidden rows are not inflated. Hapus riwayat has a confirmation, and only clears Dot's local history.
- Settings > Tampilan > Dot Mono · Nothing-inspired: original black/gray/white palette, red accent, original 5×7 dot clock (uses Android TextClock time and accessibility), optional grayscale icons using a color filter, no Nothing OS assets or proprietary icon packs. Original Midnight and Forest remain, previous preference migrated.
- UI audit fixes: tab buttons and search-clear have 48 dp touch areas, clearer home links, expanded font-aware tile heights, selected tabs have accessible names, informative empty states for search/favorites/recents, retained settings scroll on theme or grid changes. Color contrast checked at 4.5:1 for normal text in each palette. Main screens remain opaque.
- Validation: 41 model/contrast/gesture checks, 22 vertical motion, 16 search, 6 frame stats = 85 JVM checks. APK compile, manifest, alignment, cert match. Not a physical device UI or performance test.
- Manual smoke on F7: upgrade without clearing data; swipe left/right from drawer grid and header, at edges and with filters/search/empty lists; vertical scroll while mid-list; fling and fast scroll; long press; test both home toggles independently and together; dock stays accessible; enable Dot Mono and switch grayscale; rotate device / large font settings (portrait launcher); back from Settings retains tab. Compare FrameMetrics in same usage pattern.

## Drawer control 2.6
- Settings > Laci aplikasi > Cara membuka drawer: Swipe up (nonclickable swipe hint only), Tombol drawer di dock (center 3×3 glyph, swipe-up disabled), or both. Default both for existing installations; all four favorite dock slots retained. Drawer-down and horizontal tab gestures remain available. Accessibility action and Settings > Buka laci sekarang provide fallback; explicit search/shortcuts still open their corresponding view.
- Settings > Pencarian: Home and Drawer search bars independently toggleable. A disabled Home bar is not inflated. Disabled Drawer bar and its spacer are GONE, leaving more grid height. Home search still works in a temporary session if the regular Drawer search bar is hidden; normal drawer re-entry clears the hidden query and dismisses keyboard. Both off means no normal search bar.
- Original implementation inspired by Lawnchair's separate dock and drawer search settings, documented at https://github.com/LawnchairLauncher/docs/blob/main/help/core-features/search.md . No code was copied and no OEM privileges added.
- Test matrix: all 3 access modes × Home search on/off × Drawer search on/off; app dock favorites preserved, open drawer via chosen entry, swipe down/left/right, search temporary session and return, both search bars off and recovery through Settings. Actual UI/runtime tests require device.
- 21 DrawerAccess + 85 prior JVM tests = 106 checks; build and signature match 2.5. No new permission.

## Native-only rollback 2.8
- The user reported that Play Protect blocked v2.7. This release withdraws 2.7 completely and restores the known v2.6 source with a newer version number. The panel gesture service, its manifest entry, settings, resources, code and tests are absent. No Accessibility service, notification listener, overlay, Internet permission, root, ADB, hidden API calls or system security changes. App identity, target SDK, signing certificate and data keys remain unchanged.
- All 2.6 options remain: tabs/swipe, configurable drawer button and search bars, home modules, themes and profiler. System notifications and Control Center must be opened using the device's standard status-bar gesture; the Home swipe-down feature is withdrawn rather than bypassing system security.
- 106 prior JVM checks, compile, DEX and signature checked. No claim of Google Play Protect approval. If Play Protect blocks this package too, leave protection on, stop installation and share the exact warning so the developer can evaluate the proper review/appeal route.
- Google's Enhanced Fraud Protection in Indonesia can block sideloaded applications requesting sensitive permissions: https://blog.google/intl/id-id/products/platforms/bersinergi-untuk-membangun-ketahanan-siber-secara-komprehensif-dan-ruang-digital-indonesia-yang-lebih-aman/ . Exact classification of the user's v2.7 block remains unknown.

## Native Studio 2.9
- App launch: cached public LauncherApps service; actual clicked icon bounds for the OS transition; explicit MAIN fallback on OEM rejection; avoid needless keyboard IPC when no text editor focused; duplicate same-app taps within 350 ms suppressed; no recent-history write/rebuild if app already most recent. No forced animation, refresh rate, Quickstep or privileges. Dispatch latency and native/fallback/fail counts are measurable in Settings > Sistem & performa > Statistik buka aplikasi; they are not target-app cold-start times.
- Icon cache: on normal-memory devices with a sufficient Android heap class, cap grows from 24 to 32 MiB; low-memory devices remain limited. On UI hide keep 3/4 cache; background pressure trims more. The actual effect must be measured on the F7, not assumed.
- Settings hub: Home & Dock, App Drawer, Tampilan, Aplikasi & data, Sistem & performa. Consistent section cards, direct controls, theme swatches, drill-down back navigation and preserved scroll on visual changes.
- Drawer: All always present; independent Favorite, Recent and Category toggles. Swipe skips hidden tabs and clamps at edges. Category picker shows counts using Android ApplicationInfo metadata (undefined goes to Other); long press app > Ubah kategori allows local manual classification, with reset. No app data read and no permission added. Category selection persists and respects search and hidden apps.
- Home and Drawer docks share first four favorites. Drawer dock is optional (default ON), long press available, hides while IME visible on Android 11+ to preserve grid height. Home dock retains configurable drawer entry.
- Frame profiler: actual per-frame deadline comparison on API 31+, first draw excluded from deadline count, P95 layout/draw/GPU where available. Fixed 20 second callback acceptance window. Not actual screen FPS; phases overlap.
- HyperOS: keep one opaque home surface, public Android APIs, target 34 / compile 35 unchanged, system Recents and status bar remain OEM-controlled. No Accessibility service, network, overlay, hidden API or root. No guarantee of Play Protect installation, specific Xiaomi animations, refresh rate or device runtime compatibility.
- Validation: 30 new model/metrics tests +106 prior JVM checks =136. Built and checked manifest, DEX, alignment, same signature. Manual smoke: F7 install with Play Protect active, open multiple apps from Home/Drawer/Dock, native fallback, drawer categories and overrides, turn each tab off/on (All remains), test swipe skipping, home/drawer dock sync, search/IME, settings back and theme switching, hidden apps and widgets, report profiler.
- Android references: https://developer.android.com/reference/android/content/pm/LauncherApps ; https://developer.android.com/reference/android/content/pm/ApplicationInfo ; https://developer.android.com/reference/android/view/FrameMetrics .

## Clean drawer 3.0
- Corrected the dock scope: dock is only on Home, including its configurable center drawer button. The drawer dock and its setting are removed; favorites and other preferences unchanged.
- Removed native interactive fast-scroll overlay (which can take touches near the rightmost app column). GridView has both native fast scrolling and native vertical scrollbar disabled. In its place a passive 2 dp painted indicator occupies a separate 5 dp strip outside the grid, no touch handling, no overlay on app icons. Scroll progress is approximate from visible rows/items; native GridView scroll/fling retained.
- A–Z in Drawer header opens a letter selector using normalized alphabetic sections for All, Favorites and Categories with empty query. Recent is ordered by recency, so A–Z is hidden there and during active search. No large edge hit area; swipe tab edge exclusion reduced to actual rail width.
- 13 ScrollProgress +136 previous JVM checks =149. Static APK check confirms fast scrolling false, no accessibility service/new permission; physical verification required for rightmost icon taps/long press, scrolling/fling, A–Z, theme and 4/5 column layouts. No Play Protect bypass.

## Independent Dock 3.1
- Home Dock has four persistent slots independent of Favorites. On first upgrade seed from the prior first four favorites (without deleting any favorite). Empty slots remain empty; dock order, adding/removing and reset favorites are independent. Home shortcuts avoid duplicating current dock apps, while the Favorites tab still contains every favorite. Additions/removals never uninstall apps.
- Explicit DOCK label above the bottom bar with Kelola. Empty slot opens app picker. Settings > Home & Dock > Kelola aplikasi Dock. Long-press any drawer/home app to add to Dock, or remove/move existing Dock item; a full dock prompts to select/confirm replacement. Dragging an already docked app swaps occupied target or moves to empty.
- Drawer drag: hold app until long-press, then move finger (do not release). Starts Android View.startDragAndDrop with no global flags and empty clip payload; local state contains only the selected component key. The persistent screen host is the source and drop target. Home is displayed, native icon drag shadow follows touch, eligible slots highlight. Release on one of four slots. Occupied slot for a new app prompts replacement; center drawer button is not a slot. Drop outside cancels and returns to Drawer. Long-press then release without moving opens menu. Multi-touch and lifecycle changes clear held state. No service, permissions, overlay window, or root.
- 25 new DockModel checks +149 prior JVM checks =174. Verified compile, manifest, DEX, alignment and same signature. Drag/drop motion, hover, cancel and exact Home target behavior require physical F7 runtime smoke test; no claim that JVM checks validate Android touch delivery.
- Smoke: upgrade, confirm old first four dock apps and favorites remain; add an app via long press menu, fill all four, replace with confirmation, swap via drag from drawer, drag to blank slot, drag outside dock, remove from dock without removing favorite, long-press without movement, check settings, drawer scroll/gesture. Keep Play Protect enabled.

## Dock UX 3.2 and profile-aware apps
- Based on the user's dock design UX: default 5 independently persisted slots, configurable 4–6 on phones, 7/9 on sufficiently wide screens. Preserve hidden slots when width/count decreases; never auto-reorder. Existing four slots migrate intact. Portrait dock bottom, 16dp horizontal margins, 28dp corner radius, 80dp without labels (default), 96dp with labels; 52dp icons when space permits, shrink to preserve touch cells. Use an opaque 80% blend of theme panel and background to avoid ghost/translucency. Optional search below dock (56dp), optional drawer button outside slots. Tablet centered with width caps; phone landscape vertical dock right/left setting. Activity can recreate on rotation and restore slots.
- Tap opens, press scale 0.92 / 100ms ripple; hold then move for native local drag, release for menu. Drop app on icon creates/adds folder (max 16), drop outside occupied icon rejects rather than silently replacing. Explicit management can replace with confirmation. Folder open/rename/remove members/delete shortcut. Empty slots dashed only in edit mode. Custom accessibility actions move slots without drag; labels ellipsize and position spoken. Reorder uses 200ms easing; drawer incoming settles over 300ms with small overshoot; Android disabled animations respected. Individual secondary swipe-up action opt-in and configured per icon, separate from drawer swipe.
- Uninstall broadcasts clear only affected primary-profile shortcuts/folder members without shifting others. Replacement state grays icon and adds indeterminate indicator, not a fabricated install percentage. No notification badge: real notification status would require sensitive Notification access, deliberately excluded after Play Protect blocked v2.7. No wallpaper access; dark opaque theme surface uses existing palette.
- Dual Apps / profiles: use public LauncherApps.getProfiles and getActivityList for profiles explicitly exposed to launcher; primary component keys unchanged, additional keys use component + stable user serial. Badged app icons and P mark/label for additional profile; launch and shortcut/details route to that user, never fallback to primary for profile entries. Profile package changes invalidate scan. No root, hidden-profile permission, Accessibility, cross-user privilege or hidden APIs. Android/HyperOS may not expose Xiaomi Dual Apps; System & performance > Diagnostics reports visible profiles, profile apps and failures. Xiaomi describes Dual apps as managed-profile based: https://www.mi.com/global/support/article/KA-12531/ ; Android docs https://developer.android.com/reference/android/content/pm/LauncherApps .
- 26 new DockUx32 checks +174 prior checks =200 JVM checks. Build/manifest/DEX/signature checked. Exact UI/gestures, tablet/landscape/RTL/font-scale behavior, Dual Apps visibility and Play Protect require physical testing. Tests do not certify notification badges, target app startup time, or 120 FPS.

## Integrated drawer button 3.3
- Screenshot feedback: drawer button mistakenly stood alone below the Dock, consuming a full 56dp row even with search disabled. Integrate the nine-dot button into the Dock alongside app/folder cells whenever Button or Both mode is selected. Swipe-only hides it. Button is an extra action cell, not a stored app slot, and cannot receive app/folder drops.
- Maintain stable app slots, including visually empty cells outside edit mode; do not auto-reorder. On narrow/landscape layouts reserve space for the drawer button and adapt visible slot count (stored hidden positions retained) and icon size. Search below Dock remains a separate optional row; no empty button row when search is off.
- 13 new DockButton checks +200 previous JVM checks =213. Build, manifest, DEX, certificate match; physical check on F7 for button position, accessibility and touch targets, drag/drop around dedicated button, 4/5/6 slots, landscape and search state.

## Minimal dock 3.4
- Remove Home dock header entirely, including DOCK / Kelola / Selesai and landscape Edit label; no replacement text occupies layout.
- Edit remains available through Settings > Home & Dock > Edit Dock di Home, long press dock background, or long press dock app > Edit Dock. Press Back or leave Home to exit edit. Explicit Kelola aplikasi Dock is still available in Settings. Drag/drop and empty slot behavior retained.
- Existing dock slots, icons, drawer button, Home search and preferences unchanged. 213 previous JVM checks plus static assertions that header view is absent and edit route exists. Physical layout test on F7 pending, no new permissions or service.

## Home minimal 3.5
- Tahan area kosong Home, jam, atau tulisan dot. untuk langsung membuka Pengaturan launcher. Tombol roda gigi di Home dan Drawer dihapus.
- Long press ikon aplikasi tetap membuka menu ikon; tahan area Dock untuk edit Dock. Swipe tetap mengikuti pengaturan lama; pelepasan jari setelah membuka pengaturan tidak menekan kontrol di halaman baru.
- Akses pengaturan melalui TalkBack: fokus pada tulisan dot. lalu gunakan aksi tekan lama.
- Tidak ada ADB, Shizuku, Accessibility Service atau izin baru.

## Customization & stability 3.6
- Home & Dock: opsi sembunyikan jam dan tanggal. App Drawer: ukuran ikon kecil/normal/besar dan label independen. Tampilan: AMOLED Pure Black.
- Aplikasi & data: berhenti merekam riwayat pembukaan aplikasi, hapus riwayat terpisah, bersihkan cache ikon tanpa reset layout.
- Katalog aplikasi mempertahankan daftar terakhir saat scan gagal, retry terbatas dengan jeda, fallback label paket bila label aplikasi gagal. Pekerjaan refresh terjadwal dihentikan saat Activity pause. Reset dari Setup memuat ulang state launcher saat kembali.
- Tidak ada izin baru. Uji fisik pada HyperOS belum dilakukan.

## Battery optimization 3.7
- Scan fallback hanya saat resume/event, 10 menit (normal) atau 30 menit (Hemat ekstra/Battery Saver Android). Event paket tetap menandai katalog kotor. Scan berhenti secara kooperatif saat Activity pause, tanpa membuang katalog sebelumnya.
- Antrean decode ikon dibatalkan saat pause, permintaan surface lama dilepas, ikon siap tetap di-cache; hanya ikon belum siap pada surface aktif dimuat kembali. Tidak memangkas cache karena UI_HIDDEN biasa, hanya saat tekanan memori nyata.
- Settings → Sistem & performa → Baterai: Hemat ekstra mematikan animasi Dot tanpa memaksa refresh rate atau mengubah pengaturan sistem. Battery Saver sistem dibaca saat resume.
- Uji idle 60 detik adalah pengukuran CPU proses, scan, decode; sentuhan atau pause membatalkan. Tidak mengukur energi/mAh. Profiler frame berhenti ketika pause.
- Tidak ada foreground service, wakelock, alarm/background job, jaringan, ataupun izin baru. Uji baterai fisik diperlukan; tidak mengklaim penghematan persentase.

## Widget search 3.8
- Settings → Aplikasi & data → Widget Home: pilihan widget dalam daftar native dengan pencarian nama widget, nama aplikasi dan package. Hasil terfilter langsung, jumlah hasil, kosong, dan tombol hapus pencarian.
- Pilihan widget disimpan bersama identitas provider agar klik tetap benar setelah filter. Binding dan konfigurasi menggunakan persetujuan Android seperti sebelumnya. Tidak ada izin baru atau preview yang berat.

## 3.9 Beta — UI/UX overhaul
- Sistem desain: radius 12/16/24 dp, skala teks konsisten, target sentuh minimal 48 dp. Glyph Unicode (⌕ ‹ › × ▾ ● ○ ⌂ ▦ ◐ ◇ ⚙) diganti ikon vektor sendiri agar tidak bergantung pada font OEM HyperOS.
- Home: jam tanpa kartu berbingkai (64 sp), wordmark dot. dengan titik aksen, subjudul PERSONAL LAUNCHER dihapus. Banner "Jadikan utama" lebih ringkas. Header Widget/Pintasan/Terakhir dibuka seragam. Slot favorit kosong memakai lingkaran putus-putus. Indikator update Dock memakai progress native.
- Drawer: tab sebagai segmented control, pemilih kategori dengan ikon, tombol hapus pencarian hanya muncul saat ada teks. Kotak pencarian yang sama dipakai di Drawer, pemilih widget dan pemilih aplikasi.
- Bottom sheet menggantikan daftar dialog panjang: menu tahan ikon (header ikon + Buka, aksi cepat Favorit/Dock/Info/Sembunyikan, lalu aksi lain), folder Dock (grid ikon), A–Z (grid huruf), dan pemilih aplikasi Dock / swipe up (dengan ikon dan pencarian, sebelumnya daftar nama ±300 baris).
- Pengaturan: hub dengan ikon, baris dan switch (thumb + track) mengikuti tema, pratinjau tema menampilkan warna surface/card/aksen, kolom grid sebagai segmented control. Semua AlertDialog memakai gaya per tema.
- Setup: mengikuti tema tersimpan, langkah 1-2-3, tombol konsisten.
- Perilaku, preferensi, gesture, drag & drop Dock, dan izin tidak berubah. 68 pemeriksaan UiOverhaul + 271 pemeriksaan JVM sebelumnya lulus; compile + DEX lulus. Belum diuji pada perangkat fisik.
- Perbaikan hasil review: A–Z mencari huruf saat diketuk; baris, tombol dan banner mengikuti skala font; aksi cepat menjadi 2×2 bila label tidak muat; sheet lebih tinggi di landscape, punya judul untuk TalkBack dan tombol Tutup; tombol cari di pemilih aplikasi menutup keyboard; ikon di sheet dimuat ulang setelah paket berubah; layar Setup mengikuti pergantian tema dan reset.

## 3.9 Beta — fitur baru
- Animasi spring (SpringCurve) untuk perpindahan Home/Drawer, tab, urutan Dock dan bottom sheet; kecepatan jari diteruskan. Sheet bisa digeser turun untuk menutup. Jarak ikut jari diperbesar dari 56 ke 120 dp.
- Tekan ikon mengecil; tahan ikon terangkat; bayangan drag diperbesar; slot Dock tujuan membesar dengan haptic.
- Icon pack format Nova/ADW (appfilter.xml, iconback/iconmask/iconupon/scale). Pilih di Pengaturan > Tampilan > Icon pack. Tanpa izin baru; hanya query intent icon pack.
- Drawer disiapkan saat idle agar geser pertama tidak membangun layout. Opsi "Gerakan halus" meminta refresh rate tertinggi hanya saat disentuh, nonaktif saat hemat baterai.
- Belum diukur di perangkat; tidak ada klaim penghematan baterai.
- Model jam: halaman Pengaturan > Jam dengan 7 model (Klasik, Tebal, Bertumpuk, Tengah tipis, Dot matrix, Analog, Ringkas) dan pratinjau. Tanpa timer tambahan; jam diperbarui per menit.
- Backup/restore pengaturan lewat pemilih file Android (tanpa izin penyimpanan), maksimal 4 shortcut aplikasi langsung di panel tahan ikon, dan kalkulator offline di pencarian drawer.
- Folder di drawer: tampil di tab Semua; isinya disembunyikan dari daftar tetapi tetap bisa dicari. Buat lewat tahan ikon > Masukkan ke folder. Ikut dalam backup.
- Tampilan folder baru: kartu di tengah yang membesar dari ikon, nama bisa diedit langsung, pilih banyak aplikasi sekaligus, ikon folder dengan "+N". Berlaku untuk folder drawer dan Dock.
- Pencarian: toleran salah ketik, singkatan (wa, ig, yt), sinonim Indonesia/Inggris (kamera, pengaturan, galeri), mengabaikan spasi dan tanda baca, aplikasi yang baru dipakai diurutkan dulu; tombol cari di keyboard membuka hasil teratas.
- Wallpaper di dalam Dot: pilih gambar dari galeri (Pengaturan > Tampilan > Wallpaper) lewat pemilih file Android tanpa izin baru. Gambar dipotong sesuai layar dan disalin ke penyimpanan privat Dot; kegelapan 0-80% dan opsi tampil di Drawer. Hanya satu layar terpasang dan latar digambar oleh host, bukan jendela transparan, sehingga bug tumpang tindih v1.1 tidak kembali. Wallpaper sistem/live wallpaper tidak dipakai.
- Dock: pengaturan transparansi 0-100% dan efek kaca. Jam: efek kaca. Kaca memakai salinan wallpaper yang diburamkan sekali, tanpa biaya saat idle. Pencarian drawer direset saat keluar dari drawer atau membuka aplikasi. Posisi panah petunjuk swipe diperbaiki.
- Perbaikan hasil review: restore memvalidasi isi file dulu dan hanya mengganti pengaturan yang ada di file; gambar sangat lebar dibatasi saat decode; wallpaper lama aman jika penyimpanan gagal; folder dibersihkan dari aplikasi yang sudah dihapus; file backup dan gambar diproses di thread terpisah; slider tersimpan lewat TalkBack/keyboard; dan perbaikan kecil lain.
- Tema Kosmos (biru angkasa) dengan latar bintang dan nebula yang digambar sekali lewat kode, serta model jam Orbit dan Fase bulan. Fase bulan dihitung offline dari rata-rata siklus sinodis sehingga bisa meleset hampir satu hari. Tanpa animasi yang berjalan terus, tanpa aset eksternal, tanpa izin baru.
- Wallpaper dan latar Kosmos tembus ke belakang bar status dan navigasi (edge-to-edge); petunjuk "Geser ke atas" pindah ke atas Dock.
- Pengujian 3.9 beta: dicoba pengguna di POCO F7 sebagai build terpisah "Dot Test" (paket id.dot.launcher.uitest). Upgrade langsung dari 3.8 dengan data lama belum diuji. JVM test dan compile/DEX lulus.

## Kosmos tahap 3–5 (4.0 Beta)
- Tema Kosmos: Dock bertepi cahaya biru, garis orbit tipis di langit, slot kosong berupa bintang, folder Drawer berbentuk planet bercincin (folder Dock berupa planet), dan A–Z sebagai rasi bintang.
- Drawer Kosmos terbuka sambil naik dan membesar sedikit. Parallax latar (semua tema dengan wallpaper atau langit Kosmos): latar bergeser seperempat kecepatan layar, hanya saat disentuh atau animasi; bisa dimatikan di Tampilan > Gerakan. Tanpa animasi berjalan terus dan tanpa izin baru.

## 4.0 Beta
- **Home grid bebas** (Pengaturan → Home & Dock → Tata letak Home): beberapa halaman dengan geser kiri-kanan dan titik halaman, ikon, folder, banyak widget, blok Jam dan Terakhir dibuka yang bisa dipindah dan diubah ukurannya. Tahan area kosong untuk mode edit (Widget, Wallpaper, Pengaturan, Selesai), tahan lalu seret untuk memindah, taruh aplikasi di atas aplikasi untuk membuat folder, tahan di tepi layar 0,6 detik untuk pindah halaman. Ukuran grid 4–6 kolom × 5–8 baris. Home grid terkunci potret.
- Mode **Klasik** tetap ada dan tidak berubah. Pindah ke Grid memakai tata letak lama (Pintasan, jam, widget, Terakhir dibuka) tanpa mengubah data Klasik, jadi bisa kembali kapan saja.
- Aplikasi yang ganti ikon lewat alias (misalnya Telegram) tetap di tempatnya; aplikasi yang tidak tersedia tampil sebagai ikon "?" dengan pilihan Ganti atau Hapus. Widget aplikasi yang di-uninstall ikut hilang.
- Backup menyimpan tata letak Home tanpa widget.
- Kode `MainActivity` dipecah menjadi 15 modul tanpa perubahan perilaku; CI dan workflow rilis bertanda tangan lewat GitHub Actions (lihat "Rilis lewat GitHub Actions").
- Perbaikan: refresh wallpaper saat seret Dock tidak lagi berjalan setelah layar ditutup; laporan kelancaran tidak berubah oleh frame terlambat; daftar shortcut hanya muncul di layar yang sama; pembersihan folder tidak lagi memanggil PackageManager di thread utama. Versi di Pengaturan dan Setup dibaca dari aplikasi.
- **Gestur kembali prediktif** (Android 14+): saat menggeser kembali dari drawer atau Pengaturan, layar mengecil jadi kartu yang mengikuti jari dengan wallpaper di belakangnya; batal kembali dengan pegas. Panel dan folder ikut mengecil. Tombol kembali 3-navigasi tetap seperti sebelumnya.
- **Getaran seragam**: tik halus saat melewati slot atau sel, getar konfirmasi saat drop berhasil, getar tolak saat gagal, pulsa saat pindah halaman di tepi, tik saat mengubah ukuran, dan getar switch. "Getaran sentuh" di Tampilan → Gerakan mematikan semua getaran Dot, termasuk tahan lama; setelan getaran Android tetap berlaku.
- **120 Hz**: meminta mode layar tercepat pada resolusi saat ini selama layar disentuh, hingga 3 detik sesudahnya, dan selama panel terbuka. Sistem bisa mengabaikan permintaan ini.
- **Ukur kelancaran**: menampilkan refresh terukur dari jarak vsync, anggaran frame, mode layar, dan hasil per transisi (buka drawer, kembali ke Home, swipe batal, ganti tab, ganti halaman Home, panel, folder, gestur kembali).
- **Paket tema** (Pengaturan → Tampilan → Paket tema): satu ketukan mengganti warna, jam, latar, Dock, hiasan dan gaya gerak, dengan pratinjau dan tombol kembalikan. Paket: Kosmos, **Nebula** (ungu-merah muda, jam fase bulan) dan **Mars** (hitam-putih dengan aksen merah, jam tebal), serta Midnight, Forest, Dot Mono dan AMOLED. Foto wallpaper tidak dihapus saat memakai paket.
- **Latar**: Warna tema, Langit (digambar sendiri untuk setiap warna) atau Foto saya. **Hiasan**: Polos atau Kosmik (folder planet, Dock bercahaya, slot bintang, A–Z rasi bintang). **Gaya gerak**: Lembut, Standar atau Cepat. Tampilan lama tidak berubah sampai paket atau setelan baru dipilih.
- **Warna dari foto** (Tampilan → Warna → Dari foto): warna Dot dihitung offline dari foto wallpaper Anda, dengan kontras teks tetap terjaga; ikut berubah saat foto diganti.
- **Pratinjau langsung**: kartu "Tampilan sekarang" di Tampilan dan strip Dock di Home & Dock yang langsung berubah saat slider transparansi digeser.
- **Cari pengaturan**: kolom pencarian di halaman utama Pengaturan, toleran salah ketik dan sinonim ("wallpaper", "getar", "mode gelap"); hasil membuka halaman dan menyorot setelannya. Setelan yang tidak tersedia di mode saat ini diberi keterangan.
- Ukuran teks dan jarak di Pengaturan diseragamkan: label switch dan beberapa label 15 sp menjadi 16 sp.
- **Pencarian drawer lebih lengkap**: selain aplikasi, hasil juga menampilkan shortcut aplikasi ("Chat baru", "Selfie"; perlu Dot sebagai launcher utama), setelan Dot yang cocok, serta tombol "Cari di web" dan "Play Store". Query hanya keluar dari HP saat tombol itu diketuk; Dot sendiri tetap tanpa akses Internet.
- **Pencarian terakhir**: saat kolom cari aktif dan kosong, muncul pencarian yang pernah dipakai untuk membuka sesuatu (maks. 5 terlihat). Tahan untuk menghapus satu, "Hapus" dengan Urungkan. Setelan "Simpan riwayat pencarian" di Aplikasi & data; riwayat pencarian tidak ikut backup.
- Pengujian 4.0 beta: dicoba pemilik di POCO F7 sebagai build terpisah "Dot Test" (paket id.dot.launcher.uitest). Update langsung dari 3.9 dengan data lama belum diuji: simpan backup dulu lewat Aplikasi & data → Simpan backup. JVM test, compile/DEX dan CI lulus.

## 4.1 Beta
- **Pencarian drawer hanya aplikasi**: shortcut, setelan Dot, kalkulator, tombol "Cari di web" dan "Play Store", serta Pencarian terakhir dihapus. Setelan "Simpan riwayat pencarian" ikut hilang, dan riwayat pencarian yang tersimpan dihapus saat update. Tombol cari di keyboard tetap membuka aplikasi teratas. Shortcut di panel tahan ikon dan "Cari pengaturan" di Pengaturan tetap ada. Dot tidak lagi meminta visibilitas aplikasi pencarian web dan Play Store.
- **Dual Apps tanpa pemilih HyperOS** (Aplikasi & data → Dual Apps): ikon asli aplikasi yang punya clone langsung terbuka tanpa pemilih "aplikasi asli atau ganda". Untuk ikon clone, ada dua cara yang perlu perintah ADB sekali dari PC (tanpa Shizuku): **Langsung** (izin `INTERACT_ACROSS_USERS` dan `hidden_api_policy 1`, tanpa pemilih sama sekali) atau **Pilih otomatis** (izin `WRITE_SECURE_SETTINGS`; Dot menyetel pilihan HyperOS ke aplikasi ganda sesaat dan mengembalikannya saat kembali ke Home, pemilih berkedip sebentar). Tanpa izin, pemilih tetap muncul seperti sebelumnya. Baris "Buka clone tanpa pemilih" menampilkan status dan perintah yang bisa disalin. "Tampilkan Dual Apps" menyembunyikan clone dari Drawer; clone di Dock, folder dan Home tetap bisa dibuka.
- **Kaca jam bertema**: dengan Efek kaca pada jam dan Hiasan Kosmik, kaca jam ikut tema: Kosmos bertepi cahaya biru dengan bintang kecil, Nebula berkabut ungu-magenta dengan debu bintang, Mars bercakrawala merah di tepi bawah. Tema lain tetap polos. Gambar statis, tanpa animasi, kontras teks tetap minimal 4.5:1.
- **Swipe turun buka notifikasi** (Home & Dock → Gestur Home, mati secara default): usap ke bawah di area kosong Home untuk membuka panel notifikasi. Memakai fungsi internal Android dengan izin biasa, tanpa ADB; kalau usapan tidak membuka apa pun, HyperOS menolaknya.
- Perbaikan: keyboard kembali muncul saat mengetuk "Cari aplikasi" di Home setelah kembali dari aplikasi lain. Ikon clone Dual Apps kini sama dengan ikon aslinya (bentuk ikon HyperOS) dengan tanda "P", tanpa lencana ganda.
- Pengujian: dicoba lewat ADB di POCO F7 (HyperOS OS3.0.304) sebagai "Dot Test" 4.1-dev2 dan 4.1-dev3: pencarian, Dual Apps (tanpa izin, Pilih otomatis, Langsung), kaca jam Kosmos, Nebula dan Mars, serta Swipe turun buka notifikasi di Grid dan Klasik. App Lock HyperOS dan update dari 4.0 dengan data asli belum diuji: simpan backup dulu. JVM test, compile/DEX dan CI lulus.

## 4.1.1 Beta
- Bar tab Drawer (Semua, Favorit, Terakhir, Kategori) lebih pendek: 36 dp, sebelumnya 48 dp.
- Clone Dual Apps diberi label "WhatsApp Dual", sebelumnya "WhatsApp · P10". Di panel tahan ikon tertulis "Dual Apps".
- Dalam hasil pencarian, aplikasi asli selalu di depan clone-nya, mana pun yang terakhir dibuka.
- Ukur kelancaran: setiap frame dihitung sekali (HyperOS 3 melaporkannya dua kali), baris anggaran frame menunjukkan anggaran sebenarnya (13,7 ms di POCO F7), dan pindah tab dengan ketuk ikut tercatat.
- Pengujian: dicoba lewat ADB di POCO F7 sebagai Dot Test 4.1-dev5 dan 4.1-dev7. JVM test dan CI lulus.

## Berikutnya (belum dirilis)
- **Tiga paket tema angkasa baru** (Tampilan, Paket tema): **Black Hole** (hitam pekat, lubang hitam dengan cincin foton dan piringan cahaya keemasan di bawah baris aplikasi, jam di tengah), **Sun** (cokelat hangat, matahari besar bermahkota di kanan atas, jam analog) dan **Earth** (biru samudra, cakrawala Bumi di atas Dock dan Bulan di kanan atas, jam bertumpuk). Masing-masing punya warna, langit, kaca jam dan dialog sendiri, juga bisa dipilih di Tampilan, Warna. Warna lain dan Dari foto tidak berubah.
- Perbaikan: planet Mars di latar Langit kini digambar penuh, bintang di belakangnya tidak lagi tembus.
- Perbaikan: setelah Bersihkan semua di Recents (HyperOS ikut menutup Dot), ikon Home dan Dock langsung tampil, tanpa tanda tanya atau kotak kosong. Dot menyimpan ikon yang tampil di Home ke folder cache-nya saat ditinggalkan, lalu memakainya sampai daftar aplikasi selesai dimuat.
- **Bahasa Inggris**: Dot ikut bahasa HP. Di HP berbahasa Indonesia tetap Indonesia; di bahasa lain semua teks Dot (Home, Drawer, Dock, Pengaturan, Setup, Dual Apps, backup dan laporan diagnostik) tampil dalam bahasa Inggris. Cari pengaturan juga menerima kata dalam bahasa Inggris. Nama aplikasi, nama folder buatan Anda dan nama paket tema tidak diterjemahkan. Ganti bahasa HP, lalu Dot memuat ulang teksnya sendiri.
- **Empat model jam angkasa baru** (Jam, Model jam): **Galaksi** (galaksi spiral; bintang terang di orbit dalam menunjuk jam, bintang berekor di tepi menunjuk menit), **Saturnus** (angka tipis dengan planet bercincin; bulan kecil mengitari cincin mengikuti menit), **Rasi bintang** (angka digambar sebagai rasi bintang yang dihubungkan garis) dan **Gerhana** (gerhana total dengan korona; angka di dalam piringan gelap, titik "cincin berlian" di tepi menunjuk menit). Warnanya ikut tema.
- **Ikon drawer di Dock baru**: tombol drawer kini berbentuk ikon aplikasi seperti ikon di sebelahnya (sudut membulat HyperOS) dengan gambar galaksi spiral berwarna aksen tema. Kalau Buka Drawer diatur ke Swipe up, komet kecil di atas Dock menggantikan anak panah sebagai petunjuk swipe, tanpa memakai slot Dock. Kalau bar pencarian Home mati, tulisan "Geser ke atas untuk aplikasi" tetap muncul di sebelahnya.
- Pengujian: tema dicoba lewat ADB di POCO F7 sebagai Dot Test 4.1-dev12. Bahasa Inggris dicoba sebagai Dot Test 4.1-dev13: Home Grid dan Klasik, Drawer, Dock, panel tahan ikon, keenam halaman Pengaturan, Cari pengaturan, dialog dan kartu paket dengan tema Black Hole, Sun dan Earth. Bahasa Indonesia dicek lewat bahasa per aplikasi. Setup, Dual Apps dan laporan diagnostik belum dibuka di HP. JVM test lulus.
