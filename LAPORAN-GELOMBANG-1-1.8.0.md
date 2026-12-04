# Laporan Bangun Gelombang 1 · Osvyn Mobile 1.8.0 (2026-12-03)

Perintah bangun: Master, 2026-12-03 pukul 16.20 WIB ("gas saja gelombang pertama ini").
Acuan: dokumen arah VD + papan preview terakhir (arah mobile, direktori profil, lanjutan, gerak) + berkas paritas bagian C0/F/G/H/I/J.

## Hasil bangun
- Master: ~/workspace/osvyn-mobile/OsvynMobile-1.8.0-Master.apk, 919.747 byte, SHA256 0b67bbfc20078e0112b9e51c86e1e4a8b60f3d68333fedaf506ec336b41a33c4
- User: ~/workspace/osvyn-mobile/OsvynMobile-1.8.0-User.apk, 919.747 byte, SHA256 b1b6a72bc53d719b6a9892c85e5cad0f60ece652fe116dfad4511c3c8f1b03af
- versionCode 24, versionName 1.8.0 (badging terverifikasi dari APK final). Penandatangan sama seperti semua rilis (skrip build memverifikasi sertifikatnya sendiri: OK, pembaruan di tempat aman). Pohon sumber kembali ke nilai istirahat edisi User (MAX_PROFILES = 10).

## Isi gelombang 1
1. Navigasi bawah 5 tujuan (Profil, Chat, Aktivitas, Konektor, Lainnya), ikon vektor satu sistem (kisi 24, garis seragam, ujung membulat), label selalu tampil, tujuan aktif beraksen; gerak tekan 0,97/120ms token rumah.
2. Direktori profil pola Master 15.57 menggantikan deck terpancang + panel See all (keduanya terserap): cari menempel di atas dan menyaring dua section sekaligus, BANGUN di atas (urutan deck lama: ditandai dulu, lalu terakhir dibuka), TIDUR di bawah, kepala section berjumlah hidup, baris = avatar (foto atau huruf berwarna profil), nama, satu baris status, satu aksi langsung: x = tidur (semantik Hub persis, pindah section dengan gerak 250ms), Bangun = buka. Penanda aksen di tepi kiri profil yang sedang terbuka. Keadaan kosong dirancang (direktori kosong, section kosong, pencarian tanpa hasil) tanpa menghilangkan struktur.
3. Kustomisasi profil bebas: sheet edit (ketuk avatar atau tekan lama baris) berisi Buka profil, Ganti foto (pemilih gambar, salinan 512px di folder aplikasi), Hapus foto, Rename, Warna avatar (chip AURA; Profile.color kini dihormati, dan karena pembuatan profil selalu mengisi color = slot-1, warna profil lama tidak berubah), Pin/Unpin, Tidurkan/Bangunkan, Hapus profil. Semua aksi kartu lama utuh, tidak ada yang hilang.
4. Chat Bridge: daftar percakapan + ruang chat sebagai klien API Bridge PC yang sama dengan Hub (identitas pengirim "master" persis Hub; balasan r.dibuat[0].percakapan dipakai untuk ruang baru). Tombol kirim pola Muse: lingkaran aksen terisi 44dp, panah atas putih 22dp fit persis di tengah, sejajar tengah kolom tulis. Indikator mengetik tiga titik + teks "sedang menjawab" selama status berjalan dan entri terakhir dari Master. Bisu per percakapan dari kepala ruang (ikon bisu beraksen saat aktif) + glyph bisu di daftar; keadaannya satu kunci BridgeState dengan Pengaturan.
5. Grup: ruang grup terbaca penuh dengan nama pengirim berwarna; kirim dari Master ke grup memakai semantik Hub tanpa lantai (pengumuman ke semua anggota); memilih penjawab (floor) menyusul di gelombang grup.
6. Aktivitas: status Bridge (port), kesiapan profil Hub, 12 aktivitas percakapan terbaru; data asli dari API, segar tiap 5 detik.
7. Konektor: 12 layanan direktori Hub terverifikasi sebagai entri berstatus jelas ("Di Hub") + catatan Workspace; fungsi penuhnya gelombang konektor sesuai urutan VD.
8. Lainnya: Pool (sheet berisi keadaan profil Hub langsung dari API + catatan urutan diatur di Hub), Muse Operation (URL Space yang sama persis dengan tombol Hub), Jembatan Perangkat (status pasangan), Lisensi (edisi terpasang), Pengaturan.
9. Pengaturan bergrup: Akun (Email + Akun lain beraksi Tambah, tersimpan nyata di HubState, bisa dihapus), Tampilan (Tema: Ikuti ponsel / Gelap / Terang), Notifikasi (Bunyi pesan masuk, Bisu semua percakapan, Bisu per percakapan, Pratinjau pesan), Aplikasi (Lisensi, Versi, Pembaruan).
10. Notifikasi pesan Bridge: BridgePoller berjalan di dalam LayananJembatan (edisi Master, sesudah terpasang): polling daftar percakapan 20 detik; entri baru bukan dari Master membunyikan notifikasi (kanal pesan bersuara yang sudah ada) secara bawaan; senyap hanya oleh pilihan pengguna (saklar bunyi, bisu global, bisu per percakapan) atau jendela jam senyap yang sudah ada (dikirim senyap lewat kanal senyap, sama seperti pesan pengawas). Pertama kali melihat percakapan hanya menyemai penghitung: tidak ada pesan lama yang berbunyi. Ketukan notifikasi membuka ruang percakapan persisnya.
11. Wordmark transparan dua tinta dari artwork resmi yang sama (wordmark_light.png putih baru dibuat dari alpha artwork; wordmark_dark.png tinta hitam yang sudah ada): Ui.wordmark memilih mengikuti tema efektif; tanpa plakat hitam di permukaan mana pun.
12. Huruf: Inter Regular/SemiBold/Bold resmi (Google Fonts) menggantikan Poppins di seluruh UI lewat Fonts; Poppins tinggal di dalam artwork wordmark saja.

