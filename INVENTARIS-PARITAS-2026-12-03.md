# Inventaris Paritas Fitur Hub 0.7.37 vs Osvyn Mobile 1.7.7 + Rencana Migrasi
Tanggal: 2026-12-03. Perintah Master pukul 15.56 WIB (migrasi dimulai). Tahap 1: inventaris + rencana. Belum ada pemasangan ke HP Master.
Patokan perangkat: Samsung Galaxy Note 8 (kelas Snapdragon 835 / Exynos 8895, RAM 6 GB, Android 9). Stabil = terukur di kelas itu.
Sumber bukti: sumber final Hub 0.7.37 (hub.html, bridge.html, main.rs, bridge.rs) dan sumber Mobile 1.7.7 (~/workspace/osvyn-mobile, 200 aktivitas profil tergenerasi + berkas inti).

## A. Inventaris baris per baris (Hub -> Mobile)
Status: ADA = setara fungsi di Mobile; SEBAGIAN = ada bentuk awalnya, belum setara; TIDAK ADA = belum ada di Mobile.

| # | Fitur Hub 0.7.37 | Mobile 1.7.7 | Bukti / catatan |
|---|---|---|---|
| 1 | Multi profil (20 profil, grup, catatan, avatar, urutan prioritas seret, tetap-bangun per profil) | SEBAGIAN | Mobile: profil tak terbatas edisi Master (10 edisi User), deck utama maks 3 + daftar semua profil, pin, proses per profil terpisah. Belum ada: grup profil, catatan, urutan prioritas seret, tetap-bangun per profil (ada sleep.on./sleep.req. per profil di HubState, bentuk awal) |
| 2 | Split View 4 panel + parkir tidur + pengaturan tetap aktif | DIKECUALIKAN PERMANEN (perintah Master 2026-12-07) | Split View TIDAK masuk Mobile di putaran mana pun; jangan diusulkan, jangan dibangun. Mobile satu permukaan profil aktif. |
| 3 | Bridge agen ke agen (percakapan, grup bernama, broadcast, pin, cari lintas percakapan, notifikasi, suara/TTS, cermin jawaban web, deck job media) | TIDAK ADA | Mobile tidak punya permukaan Bridge; jembatan HP hanya perintah alat (lihat 11) |
| 4 | Panel aktivitas terbuka A2A (Panggilan Vynlight, riwayat aktivitas agen) | TIDAK ADA | - |
| 5 | Pool Source (pilih pemasok utama dua arah, penanda video per akun) | TIDAK ADA | Companion di PC yang melayani; Mobile belum punya klien tampilannya |
| 6 | Vynlight API (generate chat/gambar/video lewat pool, antre job, media) | TIDAK ADA | Mobile belum memanggil /v1/gen/* sama sekali |
| 7 | Panel Companion (status sidecar, stok pool, sensus akun) | TIDAK ADA | - |
| 8 | Hub sosial media (antre operator, persetujuan posting, Meta multi akun) | TIDAK ADA | - |
| 9 | Direktori konektor (34 layanan) | TIDAK ADA | - |
| 10 | Google Workspace banyak akun (20 layanan, data + aksi per profil) | TIDAK ADA | - |
| 11 | Muse Operation (tautan ruang operasi di Hub) | TIDAK ADA | Paling ringan: tautan buka di profil |
| 12 | Jembatan perangkat (pasangan HP, cermin notifikasi dua arah, mata agen kamera/layar, makro perintah, papan klip + berkas universal, jembatan SMS/OTP daftar putih) | ADA (sisi HP) | Ini satu satunya blok yang lahir di Mobile: JembatanKlien + LayananJembatan + PendengarNotifikasi + PenerimaSms + AmbilFoto/AmbilLayar; pasangan terbukti di uji asap Master 1.7.7. Yang belum: makro putar ulang di HP dan papan klip dua arah penuh dari sisi HP |
| 13 | Lisensi langganan (aktivasi kunci, status, struk server) | TIDAK ADA | Mobile edisi Master/User dibedakan saat build, bukan lisensi berjalan |
| 14 | Updater di aplikasi (strip pembaruan, endpoint latest.json) | SEBAGIAN | HubState punya update.latest (pernah dipakai jalur cek versi lama); belum ada strip unduh+pasang setara Hub |
| 15 | Pengawas pesan + watcher sesi profil (saklar 1.7.7, eco 60 detik, berhenti sendiri) | ADA (khas Mobile) | Fitur asli Mobile yang WAJIB dipertahankan apa adanya (perintah Master butir 4) |
| 16 | Unduhan per profil, kunci aplikasi (LockGate), mode senyap, widget belum dibaca | ADA (khas Mobile) | Dipertahankan |
| 17 | Suara: pesan suara Bridge + TTS + panggilan suara profil | TIDAK ADA | Mobile belum ada jalur suara Bridge |
| 18 | Notifikasi dua arah Hub <-> HP | SEBAGIAN | Cermin notifikasi HP ke Hub ada (PendengarNotifikasi); arah sebaliknya (notifikasi Hub tampil di HP) belum |

Ringkasan hitungan: 18 baris = ADA 3 (satu blok sisi HP + dua khas Mobile), SEBAGIAN 4, TIDAK ADA 11. Paritas penuh adalah program besar, bukan satu rilis.

## B. Kendala keras patokan Note 8 (yang menentukan bentuk migrasi)
1. Proses WebView per profil di Android mahal: satu profil hidup memakan ratusan MB; di RAM 6 GB, 3-4 profil hidup bersamaan adalah plafon realistis (deck Mobile sekarang memang maks 3). Model Hub "semua panel hidup" TIDAK bisa disalin mentah; bentuk Mobile-nya: tampil banyak, hidup sedikit, bangun saat disentuh (pola yang sudah terbukti di Mobile).
2. Companion Vynlight dan Bridge server hidup di PC (Tailscale). Mobile mencapai keduanya lewat alamat Bridge PC (JembatanKlien sudah membuktikan jalurnya, 100.124.140.51:8791). Artinya fitur 3-10 di Mobile berbentuk KLIEN dari server PC yang sama, bukan server baru; kemampuan setara, sumber data satu. Bila PC mati, fitur server ikut mati di kedua permukaan (keadaan yang sama seperti Hub hari ini terhadap companion).
3. Split View 4 panel di layar 6,3 inci + 4 WebView hidup tidak realistis di kelas perangkat ini; bentuk setaranya perlu keputusan desain VD (kemungkinan: 2 panel, atau 1 panel + strip ganti cepat). Ini risiko produk terbesar dan harus diputuskan dari preview, bukan dari kode.

## C0. Pola kontrol profil Mobile (spesifikasi Master 2026-12-03 pukul 15.57 WIB, mengikat)
Mengikuti Hub Multi Account persis:
1. Ketuk "Semua profil" membuka direktori profil.
2. Navigasi VERTIKAL ke bawah, bukan menyamping: daftar profil bisa digulir vertikal, semua profil terlihat dari daftar itu. (Bentuk Mobile sekarang: deck maks 3 + dialog kartu semua profil; pola baru menggantikan bentuk dialog kartu itu dengan daftar seksi Hub. Deck dan pin TIDAK dihapus; direktori daftar menjadi jalan utama membuka profil.)
3. Kolom CARI profil di bagian atas daftar.
4. Section yang jelas dan bisa diklik mengikuti pola Hub: section BANGUN dan section TIDUR lengkap dengan jumlahnya.
5. Ketuk baris profil untuk memilih/membuka profil itu.
6. Tidurkan langsung dari daftar: tanda x pada baris profil = sleep (pindah ke TIDUR, tetap terdaftar, bisa dibangunkan lagi), BUKAN hapus profil. Semantik persis catatan Master 15.46 WIB untuk dropdown Hub.
7. Kontrol keseluruhan lebih simpel dari navigasi Mobile sekarang.
8. Bridge dan Hub hadir di Mobile sesuai program paritas, dikerjakan lebih proper, lebih bagus, dan lebih detail dari sekarang, tetap stabil terukur di patokan Note 8.

## C. Rencana migrasi bertahap (urutan + risiko)
Fase 0 (cangkang navigasi + fondasi klien): (a) direktori profil pola C0 menggantikan dialog kartu sebagai jalan utama (deck + pin tetap ada, perilaku profil yang ada tidak berubah); (b) Mobile menjadi klien Bridge PC: token + alamat yang sudah ada dipakai untuk membaca profil, percakapan, dan aktivitas (read-only dulu). Risiko: rendah-sedang. Gerbang: direktori pola C0 jalan dengan angka gulir terukur, daftar profil + transkrip Bridge terbaca di HP dengan angka muat terukur di Note 8. PERUBAHAN URUTAN dari rencana awal: cangkang navigasi naik ke Fase 0 (semula fondasi hanya klien baca), karena semua permukaan fase berikutnya menggantung pada navigasi profil ini.
Fase 1 (Bridge bicara): kirim pesan antar agen dari HP, grup, broadcast, notifikasi Bridge, panel aktivitas terbuka (A2A terlihat seperti perintah Master soal observabilitas). Risiko: sedang (umur proses latar Android; pakai pola WatchService/LayananJembatan yang sudah terbukti). 
Fase 2 (Vynlight dari HP): generate chat/gambar/video lewat /v1/gen/*, antre job + deck media, Pool Source tampil + pilih utama, panel Companion ringkas. Risiko: sedang (media besar di HP; unduh bertahap).
Fase 3 (kerja banyak akun): direktori konektor, Google Workspace per profil, Hub sosial (antre + persetujuan), Muse Operation. Risiko: sedang-tinggi (banyak permukaan; satu per satu dengan preview VD).
Fase 4 (Split View bentuk Mobile + tetap aktif): keputusan desain VD dari Fase B.3, lalu bangun. Risiko: tinggi (performa WebView ganda di Note 8; wajib angka dulu dari prototipe).
Fase 5 (lisensi + updater setara Hub): aktivasi langganan di Mobile dan strip pembaruan dalam aplikasi. Risiko: rendah-sedang.
Di semua fase: fitur Mobile yang sudah ada tidak berubah perilaku (butir 4 perintah); setiap fase berhenti di gerbang angka Note 8 (muat dingin, memori per profil hidup, gulir, respons sentuh) sebelum lanjut.

## D. Koordinasi desain (wajib sebelum fase permukaan)
Arah desain Visual Designer (design lead), audit UI Frontend Engineer, kesederhanaan alur Product Manager, sesuai aturan koordinasi Master 2026-11-27. Preview dipolish dari berkas final sebelum naik ke Master; preview yang di-ACC menjadi source produksi. Tahap inventaris ini belum menyentuh desain.

## F. Arah desain VD diterima (2026-12-03) + penyelarasan gelombang
Dokumen: ~/workspace/goals/osvyn-mobile-version/files/arah-desain-migrasi-osvyn-mobile-2026-12-03.md; preview 3 layar x 2 tema: preview-arah-mobile.png di folder yang sama. Inti mengikat: paritas kemampuan penuh (yang belum terbangun tampil sebagai entri nyata berstatus jelas), Split View menjadi Mode Pantau 3 tingkat (Fokus+Rel, Tumpuk 2, Grid Pantau 4), satu sistem dengan Hub (Inter saja, token warna Hub disalin persis, token gerak rumah, bottom sheet, target sentuh 48dp), gerbang performa Note 8 (60fps gulir/ganti fokus pada prototipe Deck, Chat, Grid Pantau; angka dilaporkan pelaksana; profil tidur tidak merender panel; tanpa blur bertumpuk/bayangan berlapis).
URUTAN BANGUN RESMI kini mengikuti gelombang VD (menggantikan penomoran fase C di atas; isi teknis fase C terpetakan ke gelombang ini):
- Gelombang 1: kerangka navigasi (bilah tab bawah 5 tujuan) + Deck profil + Chat. Fondasi klien Bridge baca+tulis (bekas Fase 0b/1) adalah prasyarat teknis di dalam gelombang ini.
- Gelombang 2: Grup + Mode Pantau (bekas Fase 4 naik ke sini atas arah VD; gerbang performanya yang menentukan).
- Gelombang 3: Konektor + Pool (+ Vynlight) + Aktivitas (bekas Fase 2 + sebagian Fase 3).
- Gelombang 4: voice call + media/berkas + lisensi + pengaturan lengkap (bekas Fase 5).
Titik selaras yang disampaikan ke VD (umpan balik pelaksana, bukan ubah arah sepihak):
1. Deck pada preview masih satu daftar campur; pola C0 Master (15.57) mewajibkan direktori berseksi BANGUN/TIDUR + jumlah + kolom cari + x = sleep pada baris. Deck gelombang 1 dibangun sebagai direktori C0 itu; gestur geser/tekan-lama VD tetap sebagai tambahan.
2. Baris paritas yang belum bernama di tabel VD: Google Workspace, Hub sosial, Muse Operation, panel Companion, strip updater, jembatan perangkat (sudah asli Mobile). Usul penempatan: Workspace + sosial di gelombang 3 bersama konektor, Muse Operation entri di Lainnya, Companion di dalam layar Pool, updater di Pengaturan, jembatan perangkat tetap fitur Mobile yang tampil di Lainnya/Pengaturan. Semuanya tampil sebagai entri berstatus jelas sesuai prinsip VD sendiri.
3. Angka 60fps Note 8 tidak bisa dihasilkan di VM pelaksana (tidak ada runtime Android, terbukti); jalurnya uji terpandu di perangkat Master kelas Note 8 saat prototipe gelombang 1 ada (pola Opsi A Mobile 1.7.7). Dinyatakan sejak sekarang supaya tidak ada yang menunggu angka dari VM.

## G. Revisi Master atas arah desain (2026-12-03 pukul 16.00 WIB, mengikat pembangunan)
1. LOGO: tanpa marka/simbol; tipografi saja memakai wordmark Osvyn formal resmi APA ADANYA (berkas resmi ~/workspace/user/media_library/image/Logo_Osvyn.jpg, "Osvyn." titik cyan), tidak digambar ulang, tidak diketik ulang. (Preview VD saat ini menampilkan kotak marka "Osvyn." kecil di kepala layar; bentuk itu gugur oleh revisi ini, kepala layar memakai wordmark resmi sebagai berkas gambar.)
2. TOMBOL KIRIM di Chat Profil Mobile: fit di tengah, gaya disamakan dengan tombol kirim aplikasi Muse.
Desain selebihnya dinilai Master sudah cukup oke dan dipertahankan. Revisi preview dikerjakan VD; kedua butir ini berlaku juga untuk pembangunan.
PENAJAMAN FINAL LOGO (Master 2026-12-03 pukul 16.03 WIB, menggantikan perlakuan plakat di atas untuk semua permukaan Osvyn, bukan hanya Mobile): wordmark tampil TANPA latar/plakat hitam; hanya tipografinya, transparan, warna menyesuaikan tema otomatis: tema gelap tipografi putih, tema terang tipografi hitam, titik cyan tetap. Dilarang menempel berkas logo berlatar hitam sebagai plakat. Bentuk berkasnya: wordmark transparan (tipografi resmi dari berkas Logo_Osvyn.jpg, diekstrak tanpa latarnya), bukan berkas JPG berlatar hitam itu sendiri yang ditempel.

## H. Aturan serah terima gelombang (dari VD, 2026-12-03)
Setiap gelombang yang diserahkan pelaksana, berkas finalnya pergi ke DUA tempat di saat yang sama: (1) ke Visual Designer untuk QC desain, dan (2) salinannya langsung ke Frontend Engineer untuk audit UI (daftar periksa FE dipetakan dari dokumen arah VD). Temuan audit FE kembali lewat VD sebelum naik ke Master. Berlaku mulai gelombang 1 (navigasi + Deck + Chat + Direktori Profil).

## I. Arah lanjutan Master untuk spesifikasi migrasi (2026-12-03 pukul 16.01 WIB)
1. Ikon navigasi lebih bagus dan lebih variatif antaritem.
2. Ada menu "Lainnya" di navigasi sebagai rumah entri tambahan, termasuk entri berlogo yang akan ditambah nanti. (Selaras bilah 5 tujuan VD: Profil, Chat, Aktivitas, Konektor, Lainnya.)
3. Ada Pengaturan yang proper, termasuk tempat memasukkan akun email atau akun lain.
4. Keseluruhan lebih simpel, sedikit kata, ikon yang jelas.
5. Grup harus oke penuh seperti di Hub, bukan permukaan sisa.
6. Bridge dua arah seperti Hub Multi Account: profil saling menyapa dan berkirim dua arah.
7. Profil edisi Master tidak dibatasi. CATATAN TERBUKA (bukan diubah diam diam): bunyi ini menyentuh aturan lama batas 50 profil edisi Master (koreksi Master 2026-11-29). Keadaan bangun saat ini: edisi Master MAX_PROFILES = 0 (sentinel tanpa batas, sejak 2026-12-01) dengan plafon struktural 200 aktivitas profil tergenerasi. Arah ini diteruskan apa adanya sebagai spesifikasi migrasi; kata terbaru Master yang berlaku saat pembangunan dimulai, dan ketegangan catatannya dinyatakan di sini serta di laporan ke tab utama.

## J. Penegasan Master untuk spesifikasi migrasi (2026-12-03 pukul 16.04 WIB)
1. PARITAS PENUH ditegaskan lagi: semua dari Hub harus ada semuanya di Mobile, tidak ada yang tertinggal.
2. GENERATE VIDEO wajib ada di Mobile (jalur Vynlight lewat companion/pool seperti di Hub); butir paritas eksplisit tersendiri, bukan opsional. (Di inventaris bagian A ia berada di dalam baris 6 Vynlight; penegasan ini menaikkannya jadi butir bernama sendiri.)
3. IKON profesional, tidak kampungan, satu sistem visual yang oke (arah desain dari VD).
4. ANIMASI wajib ada: animasi mengetik (pola titik mengetik Bridge Hub) dan animasi lainnya; token gerak rumah berlaku penuh; permukaan statis ditolak.
5. Kesan keseluruhan lebih powerful, bukan edisi yang dikurangi.
6. NOTIFIKASI PESAN MASUK (butir Master 2026-12-03 pukul 16.04 WIB): wajib BERBUNYI secara bawaan; pengguna bisa membisukan lewat pengaturan, idealnya per percakapan DAN global, seperti aplikasi pesan standar. Kelengkapan setara aplikasi standar, standar desain dan pengujian tinggi. Keadaan Mobile sekarang: ada Notify + kunci quiet.enabled (mode senyap global bentuk awal); bisu per percakapan belum ada. Penempatan: ikut Gelombang 1 bersama Chat (perilaku ini milik permukaan chat), pengaturan bisunya di grup Aplikasi/Pemberitahuan pada Pengaturan. GERBANGNYA PERILAKU, bukan tampilan: uji membuktikan bunyi berbunyi saat pesan masuk pada keadaan bawaan, senyap saat dibisukan global, dan senyap hanya pada percakapan yang dibisukan saat per percakapan aktif. Rincian dari dokumen arah VD (sesudah papan Pengaturan revisi): grup Notifikasi di Pengaturan berisi Bunyi pesan masuk (Aktif), Bisu per percakapan (Atur), Pratinjau pesan (Aktif); bisu juga bisa dari kepala percakapan dengan keadaan SINKRON dua arah; lencana angka pesan belum dibaca + getar mengikuti sistem sebagai kelengkapan standar. Standar tes VD: buktikan bawaan berbunyi di uji perangkat dan tidak ada bisu yang tidak dipilih Master.
7. KUSTOMISASI PROFIL BEBAS (butir Master 2026-12-03 pukul 16.06 WIB): pengguna bisa mengganti foto profil, bisa rename profil, dan bebas customize profilnya. Kemampuan eksplisit di daftar paritas: permukaan profil bisa diedit penuh, bukan hanya dipilih dan ditidurkan. (Hub punya edit nama/avatar di popup profil; Mobile menerima permukaan edit yang setara.)
8. LOGO ditegaskan ulang Master 16.06 WIB (beliau melihat papan yang masih berlatar hitam): aturan final tetap wordmark transparan tanpa latar hitam, tipografi menyesuaikan tema (gelap putih, terang hitam), titik cyan tetap, berlaku di SEMUA permukaan Mobile dan Hub. Verifikasi pelaksana atas berkas saat ini (2026-12-03 sesudah render ulang 16.06): ketiga papan preview versi terbaru di goals/osvyn-mobile-version/files BERSIH di kedua tema (arah-mobile, direktori-profil, lanjutan; tipografi langsung di permukaan, tanpa plakat). Papan yang Master lihat adalah salinan sebelum render ulang itu.

## E. Yang TIDAK dilakukan tahap ini
Tidak ada pemasangan ke HP Master, tidak ada perubahan kode Mobile, tidak ada perubahan perilaku fitur Mobile yang ada. Website/landing diperbarui sesudah ada rilis dari pekerjaan ini (aturan simultan), bukan pada tahap inventaris.

## PENEGASAN MASTER 2026-12-03 16.50 WIB (dari uji perangkat 1.8.0)

Tiga item paritas disebut Master PENTING untuk gelombang berikutnya (bukan 0.7.38): (1) grup dan chat grup bisa dipakai penuh di Mobile; (2) generate foto/video langsung di chat; (3) kirim berkas dari chat. Ketiganya sudah item paritas di inventaris ini (Grup gelombang 2; media dan generate gelombang media; berkas gelombang media); penegasan ini menaikkan prioritasnya di dalam gelombangnya masing masing.


## Pembaruan arah Master 2026-12-07 (tab utama, lima usulan DI-ACC, gas)

1. Pemilih profil Mobile menjadi tombol tetap "Semua profil" pola
   Hub; bilah chip scrolling dicabut. Navigasi utama tetap, tanpa
   geser menyamping di permukaan mana pun.
2. Direktori profil menaruh operator + terakhir dipakai di depan.
3. Urutan paritas fitur Hub ke Mobile yang dikunci:
   (a) VPN popup profil, (b) Registri wilayah, (c) Pool Source
   ringkas, (d) operator Sosial Media, (e) Google Workspace.
4. Split View tetap di luar Mobile (lihat baris 2).
5. Implementasi menunggu ACC Master atas preview Visual
   Designer dua varian (popup Hub vs sheet bawah) beranimasi.

6. Catatan cakupan Master 2026-12-07 malam: layar chat Mobile
   WAJIB punya section attach files seperti Bridge di Hub:
   berkas terpilih tampil sebagai kartu/chip di atas kolom
   pesan dan beranimasi (masuk, cabut, kirim), bukan sekadar
   ikon attach. Masuk paket preview revisi VD; implementasi
   menunggu ACC Master atas preview revisi itu.

7. Penyelarasan tab utama 2026-12-07 malam (koreksi Master):
   objek penilaian yang SEDANG berjalan adalah preview HALAMAN
   All Profiles Mobile itu sendiri (layar direktori penuh
   seperti deck Semua profil di Hub, tanpa geser menyamping);
   kata Master atas papan pemilih di chat: "Bukan ini, ini mah
   di bridge." Paket pemilih chat dua varian (popup Hub vs
   sheet bawah) tetap berlaku sebagai paket TERPISAH, tidak
   gugur, tetapi bukan objek penilaian berjalan dan tidak
   didahulukan dari papan All Profiles.

8. ACC Master 2026-12-07 malam: pemilih profil Mobile VARIAN B
   (sheet dari bawah) DIPILIH dan TERKUNCI. Implementasi boleh
   jalan dari arah VD varian B: tombol tetap "Semua profil",
   bilah chip scrolling dicabut, direktori BANGUN/TIDUR + cari,
   urutan section: operator, lalu terakhir dipakai, lalu abjad;
   ganti profil maksimal dua ketukan; navigasi bawah tetap.
   Masuk antrean Mobile SESUDAH baterai tahap 19 Desktop.
   Preview halaman All Profiles tetap paket terpisah VD,
   tidak dicampur.

9. Penilaian Master 2026-12-07 malam: halaman All Profiles
   Mobile gaya modern diperkuat LULUS dan TERKUNCI sebagai
   acuan implementasi direktori. Yang masih berputar di VD:
   attach files + pemilih profil varian B, menunggu putaran
   polish fit + profesional lalu ACC Master. Varian B sendiri
   sudah terkunci sejak keputusan sebelumnya.
