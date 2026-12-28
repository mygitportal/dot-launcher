#!/usr/bin/env bash
# Usage: bash scripts/poco-test.sh [DotLauncher-uitest.apk]
# Guided test of the Dot Test build on the owner's POCO F7 over ADB (USB debugging on, phone connected to this PC).
# It installs Dot Test, grants the Dual Apps permissions step by step, asks you to tap and swipe on the phone, and writes
# a short report (dot-test-report-*.txt) with only the log lines about Dot, HyperOS's Dual Apps chooser and app starts.
# Nothing is sent anywhere; read the report before you share it. Needs adb on PATH (Android platform-tools) and bash
# (Linux, macOS, or Git Bash / WSL on Windows).
set -u

PKG=id.dot.launcher.uitest
APK_URL=https://github.com/mygitportal/dot-launcher/raw/ce894292f21969917c3218187f4a1a7f416e0f01/DotLauncher-uitest.apk
STAMP=$(date +%Y%m%d-%H%M%S)
REPORT="dot-test-report-$STAMP.txt"
RAW=$(mktemp "${TMPDIR:-/tmp}/dot-logcat.XXXXXX")
LOGPID=""

say(){ printf '%s\n' "$*"; printf '%s\n' "$*" >> "$REPORT"; }
note(){ printf '%s\n' "$*" >> "$REPORT"; }
sh_(){ adb shell "$@" 2>&1 | tr -d '\r'; }
mark(){ adb shell log -t DotTest "STEP $1" > /dev/null 2>&1; note ""; note "=== STEP $1 ==="; }
ask(){ local answer; read -r -p "$1 " answer; note "Q: $1"; note "A: $answer"; }
wait_enter(){ read -r -p "$1 Lalu tekan Enter di sini. " _; }
yes_no(){ local a; read -r -p "$1 [y/n] " a; [[ "$a" == y || "$a" == Y ]]; }
cleanup(){
    [[ -n "$LOGPID" ]] && kill "$LOGPID" > /dev/null 2>&1
    if [[ -s "$RAW" ]]; then
        note ""; note "=== LOG (hanya baris terkait Dot, Dual Apps dan pembukaan aplikasi) ==="
        grep -E 'DotTest|DotLauncher|XSpace|START u[0-9]+|startActivityAsUser|expandNotificationsPanel|StatusBar|Accessing hidden|id\.dot\.launcher' "$RAW" | cut -c1-400 >> "$REPORT"
    fi
    rm -f "$RAW"
}
trap cleanup EXIT

command -v adb > /dev/null || { echo "adb tidak ditemukan. Pasang Android platform-tools dan tambahkan ke PATH."; exit 2; }
: > "$REPORT"
say "Dot Test di POCO F7: laporan $STAMP"

# 1. The phone.
adb start-server > /dev/null 2>&1
DEVICES=$(adb devices | tr -d '\r' | awk 'NR>1 && $2=="device"' | wc -l)
if [[ "$DEVICES" -ne 1 ]]; then
    echo "Perlu tepat satu HP yang terhubung dan diizinkan (sekarang: $DEVICES)."
    echo "Nyalakan USB debugging, sambungkan kabel, lalu pilih Izinkan di HP."
    adb devices; exit 2
fi
say "Model: $(sh_ getprop ro.product.model) · Android $(sh_ getprop ro.build.version.release) (API $(sh_ getprop ro.build.version.sdk)) · HyperOS $(sh_ getprop ro.mi.os.version.name) $(sh_ getprop ro.mi.os.version.incremental)"
note "Profil:"; sh_ pm list users >> "$REPORT"

# 2. Install Dot Test.
APK="${1:-}"
if [[ -z "$APK" ]]; then
    APK="DotLauncher-uitest-$STAMP.apk"
    echo "Mengunduh Dot Test 4.1-dev2..."
    curl -fsSL -o "$APK" "$APK_URL" || { echo "Unduhan gagal. Unduh APK lewat browser dan jalankan: bash $0 file.apk"; exit 2; }