## Penyimpangan yang dinyatakan (aturan acuan = kode)
a. Tema bawaan tetap mengikuti ponsel (perilaku lama tidak diubah); Gelap/Terang bisa dipaku dari Pengaturan. Preview VD menampilkan Gelap sebagai rupa bawaan; keputusan ini menjaga perilaku 1.7.7 dan dinyatakan terbuka.
b. Direktori dirender di gulir halaman (jumlah profil nyata sekarang sekitar 21); windowing ListView adalah tindak lanjut skala bila jumlah profil mencapai ratusan, sesuai catatan gerbang skala VD.
c. Section SETTINGS lama di halaman Profil dibiarkan utuh di tempatnya (tidak ada fitur yang dipindah paksa); Pengaturan baru menambah grup Akun/Tampilan/Notifikasi/Aplikasi.
d. Entri media di ruang chat tampil sebagai penanda teks di gelombang ini; penampilan media penuh ikut gelombang media.
e. Ikon set produksi digambar sebagai vektor mengikuti standar VD (kisi 24, garis seragam, ujung membulat); QC set-nya milik VD.

## Gerbang statis (lolos, dari berkas final)
- Build dua edisi bersih; sertifikat penandatangan terverifikasi skrip; badging versionCode 24 / 1.8.0.
- Manifes APK memuat 6 aktivitas baru di samping semua aktivitas lama.
- Daftar periksa fitur lama vs 1.7.7: requestSleep, Rename, Hapus, Pin, Tambah profil, Ekspor/Impor, ikon Telegram, banner pembaruan, seksi Jembatan HP, saklar Pengawas pesan, mode senyap, Eco, Lock, Unduhan, applyWatcherSuspend, __osvynSetEco: semua masih ada di sumber.
- Isi APK memuat: 3 TTF Inter, 2 wordmark, 7 drawable ikon baru.

