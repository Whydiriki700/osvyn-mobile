package id.riki.osvyn.mobile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pengurai bahasa alami operator Mobile (tahap 4, cermin
 * opUraiBahasa Hub di paket-pasca0773/src/hub.html): murni,
 * tanpa Android, teruji harness di VM. Hasil uraian HANYA
 * boleh mendarat ke kunci yang ada di registri Hub yang
 * dimuat dari GET /v1/operator; di luar itu ditolak dengan
 * penjelasan, nol eksekusi bebas. Katalog label cermin
 * OP_KATALOG Hub; registri Hub tetap penentu akhir
 * (risiko, idempoten, identitas) di POST /v1/operator.
 */
public final class PenguraiOperator {

    public static final class Entri {
        public final String kunci;
        public final String label;
        public final boolean target;
        public final String kelas;
        public final boolean massal;
        public final String param;
        public final String arah;

        Entri(String kunci, String label, boolean target, String kelas,
              boolean massal, String param, String arah) {
            this.kunci = kunci;
            this.label = label;
            this.target = target;
            this.kelas = kelas;
            this.massal = massal;
            this.param = param;
            this.arah = arah;
        }
    }

    public static final class Profil {
        public final String id;
        public final String nama;
        public final String status;

        public Profil(String id, String nama, String status) {
            this.id = id == null ? "" : id;
            this.nama = nama == null ? "" : nama;
            this.status = status == null ? "" : status;
        }
    }

    public static final class Hasil {
        public final Entri entri;
        public final Profil target;
        public final boolean berisiko;
        public final boolean perluKonfirmasi;
        /** Sasaran massal terhitung; kosong bila bukan massal. */
        public final List<Profil> sasaranMassal;
        /** Ids urutan deck; hanya terisi untuk param urutan. */
        public final List<String> idsUrutan;
        /** Penjelasan penolakan; null bila uraian sah. */
        public final String ditolak;

        Hasil(Entri entri, Profil target, boolean berisiko,
              List<Profil> sasaranMassal, List<String> idsUrutan, String ditolak) {
            this.entri = entri;
            this.target = target;
            this.berisiko = berisiko;
            this.perluKonfirmasi = berisiko || (entri != null && entri.massal);
            this.sasaranMassal = sasaranMassal;
            this.idsUrutan = idsUrutan;
            this.ditolak = ditolak;
        }

        public boolean sah() {
            return entri != null && ditolak == null;
        }
    }

    static final Entri[] KATALOG = {
        new Entri("navigasi.pusat_akun", "Buka Pusat Akun Meta", true, "langsung", false, "", ""),
        new Entri("navigasi.muse", "Buka Muse", true, "langsung", false, "", ""),
        new Entri("profil.bangunkan", "Bangunkan profil", true, "langsung", false, "", ""),
        new Entri("profil.tidurkan", "Tidurkan profil", true, "langsung", false, "", ""),
        new Entri("split.panel_bangunkan", "Bangunkan anggota panel Split View", true, "langsung", false, "", ""),
        new Entri("split.panel_tidurkan", "Tidurkan anggota panel Split View", true, "langsung", false, "", ""),
        new Entri("profil.ganti_nama", "Ganti nama profil", true, "langsung", false, "nama", ""),
        new Entri("profil.tetap_bangun", "Atur tetap bangun profil", true, "langsung", false, "nilai", ""),
        new Entri("profil.tambah", "Tambah profil baru", false, "cakupan", false, "nama", ""),
        new Entri("profil.tidurkan", "Tidurkan semua profil", false, "cakupan", true, "", "tidur"),
        new Entri("profil.bangunkan", "Bangunkan semua profil", false, "cakupan", true, "", "bangun"),
        new Entri("profil.hapus", "Hapus profil", true, "ketat", false, "", ""),
        new Entri("profil.simpan_urutan", "Simpan urutan deck saat ini", false, "langsung", false, "urutan", ""),
        new Entri("profil.tidur_daftar", "Daftar profil yang tidur", false, "langsung", false, "", ""),
        new Entri("profil.aktif", "Profil aktif saat ini", false, "langsung", false, "", ""),
        new Entri("split.buka", "Buka Split View dengan profil", true, "langsung", false, "", ""),
        new Entri("split.tutup", "Tutup Split View", false, "langsung", false, "", ""),
        new Entri("split.status", "Status Split View", false, "langsung", false, "", ""),
        new Entri("split.pemilih_tutup", "Tutup pemilih Split View", false, "langsung", false, "", ""),
        new Entri("panel.sembunyikan", "Sembunyikan panel profil", false, "langsung", false, "", ""),
        new Entri("jaringan.vpn_keadaan", "Keadaan VPN semua profil", false, "langsung", false, "", ""),
        new Entri("jaringan.proxy_info", "Info proxy profil", true, "langsung", false, "", ""),
        new Entri("jaringan.proxy_uji", "Uji proxy profil", true, "langsung", false, "", ""),
        new Entri("jaringan.zona_simpan", "Atur zona waktu profil", true, "langsung", false, "teks", ""),
        new Entri("companion.status", "Status Vynlight Api dan pool", false, "langsung", false, "", ""),
        new Entri("companion.uji", "Uji Vynlight Api", false, "langsung", false, "", ""),
        new Entri("companion.sumber_baca", "Baca sumber pool", false, "langsung", false, "", ""),
        new Entri("companion.impor", "Impor sesi profil ke pool", true, "cakupan", false, "", ""),
        new Entri("registri.keadaan", "Keadaan registri konteks", false, "langsung", false, "", ""),
        new Entri("gemini.kunci_status", "Status kunci Gemini", false, "langsung", false, "", ""),
        new Entri("bridge.info", "Info Bridge", false, "langsung", false, "", ""),
        new Entri("bridge.buka", "Buka Bridge", false, "langsung", false, "", ""),
        new Entri("bridge.tutup", "Tutup Bridge", false, "langsung", false, "", ""),
        new Entri("hp.keadaan", "Keadaan HP", false, "langsung", false, "", ""),
        new Entri("hp.buat_kode", "Buat kode pasangan HP", false, "cakupan", false, "", ""),
        new Entri("hp.putus", "Putuskan HP", false, "cakupan", false, "", ""),
        new Entri("hp.saklar_mati", "Atur saklar mati HP", false, "cakupan", false, "nilai", ""),
        new Entri("google.keadaan", "Keadaan Google Workspace", false, "langsung", false, "", ""),
        new Entri("google.data", "Data layanan Google", false, "langsung", false, "teks", ""),
        new Entri("google.tautan_status", "Status tautan Google", false, "langsung", false, "", ""),
        new Entri("google.tautan_mulai", "Mulai tautan Google", false, "cakupan", false, "", ""),
        new Entri("sosial.keadaan", "Keadaan sosial media", false, "langsung", false, "", ""),
        new Entri("sosial.antre_keadaan", "Keadaan antrean sosial", false, "langsung", false, "", ""),
        new Entri("sosial.operator_keadaan", "Keadaan operator sosial", false, "langsung", false, "", ""),
        new Entri("aktivitas.data", "Data aktivitas", false, "langsung", false, "", ""),
        new Entri("aktivitas.jadwal_baca", "Baca jadwal grup", false, "langsung", false, "", ""),
        new Entri("sistem.tema_baca", "Tema Hub saat ini", false, "langsung", false, "", ""),
        new Entri("sistem.bahasa_baca", "Bahasa Hub saat ini", false, "langsung", false, "", ""),
        new Entri("sistem.info_paket", "Info paket dan lisensi", false, "langsung", false, "", ""),
        new Entri("sistem.versi", "Versi aplikasi", false, "langsung", false, "", ""),
        new Entri("direktori.keadaan", "Keadaan direktori layanan", false, "langsung", false, "", ""),
    };