fi
echo "Memasang $APK..."
OUT=$(adb install -r "$APK" 2>&1 | tr -d '\r'); note "install: $OUT"
if ! grep -q Success <<< "$OUT"; then
    echo "$OUT"
    echo "Kalau pesannya INSTALL_FAILED_UPDATE_INCOMPATIBLE, Dot Test lama memakai kunci lain: uninstall dulu (adb uninstall $PKG) lalu jalankan lagi."
    exit 1
fi
say "Terpasang: $(sh_ dumpsys package $PKG | grep -m1 versionName | xargs)"

# 3. Dot Test as Home for the test; the previous Home comes back at the end if you want.
OLD_HOME=$(sh_ cmd role get-role-holders android.app.role.HOME | head -1)
note "Home sebelum tes: $OLD_HOME"
if [[ "$OLD_HOME" != "$PKG" ]]; then
    if yes_no "Jadikan Dot Test launcher utama selama tes? (bisa dikembalikan di akhir)"; then
        note "set Home: $(sh_ cmd role add-role-holder android.app.role.HOME $PKG 0)"
        sh_ input keyevent KEYCODE_HOME > /dev/null
        echo "Kalau HP menanyakan launcher, pilih Dot Test."
    fi
fi

# Logs from here on (only the matching lines go into the report).
adb logcat -c > /dev/null 2>&1
adb logcat -v time > "$RAW" 2>/dev/null & LOGPID=$!