## Gerbang perangkat (menunggu uji terpandu di HP Master, pola 1.7.7)
1. Pasang Master APK; buka: wordmark transparan benar di tema HP, bilah bawah 5 tujuan berpindah tanpa macet.
2. Direktori: x pada profil bangun (pindah ke TIDUR dengan gerak), Bangun (masuk profil), cari menyaring dua section.
3. Sheet edit: ganti foto, rename, ganti warna; ketiganya bertahan sesudah aplikasi ditutup dan dibuka lagi.
4. Chat: kirim ke profil yang bangun di Hub; indikator mengetik tampil; balasan masuk ke ruang yang sama; percakapan yang sama terlihat di panel Bridge Hub.
5. Notifikasi: aplikasi di latar, profil membalas dari Hub: HP BERBUNYI. Bisu per percakapan dari kepala ruang: balasan berikutnya senyap dan glyph bisu tampil di daftar. Bisu global di Pengaturan: senyap. Bunyi pesan masuk dimatikan: senyap.
6. Gulir direktori + ganti tab berulang: halus di mata, tanpa jank terasa (angka 60fps formal dari overlay GPU rendering di perangkat kelas Note 8).
Pemasangan ke HP Master menunggu perintah beliau sesudah laporan ini; tidak ada pemasangan yang dilakukan pelaksana.

## ADDENDUM 2026-12-03 ±17.55 WIB: perbaikan ikon Lainnya (temuan QC VD)

QC desain VD atas berkas final: LULUS dengan satu temuan set ikon. ic_nav_lainnya semula empat titik ISI sedangkan empat ikon nav lain bergaya GARIS. Diperbaiki di sumber (res/drawable/ic_nav_lainnya.xml): empat lingkaran ring, strokeWidth 1.8, cap/join round, fill transparan, persis standar set; pusat lingkaran tetap (7,7) (17,7) (7,17) (17,17) dan radius path 1.3 sehingga tepi luar tetap 2.2 (siluet 2x2 tidak berubah). Terverifikasi dari APK final dengan aapt2 dump xmltree: 4 elemen path, fillColor #00000000, strokeWidth 1.8 di keempatnya.
Kedua edisi dibangun ulang (alur edisi baku, sertifikat penanda OK, pohon sumber kembali ke MAX_PROFILES = 10):
- Master: 919.747 byte, SHA256 937e243f17460500271cd6fa4da26405de9b66ee8a317cb8e456b5d6358f8279 (menggantikan 0b67bbfc...)
- User: 919.747 byte, SHA256 3df11b96a537c6c59f683307b21f6153f4816e854aad31ffbe5b3afbddf857b1 (menggantikan b1b6a72b...)
Penyimpangan a-d dinyatakan VD DITERIMA dengan catatan (konsolidasi dua permukaan pengaturan menunggu kata Master; keduanya berbagi kunci keadaan yang sama). Gerbang perangkat di HP Master tetap menunggu perintah pasang Master.

## ADDENDUM 2 2026-12-03 ±18.02 WIB: putaran perbaikan putusan VD atas audit FE (15 butir)

