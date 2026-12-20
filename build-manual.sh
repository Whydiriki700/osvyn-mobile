#!/usr/bin/env bash
# Manual APK build for Osvyn Mobile (no Gradle: the VM intercepts the
# Gradle daemon loopback socket, so this uses the SDK build-tools directly).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/workspace/tools/android-sdk}"
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk-17}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$SDK/build-tools/34.0.0"
AJAR="$SDK/platforms/android-36/android.jar"
SRC="$ROOT/app/src/main"
OUT="$ROOT/app/build/manual"
KEYSTORE="$ROOT/debug.keystore"
VERSION_NAME="${VERSION_NAME:-1.9.14}"
VERSION_CODE="${VERSION_CODE:-51}"
OUT_APK="${OUT_APK:-$ROOT/OsvynMobile-$VERSION_NAME.apk}"

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

# Edisi (permanen sejak perbaikan Berbayar 2026-12-11): EDISI
# memilih cap + suite + manifest. Non-Master WAJIB bersih dari
# RECEIVE_SMS, PenerimaSms, PendengarNotifikasi (preseden 1.8:
# HP menandai berbahaya dan menolak pasang). Pohon tetap GRATIS;
# salinan tertambal hidup di OUT, pohon tidak disentuh.
EDISI="${EDISI:-gratis}"
case "$EDISI" in
    gratis)  CAP=3;  SUITE=false ;;
    berbayar) CAP=10; SUITE=true ;;
    master)  CAP=0;  SUITE=true ;;
    *) echo "FATAL: EDISI tidak dikenal: $EDISI" >&2; exit 1 ;;
esac
echo "[edisi] $EDISI cap=$CAP suite=$SUITE"
mkdir -p "$OUT/edisi/id/riki/osvyn/mobile"
sed -e "s/public static final int MAX_PROFILES = 3;/public static final int MAX_PROFILES = $CAP;/" \
    -e "s/public static final boolean BRIDGE_SUITE = false;/public static final boolean BRIDGE_SUITE = $SUITE;/" \
    "$SRC/java/id/riki/osvyn/mobile/ProfileStore.java" \
    > "$OUT/edisi/id/riki/osvyn/mobile/ProfileStore.java"
grep -q "MAX_PROFILES = $CAP;" "$OUT/edisi/id/riki/osvyn/mobile/ProfileStore.java" \
    && grep -q "BRIDGE_SUITE = $SUITE;" "$OUT/edisi/id/riki/osvyn/mobile/ProfileStore.java" \
    || { echo "FATAL: tambalan edisi ProfileStore gagal." >&2; exit 1; }
MANIFEST="$SRC/AndroidManifest.xml"
if [ "$EDISI" != "master" ]; then
    MANIFEST="$OUT/edisi/AndroidManifest.xml"
    python3 - "$SRC/AndroidManifest.xml" "$MANIFEST" <<'PYEOF'
import re, sys
s = open(sys.argv[1]).read()
s = re.sub(r'\s*<!-- Jembatan HP \(1\.7\.6, edisi Master\): SMS masuk.*?\n\s*<uses-permission android:name="android\.permission\.RECEIVE_SMS" />', '', s, flags=re.S)
s = re.sub(r'\s*<service\s+android:name="\.PendengarNotifikasi".*?</service>', '', s, flags=re.S)
s = re.sub(r'\s*<receiver\s+android:name="\.PenerimaSms".*?</receiver>', '', s, flags=re.S)
for sisa in ("RECEIVE_SMS", "PenerimaSms", "PendengarNotifikasi", "SMS_RECEIVED"):
    if sisa in s:
        sys.exit("FATAL: sisa %s di manifest non-Master" % sisa)
open(sys.argv[2], "w").write(s)
print("manifest non-Master bersih SMS/notifikasi")
PYEOF
fi

echo "[0/6] gerbang ikon terkunci (perintah Master 2026-12-10)"
# Ikon APK wajib logo terkunci ikon-apk-osvyn-4k.png
# (md5 9f5c1c8feab71e8f214ac9a680700125); logo lama
# berhuruf M dilarang. Sumber ikon di pohon harus
# persis render dari berkas terkunci; beda = berhenti.
TERKUNCI="$HOME/workspace/github-fix/preview-premium-mobile/logo-final-build/ikon-apk-osvyn-4k.png"
if [ "$(md5sum "$TERKUNCI" | cut -d' ' -f1)" != "9f5c1c8feab71e8f214ac9a680700125" ]; then
    echo "FATAL: berkas ikon terkunci tidak cocok md5-nya." >&2
    exit 1
fi
while read -r berkas hash; do
    case "$berkas" in
        terkunci_md5) continue ;;
    esac
    aktual=$(md5sum "$SRC/res/$berkas" | cut -d' ' -f1)
    if [ "$aktual" != "$hash" ]; then
        echo "FATAL: ikon pohon $berkas berubah dari render terkunci." >&2
        echo "Jalankan python3 siapkan-ikon.py untuk merender ulang." >&2
        exit 1
    fi