    private PenguraiOperator() {
    }

    /**
     * Urai perintah bahasa alami. risikoRegistri adalah peta
     * kunci ke risiko dari GET /v1/operator; entri katalog
     * yang kuncinya tidak ada di peta itu tidak pernah dipilih.
     */
    public static Hasil urai(String perintah, List<Profil> profil,
                             Map<String, String> risikoRegistri) {
        List<Profil> daftar = profil == null ? new ArrayList<>() : profil;
        if (risikoRegistri == null || risikoRegistri.isEmpty()) {
            return new Hasil(null, null, false, new ArrayList<>(), new ArrayList<>(),
                    "Registri operator dari Hub belum termuat, perintah tidak dijalankan.");
        }
        String q = perintah == null ? "" : perintah.trim().toLowerCase(Locale.ROOT);
        if (q.indexOf(' ') < 0) {
            return new Hasil(null, null, false, new ArrayList<>(), new ArrayList<>(),
                    "Tulis perintah lengkap, mis. tidurkan Luna atau buka Bridge.");
        }
        String[] kata = q.split("\\s+");
        Profil target = null;
        for (Profil p : daftar) {
            String nama = p.nama.trim().toLowerCase(Locale.ROOT);
            if (!nama.isEmpty() && q.contains(nama)
                    && (target == null || nama.length() > target.nama.trim().length())) {
                target = p;
            }
        }
        Entri terbaik = null;
        int skorTerbaik = 0;
        for (Entri entri : KATALOG) {
            if (!risikoRegistri.containsKey(entri.kunci)) continue;
            String label = entri.label.toLowerCase(Locale.ROOT);
            int skor = 0;
            for (String k : kata) {
                if (k.length() > 2 && label.contains(k)) skor++;
            }
            if (skor > skorTerbaik) {
                skorTerbaik = skor;
                terbaik = entri;
            }
        }
        if (terbaik == null || skorTerbaik < 1
                || (terbaik.target && target == null && kata.length < 3)) {
            return new Hasil(null, null, false, new ArrayList<>(), new ArrayList<>(),
                    "Perintah itu di luar registri operator dan tidak dijalankan.");
        }
        boolean berisiko = !"langsung".equals(terbaik.kelas)
                || "ubah-sensitif".equals(risikoRegistri.get(terbaik.kunci));
        List<Profil> sasaran = new ArrayList<>();
        if (terbaik.massal) {
            for (Profil p : daftar) {
                boolean bangun = "aktif".equals(p.status) || "dibuka".equals(p.status);
                if ("tidur".equals(terbaik.arah) ? bangun : !bangun) sasaran.add(p);
            }
        }
        List<String> ids = new ArrayList<>();
        if ("urutan".equals(terbaik.param)) {
            for (Profil p : daftar) ids.add(p.id);
        }
        return new Hasil(terbaik, terbaik.target ? target : null, berisiko,
                sasaran, ids, null);
    }
}
