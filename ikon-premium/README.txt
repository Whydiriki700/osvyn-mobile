STATUS: DIGANTIKAN oleh koreksi logo Master 2026-12-09 malam (P6).
Logo APK = M Muse tanpa latar, varian putih dan hitam, dari VD.
JANGAN pakai set ini untuk build premium/Master sebelum aset VD tiba.

IKON PREMIUM (perintah Master 2026-12-09 malam)
Sumber resmi: paket-0760/rekon/src-tauri/icons/icon.png
(M putih + wordmark "Osvyn." bertitik cyan, latar hitam;
512x512, md5 4cc4cb28f7b1e37418159d58d77bc466).
Dipakai untuk build edisi MASTER dan edisi BERBAYAR.
Edisi gratis/User mempertahankan ikon lama (M biru saja).

Langkah tukar saat build edisi Master/berbayar
(pola yang sama dengan tukar MAX_PROFILES; sesudah
build, kembalikan semua berkas ke keadaan pohon User):
1. app/src/main/res/mipmap-xxhdpi/ic_launcher.png
   <- ikon-premium/ic_launcher-xxhdpi.png
2. app/src/main/res/drawable/ic_muse_foreground.xml
   disisihkan (ganti nama .bak-ikon), lalu
   ikon-premium/ic_muse_foreground.png disalin menjadi
   app/src/main/res/drawable/ic_muse_foreground.png
3. app/src/main/res/values/ic_launcher_background.xml
   <- ikon-premium/ic_launcher_background.xml (hitam)
Sesudah build: pulihkan ketiga berkas dari git/keadaan
semula dan pastikan pohon kembali ke edisi User.