done < "$ROOT/ikon-terkunci.txt"
echo "ikon sumber OK (terkunci)"

echo "[1/6] aapt2 compile + link"
"$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/compiled_res.zip"
"$BT/aapt2" link -o "$OUT/osvyn-unsigned.apk" \
    -I "$AJAR" \
    --manifest "$MANIFEST" \
    -R "$OUT/compiled_res.zip" \
    -A "$SRC/assets" \
    --java "$OUT/gen" \
    --min-sdk-version 28 \
    --target-sdk-version 36 \
    --version-code "$VERSION_CODE" \
    --version-name "$VERSION_NAME" \
    --auto-add-overlay

# Fitur khusus Master (Import semua terenkripsi, 0.7.91) hidup
# hanya di SectionTambahan.java. Build non-Master menggantinya
# dengan stub kosong supaya string fitur itu absen dari
# classes.dex Berbayar, bukan sekadar disembunyikan runtime.
if [ "$EDISI" != "master" ]; then
    cat > "$OUT/edisi/id/riki/osvyn/mobile/SectionTambahan.java" <<'JAVAEOF'
package id.riki.osvyn.mobile;

import android.app.Activity;
import android.content.Context;
import android.widget.LinearLayout;

public final class SectionTambahan {
    private SectionTambahan() {
    }

    public static void tambahSection(Activity act, LinearLayout isi) {
    }

    public static void pasangSesiTertunda(Context ctx, int slot) {
    }
}
JAVAEOF
    echo "SectionTambahan stub kosong (non-Master)"
fi

echo "[2/6] javac"
find "$SRC/java" "$OUT/gen" -name '*.java' ! -name 'ProfileStore.java' > "$OUT/sources.txt"
echo "$OUT/edisi/id/riki/osvyn/mobile/ProfileStore.java" >> "$OUT/sources.txt"
if [ "$EDISI" != "master" ]; then
    grep -v '/SectionTambahan.java$' "$OUT/sources.txt" > "$OUT/sources.tmp"
    mv "$OUT/sources.tmp" "$OUT/sources.txt"
    echo "$OUT/edisi/id/riki/osvyn/mobile/SectionTambahan.java" >> "$OUT/sources.txt"
fi
"$JAVA_HOME/bin/javac" -encoding UTF-8 -cp "$AJAR" -d "$OUT/classes" @"$OUT/sources.txt"

echo "[3/6] d8 dex"
"$BT/d8" --lib "$AJAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

echo "[4/6] add dex to apk"
cp "$OUT/osvyn-unsigned.apk" "$OUT/osvyn-with-dex.apk"
(cd "$OUT/dex" && zip -q "$OUT/osvyn-with-dex.apk" classes.dex)

echo "[5/6] zipalign"
"$BT/zipalign" -pf 4 "$OUT/osvyn-with-dex.apk" "$OUT/osvyn-aligned.apk"

echo "[6/6] sign"
# UPDATE GUARANTEE (Riki, 2026-11-03): every release must install as an
# in-place update so existing profiles and sign-ins survive. That needs
# the SAME signing key forever. Never silently generate a new key: a new
# key would force an uninstall and wipe every profile. Restore from the
# backup copy instead, and fail loudly if both are gone.
if [ ! -f "$KEYSTORE" ]; then
    if [ -f "$ROOT/signing-backup/debug.keystore" ]; then
        cp "$ROOT/signing-backup/debug.keystore" "$KEYSTORE"
        echo "keystore restored from signing-backup"
    else
        echo "FATAL: signing keystore missing and no backup. Refusing to" >&2
        echo "generate a new key (it would wipe all installed profiles)." >&2
        exit 1
    fi
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$OSVYN_KEYSTORE_PASS" \
    --key-pass "pass:$OSVYN_KEYSTORE_PASS" --ks-key-alias androiddebugkey \
    --out "$OUT_APK" "$OUT/osvyn-aligned.apk"

EXPECTED_CERT="8f902c542d23860078e8b9f34219faef58c0d34e6276da8a4e7da03e96d53f73"
ACTUAL_CERT=$("$JAVA_HOME/bin/keytool" -printcert -jarfile "$OUT_APK" 2>/dev/null \
    | grep -i "SHA256:" | sed 's/^[^:]*SHA256://I' | tr -d ': \t' | tr 'A-F' 'a-f')
if [ "$ACTUAL_CERT" != "$EXPECTED_CERT" ]; then
    echo "FATAL: signer certificate mismatch ($ACTUAL_CERT)." >&2
    echo "This APK would NOT install as an update. Not shipping it." >&2
    exit 1
fi
echo "signer certificate OK (in-place update guaranteed)"

echo "[gerbang ikon APK] ekstrak ikon dari APK final"
python3 "$ROOT/cek-ikon-apk.py" "$OUT_APK"

ls -lh "$OUT_APK"
echo "BUILD_OK"
