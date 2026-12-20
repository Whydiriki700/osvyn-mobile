#!/usr/bin/env python3
# Gerbang ikon APK (perintah Master 2026-12-10): ikon
# launcher di dalam APK final WAJIB karya dari berkas
# terkunci ikon-apk-osvyn-4k.png. Ekstrak setiap PNG
# ic_launcher + seni adaptif dari APK, dekode, dan
# bandingkan pikselnya dengan berkas terkunci yang
# dikecilkan ke ukuran yang sama (Lanczos). Kemasan
# aapt2 bersifat lossless untuk piksel, jadi karya
# yang sama memberi selisih 0; karya lain (logo lama
# berhuruf M selisihnya 157 dari 255) gagal gerbang.
import hashlib
import io
import sys
import zipfile

from PIL import Image

TERKUNCI = (
    "/home/hatch/workspace/github-fix/preview-premium-mobile/"
    "logo-final-build/ikon-apk-osvyn-4k.png"
)
MD5_TERKUNCI = "9f5c1c8feab71e8f214ac9a680700125"
AMBANG = 0.5


def md5_bytes(data):
    return hashlib.md5(data).hexdigest()


def selisih(master, lain):
    kecil = master.resize(lain.size, Image.LANCZOS)
    a = list(kecil.getdata())
    b = list(lain.getdata())
    total = 0.0
    for pa, pb in zip(a, b):
        total += sum(abs(pa[i] - pb[i]) for i in range(4))
    return total / (lain.size[0] * lain.size[1] * 4)


def main():
    apk = sys.argv[1]
    with open(TERKUNCI, "rb") as f:
        if md5_bytes(f.read()) != MD5_TERKUNCI:
            print("FATAL: berkas ikon terkunci berubah.", file=sys.stderr)
            sys.exit(1)
    master = Image.open(TERKUNCI).convert("RGBA")
    z = zipfile.ZipFile(apk)
    sasaran = [
        n
        for n in z.namelist()
        if n.startswith("res/") and n.endswith("/ic_launcher.png")
    ]
    if not sasaran:
        print("FATAL: tidak ada ikon launcher PNG di APK.", file=sys.stderr)
        sys.exit(1)
    gagal = False
    for nama in sasaran:
        img = Image.open(io.BytesIO(z.read(nama))).convert("RGBA")
        d = selisih(master, img)
        status = "OK" if d <= AMBANG else "GAGAL"
        if d > AMBANG:
            gagal = True
        print(f"ikon {nama} {img.size[0]}x{img.size[1]} selisih {d:.3f} {status}")
    # Adaptif: komposit latar + depan wajib persis render
    # zona aman berkas terkunci (288 tepat tengah di 432),
    # isi tidak boleh keluar zona aman 72..360 dan pusat
    # isi wajib tepat tengah dalam 1 piksel.
    nama_latar = [n for n in z.namelist() if n.endswith("/ic_launcher_art.png")]
    nama_depan = [n for n in z.namelist() if n.endswith("/ic_launcher_depan.png")]
    if not nama_latar or not nama_depan:
        print("FATAL: lapisan ikon adaptif tidak ada di APK.", file=sys.stderr)
        sys.exit(1)
    latar = Image.open(io.BytesIO(z.read(nama_latar[0]))).convert("RGBA")
    depan = Image.open(io.BytesIO(z.read(nama_depan[0]))).convert("RGBA")
    komposit = latar.copy()
    komposit.alpha_composite(depan)
    harap = Image.new("RGBA", (432, 432), master.getpixel((0, 0)))
    harap.alpha_composite(master.resize((288, 288), Image.LANCZOS), (72, 72))
    d = selisih(harap, komposit)
    print(f"ikon adaptif komposit 432x432 selisih {d:.3f} "
          + ("OK" if d <= AMBANG else "GAGAL"))
    if d > AMBANG:
        gagal = True
    abu = komposit.convert("L").point(lambda v: 255 if v > 40 else 0)
    kotak = abu.getbbox()
    pusat = ((kotak[0] + kotak[2]) / 2, (kotak[1] + kotak[3]) / 2)
    print(f"ikon adaptif kotak isi {kotak} pusat {pusat}")
    if kotak[0] < 72 or kotak[1] < 72 or kotak[2] > 360 or kotak[3] > 360:
        print("FATAL: isi ikon keluar zona aman, akan terpotong topeng.",
              file=sys.stderr)
        gagal = True
    if abs(pusat[0] - 216) > 1 or abs(pusat[1] - 216) > 1:
        print("FATAL: isi ikon tidak tepat tengah.", file=sys.stderr)
        gagal = True
    if gagal:
        print("FATAL: ikon APK bukan karya berkas terkunci.", file=sys.stderr)
        sys.exit(1)
    print("GERBANG_IKON LOLOS")


if __name__ == "__main__":
    main()