Semua butir gagal dan sedang dari putusan design lead dikerjakan di sumber dalam satu putaran:
1. Palet terang TabDasar = token Hub persis (INK #101014, INK2 #3C3F47, GARIS #E2E2E8, BG #FBFBFC); komentar kelas diluruskan; garis rambut NavBar ikut nilai yang sama.
2. kepalaGrup memakai Inter SemiBold (Fonts), bukan sans-serif sistem.
3. Skeleton surface-muted berdenyut opacity (ObjectAnimator alpha 0,55-1, 900ms, token rumah) untuk muat pertama daftar Chat dan Aktivitas; spinner tetap khusus panggilan/aktivasi.
4. Luring: isi terakhir dipertahankan di daftar Chat, Aktivitas, dan ruang chat; yang tampil hanya pita luring tipis + aksi Coba lagi. Ruang chat memang sudah mempertahankan isi, pitanya ditambahkan.
5. Slot logo baris Lainnya diimplementasikan (kotak 38dp tetap, glyph netral ic_slot_netral untuk entri tanpa logo); catatan pengembang di permukaan dihapus.
6. Paragraf pembuka Konektor dan paragraf Workspace dihapus; catatan dua kalimat grup Notifikasi dihapus; nilai kanan baris Pengaturan di Lainnya dikosongkan (chevron saja).
7. Google Workspace: 20 layanan GW_LAYANAN Hub menjadi 20 entri berstatus "Di Hub" satu per satu.
8. Skala huruf dokumen (28/20/16/14/12): judul layar 20 SemiBold, tepi isi 16dp, ukuran off-scale di permukaan tab dinormalkan.
9. Kepala grup: tumpukan avatar anggota (foto bila ada, huruf AURA bila tidak, +n untuk sisanya) dari data anggota/anggota_nama API.
10. Aktivitas: penanda arah antar profil dari cuplikan (Pengirim → Penerima). BUTIR BERTAHAP, dinyatakan terbuka: membuka transkrip dari Aktivitas belum dibangun putaran ini; menyusul di gelombang Aktivitas sesuai syarat putusan.
11. Avatar daftar Chat: API Bridge TERBUKTI menyediakan foto (kolom avatar = data:image URI, divalidasi di main.rs Hub maks 300 ribu karakter); foto dipakai untuk baris 1:1, huruf berwarna tetap fallback dan dicatat sebagai batas data bila foto kosong.
12. Tombol kirim 44dp berdiri (perintah Master); "+ Chat baru" dan panah kembali naik ke 48dp.
13. Transisi pindah tab: fade sistem diganti tab_masuk/tab_keluar (alpha + geser 2 persen, 180ms, interpolator path token rumah 0.22,1,0.36,1).
14. Indikator mengetik dibangun ulang: tiga titik grafis dalam gelembung kecil, berdenyut transform/opacity per fase pada token rumah; teks berfase dihapus. Kolom chat: hanya gelembung baru yang beranimasi masuk, gelembung lama digambar diam.
15. Pola getar 180/120/180 dihapus dari kanal notifikasi; kanal dibuat ulang (delete + create) karena kanal Android tidak bisa diubah sesudah dibuat, supaya penghapusan berlaku di instalasi lama. Getar mengikuti sistem. Dinyatakan terbuka: denyut tunggal 300ms di LayananJembatan adalah perilaku pengawas lama dan tidak disentuh putaran ini.
CATATAN TERBUKA soal butir 3: Konektor dirender serentak dari data lokal, tidak ada keadaan muat asinkron, jadi skeleton tidak diterapkan di sana; skeleton hidup di dua permukaan yang benar benar memuat (Chat, Aktivitas). Putusan akhir di QC ulang VD.
Bangun ulang dua edisi (sertifikat OK, pohon kembali MAX_PROFILES = 10):
- Master: 928.222 byte, SHA256 55278b29a86bcf48230ccd5dd5e0f1e0df2965afa68ab619eb829efae8512cbb
- User: 928.222 byte, SHA256 8e489fdd038af7924e2f514d4a69e2ec117676a0e540f21becf627550578b8bc
Verifikasi berkas final: aapt2 membuktikan res/anim/ease_rumah.xml, tab_masuk.xml (180ms, interpolator token), tab_keluar.xml, dan ic_slot_netral.xml terkemas di APK Master; ic_nav_lainnya tetap bentuk ring dari addendum sebelumnya.

## ADDENDUM 3 2026-12-03 ±18.10 WIB: diagnosa langkah 4 gerbang perangkat (daftar Chat kosong)

Bukti tangkapan layar Master 16.45 diverifikasi piksel: wilayah di bawah judul Chat benar benar kosong, tanpa teks status satu pun (lingkaran kisi di kiri adalah tombol menu asisten Samsung, bukan UI aplikasi).
Tiga pertanyaan diagnosa, dijawab dari bukti:
1. Endpoint sehat: dari PC, /v1/info, /v1/conversations, /v1/profiles menjawab HTTP 200 di 127.0.0.1 DAN di 100.124.140.51; daftar berisi 2 percakapan, 20 profil. Endpoint mengembalikan isi untuk identitas master.
2. Kontak HP ke Bridge dari aplikasi 1.8.0: TIDAK TERBUKTI ADA. hp_jembatan.json: SM-N950F terpasang 06:13:59 versi 1.7.7, terlihat terakhir 15:03:37, juga versi 1.7.7, sebelum 1.8.0 terpasang ±16.36. Bridge tidak mencatat log GET, jadi kedatangan permintaan daftar tidak bisa dibuktikan dari log; bukti tidak langsung menunjukkan nol kontak dari aplikasi baru selama jendela uji.
3. Gagalnya di PENGAMBILAN, bukan render: setiap cabang render build teruji menghasilkan keluaran terlihat (baris data, teks terhubung, atau teks tidak terjangkau); layar kosong total tanpa satu pun teks hanya konsisten dengan pengambilan pertama yang tidak pernah kembali selama Master melihat (batas sambung/baca build teruji 10/20 detik). Tersangka utama jalur jaringan HP ke PC (keadaan Tailscale di HP saat uji); cleartext BUKAN sebab: keamanan_jaringan.xml sejak 1.7.6 memang mengizinkan HTTP ke 100.124.140.51.
Perbaikan di sumber (di atas putaran VD): (a) keadaan muat pertama kini skeleton berdenyut sejak detik nol dan kegagalan tampil sebagai pita luring + catatan, tidak pernah lagi kosong diam; (b) pengambilan daftar memakai batas pendek 4/8 detik (JembatanKlien.get overload baru) supaya gagal tampil dalam hitungan detik.
Bangun ulang: Master 928.222 byte SHA256 36364dc20fdfbd6d2c3cbf573c9e178e39b20d953eee537399e3affa583e930e; User 928.222 byte SHA256 32a33e1d3dacebce6c6391aa64e8b3222936ae2e37d4fed06fda20a068710367.
Gerbang langkah 4 BELUM lulus: menunggu uji ulang di perangkat pada berkas baru ini, dengan Tailscale di HP dipastikan tersambung; hasil yang membuktikan: daftar 2 percakapan tampil, atau pita luring tampil ≤ ±5 detik (yang berarti jalur HP ke PC yang putus, bukan aplikasi).

## ADDENDUM 4 2026-12-03 ±18.17 WIB: syarat Master 17.21, unduhan foto wajib masuk Galeri HP

Akar: saveDownload di BaseProfileActivity (jalur blob, jalur unduh foto hasil generate di dalam profil) menulis semua berkas ke koleksi MediaStore.Downloads di Android 10+, dan di Android 9 (kelas Note 8 Master) ke folder khusus aplikasi getExternalFilesDir yang TIDAK terlihat Galeri sama sekali. Persis keluhan Master.
Perbaikan di sumber: (1) Android 10+: foto (image/*) masuk koleksi MediaStore.Images di Pictures/Osvyn dan video ke MediaStore.Video di Movies/Osvyn, alur IS_PENDING yang sama; berkas lain tidak berubah (Downloads + folder pilihan Hub; PDF tetap di sana karena bukaPdfTersimpan mencarinya di Downloads). (2) Android 9 ke bawah: foto/video ditulis ke folder publik Pictures/Movies /Osvyn lalu dipindai MediaScannerConnection supaya langsung tampil di Galeri; izin WRITE_EXTERNAL_STORAGE ditambahkan dengan maxSdkVersion 28 dan diminta saat unduhan media pertama (simpan ditahan, diselesaikan handler izin yang sudah ada; ditolak pun unduhan tidak mati, jatuh ke folder aplikasi dengan toast penjelasan). (3) Jalur DownloadManager bawaan untuk URL langsung memang sudah mendarat di folder publik, tidak diubah.
Dinyatakan terbuka: penampil media ruang Bridge belum punya tombol unduh; syarat ini dikerjakan pada perilaku unduh yang memang ada (unduhan di dalam profil). Tombol unduh di penampil Bridge adalah pekerjaan gelombang media.
Bangun ulang: Master 928.222 byte SHA256 19a97d7e2e4243f8d3a0e9efc95cbe8ee5cbf719feacfd229881d37a8768d4bf; User 928.222 byte SHA256 6f2b371ecdff4fdbd1841fafc32e1e78e8a97a374d9672ce15cc95651c49bdad. Terverifikasi dari berkas final: aapt2 dump permissions memuat WRITE_EXTERNAL_STORAGE maxSdkVersion 28; sertifikat penanda OK.
Bukti perangkat menyusul di uji ulang Note 8: unduh satu foto hasil generate dari dalam profil; pertama kali akan muncul permintaan izin galeri (Android 9), sesudah diberi, foto tampil di aplikasi Galeri (album Pictures/Osvyn).