# 4. A Dual Apps app to test with.
echo; echo "Aplikasi di profil Dual Apps (user 999):"
CLONES=$(sh_ pm list packages --user 999 -3 | sed 's/^package://' | sort)
echo "$CLONES"; note "Paket di user 999:"; note "$CLONES"
read -r -p "Ketik nama paket aplikasi Dual Apps untuk dites (misalnya com.whatsapp): " TARGET
note "Target: $TARGET"
MAIN=$(sh_ cmd package resolve-activity --brief -c android.intent.category.LAUNCHER "$TARGET" | tail -1)
CLS=${MAIN#*/}; [[ "$CLS" == .* ]] && CLS="$TARGET$CLS"
note "Activity utama: $MAIN (kunci pilihan HyperOS: $CLS)"
secure(){ note "Pilihan HyperOS untuk $CLS ($1): $(sh_ settings get secure "$CLS")"; }
secure "sebelum tes"

# 5. Without any ADB permission.
mark "A tanpa izin"
wait_enter "Di Dot Test, ketuk ikon ASLI $TARGET (Drawer atau Home)."
ask "Langsung terbuka tanpa pemilih? (ya/tidak/lain: jelaskan)"
sh_ input keyevent KEYCODE_HOME > /dev/null
wait_enter "Ketuk ikon CLONE $TARGET (ikon dengan tanda P)."
ask "Apa yang terjadi? (pemilih muncul / langsung terbuka clone / lain)"
sh_ input keyevent KEYCODE_HOME > /dev/null

# 6. Pilih otomatis: WRITE_SECURE_SETTINGS.
mark "B pilih otomatis"
note "grant WRITE_SECURE_SETTINGS: $(sh_ pm grant $PKG android.permission.WRITE_SECURE_SETTINGS)"
note "force-stop: $(sh_ am force-stop $PKG)"
sh_ input keyevent KEYCODE_HOME > /dev/null
echo "Izin pengaturan aman diberikan (kalau gagal, nyalakan USB debugging (Security settings) dan jalankan ulang)."
wait_enter "Ketuk ikon CLONE $TARGET lagi."
secure "sesaat setelah ketuk clone"
ask "Apa yang terjadi? (pemilih berkedip lalu clone terbuka / pemilih menunggu dipilih / yang terbuka aplikasi asli / lain)"
sh_ input keyevent KEYCODE_HOME > /dev/null; sleep 2
secure "setelah kembali ke Home (harus kembali seperti sebelum tes)"
wait_enter "Ketuk ikon ASLI $TARGET."
ask "Yang terbuka aplikasi asli tanpa pemilih?"
sh_ input keyevent KEYCODE_HOME > /dev/null

# 7. Langsung: INTERACT_ACROSS_USERS + hidden_api_policy.
mark "C langsung"
if yes_no "Coba jalur Langsung? (memberi izin lintas pengguna dan menyetel hidden_api_policy 1 untuk semua aplikasi; bisa dibatalkan di akhir)"; then
    note "hidden_api_policy sebelum: $(sh_ settings get global hidden_api_policy)"
    note "grant INTERACT_ACROSS_USERS: $(sh_ pm grant $PKG android.permission.INTERACT_ACROSS_USERS)"
    note "put hidden_api_policy: $(sh_ settings put global hidden_api_policy 1)"
    note "force-stop: $(sh_ am force-stop $PKG)"
    sh_ input keyevent KEYCODE_HOME > /dev/null
    wait_enter "Buka Pengaturan Dot Test → Aplikasi & data → Dual Apps, lihat status \"Buka clone tanpa pemilih\"."
    ask "Status yang tertulis?"
    sh_ input keyevent KEYCODE_HOME > /dev/null
    wait_enter "Ketuk ikon CLONE $TARGET."
    ask "Apa yang terjadi? (clone langsung terbuka tanpa pemilih / pemilih / lain)"
    sh_ input keyevent KEYCODE_HOME > /dev/null
    wait_enter "Ketuk ikon ASLI $TARGET."
    ask "Aplikasi asli terbuka tanpa pemilih?"
    sh_ input keyevent KEYCODE_HOME > /dev/null
fi
note "Izin Dot Test:"; sh_ dumpsys package $PKG | grep -E 'INTERACT_ACROSS_USERS|WRITE_SECURE_SETTINGS|EXPAND_STATUS_BAR' | sed 's/^ *//' >> "$REPORT"

# 8. App Lock.
mark "D app lock"
if yes_no "Kamu pakai Kunci aplikasi (App Lock) HyperOS?"; then
    wait_enter "Buka dari Dot Test aplikasi yang dikunci (ikon asli, dan clone kalau ada)."
    ask "Layar kunci aplikasi tetap muncul?"
    sh_ input keyevent KEYCODE_HOME > /dev/null
fi

# 9. Swipe down for notifications.
mark "E swipe notifikasi"
wait_enter "Nyalakan Pengaturan → Home & Dock → Gestur Home → Swipe turun buka notifikasi, lalu kembali ke Home."
wait_enter "Usap ke bawah di area kosong Home (bukan di Dock atau widget), beberapa kali."
ask "Panel notifikasi terbuka? (ya / tidak / kadang; ada pesan dari Dot?)"
sh_ input keyevent KEYCODE_HOME > /dev/null

# 10. Back to how it was.
mark "F selesai"
if [[ -n "$(sh_ settings get global hidden_api_policy | grep -v null)" ]] && yes_no "Kembalikan hidden_api_policy ke bawaan? (jalur Langsung berhenti bekerja)"; then
    note "delete hidden_api_policy: $(sh_ settings delete global hidden_api_policy)"
fi
if [[ -n "$OLD_HOME" && "$OLD_HOME" != "$PKG" ]] && yes_no "Kembalikan launcher utama ke $OLD_HOME?"; then
    note "restore Home: $(sh_ cmd role add-role-holder android.app.role.HOME "$OLD_HOME" 0)"
fi
secure "akhir tes"
sleep 1
echo
echo "Selesai. Laporan: $REPORT"
echo "Baca dulu isinya, lalu kirim ke Kiro (tempel isinya di chat)."
echo "Jangan lupa matikan USB debugging setelah selesai; izin yang sudah diberikan tetap tersimpan."
