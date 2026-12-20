#!/usr/bin/env python3
# Siapkan set ikon launcher Osvyn Mobile dari berkas
# logo TERKUNCI Master (perintah 2026-12-10): ikon APK
# wajib logo terbaru ikon-apk-osvyn-4k.png, logo lama
# hitam berhuruf M dilarang. Skrip ini:
# 1. Memverifikasi md5 berkas terkunci; beda = berhenti.
# 2. Merender PNG launcher semua densitas dari berkas
#    terkunci (Lanczos), plus seni adaptif 432 piksel.
# 3. Menulis manifes hash ikon ke ikon-terkunci.txt
#    yang diperiksa build-manual.sh sebelum build dan
#    gerbang ekstrak sesudah build.
import hashlib
import os
import sys

from PIL import Image

TERKUNCI = os.path.expanduser(
    "~/workspace/github-fix/preview-premium-mobile/"
    "logo-final-build/ikon-apk-osvyn-4k.png"
)
MD5_TERKUNCI = "9f5c1c8feab71e8f214ac9a680700125"
ROOT = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(ROOT, "app", "src", "main", "res")


def md5_of(path):
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main():
    if md5_of(TERKUNCI) != MD5_TERKUNCI:
        print("FATAL: md5 berkas ikon terkunci tidak cocok.", file=sys.stderr)
        sys.exit(1)
    master = Image.open(TERKUNCI).convert("RGBA")
    catatan = [f"terkunci_md5 {MD5_TERKUNCI}"]
    for bucket, size in [
        ("mdpi", 48),
        ("hdpi", 72),
        ("xhdpi", 96),
        ("xxhdpi", 144),
        ("xxxhdpi", 192),
    ]:
        folder = os.path.join(RES, f"mipmap-{bucket}")
        os.makedirs(folder, exist_ok=True)
        path = os.path.join(folder, "ic_launcher.png")
        master.resize((size, size), Image.LANCZOS).save(path)
        catatan.append(f"mipmap-{bucket}/ic_launcher.png {md5_of(path)}")
    # Seni adaptif (perbaikan 2026-12-11, tangkapan HP
    # Master): karya penuh sebagai latar 432 piksel
    # dipotong topeng launcher, tulisan Osvyn hilang dan
    # yang tampil hanya M besar seperti logo lama. Kini
    # latar hitam polos warna sudut berkas terkunci dan
    # karya utuh diskala ke zona aman 288 dari 432
    # piksel, tepat tengah: topeng bentuk apa pun tidak
    # memotong isi, ruang kosong lega, tetap jelas kecil.
    # Isi berkas terkunci terukur tepat tengah: kotak isi
    # x 670..3170 y 562..3276 dari 3840, pusat 1920,1919.
    seni = os.path.join(RES, "drawable-nodpi", "ic_launcher_art.png")
    os.makedirs(os.path.dirname(seni), exist_ok=True)
    Image.new("RGBA", (432, 432), master.getpixel((0, 0))).save(seni)
    catatan.append(f"drawable-nodpi/ic_launcher_art.png {md5_of(seni)}")
    depan = os.path.join(RES, "drawable-nodpi", "ic_launcher_depan.png")
    kanvas = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    kanvas.alpha_composite(master.resize((288, 288), Image.LANCZOS), (72, 72))
    kanvas.save(depan)
    catatan.append(f"drawable-nodpi/ic_launcher_depan.png {md5_of(depan)}")
    xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@drawable/ic_launcher_art" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_depan" />\n'
        "</adaptive-icon>\n"
    )
    with open(os.path.join(RES, "mipmap-anydpi-v26", "ic_launcher.xml"), "w") as f:
        f.write(xml)
    with open(os.path.join(ROOT, "ikon-terkunci.txt"), "w") as f:
        f.write("\n".join(catatan) + "\n")
    print("IKON_SIAP dari berkas terkunci", MD5_TERKUNCI)


if __name__ == "__main__":
    main()
