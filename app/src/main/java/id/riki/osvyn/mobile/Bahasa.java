package id.riki.osvyn.mobile;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Map;

/**
 * Bahasa antarmuka (1.9.5, perintah Master 2026-12-19): 14 bahasa
 * Asia, pilihan tersimpan di HubState kunci bahasa.pilihan dan
 * langsung berlaku lewat recreate layar, tanpa restart paksa
 * aplikasi. Kamus di BahasaData berkunci teks sumber persis yang
 * tampil di 1.9.4 (campuran Indonesia dan Inggris); teks yang
 * tidak ada di kamus tampil apa adanya, jadi nama profil dan isi
 * pesan pengguna tidak pernah diubah. Terjemahan dipasang di
 * titik sempit pembuat teks (tv di TabDasar, MainActivity,
 * SectionTambahan, label NavBar, Toast) plus sapuan pohon view
 * saat layar resume untuk teks dinamis.
 */
public final class Bahasa {

    public static final String[] KODE = {
            "id", "en", "vi", "th", "ms", "fil", "zh-Hans", "zh-Hant",
            "ja", "ko", "hi", "bn", "my", "km"};

    /** Nama bahasa dalam bahasanya sendiri, untuk pemilih. */
    public static final String[] NAMA_ASLI = {
            "Bahasa Indonesia", "English", "Tiếng Việt", "ภาษาไทย",
            "Bahasa Melayu", "Filipino", "简体中文", "繁體中文",
            "日本語", "한국어", "हिन्दी", "বাংলা", "မြန်မာ", "ខ្មែរ"};

    /** Nama bahasa dalam Bahasa Indonesia, keterangan pemilih. */
    public static final String[] NAMA_ID = {
            "Indonesia", "Inggris", "Vietnam", "Thai", "Melayu",
            "Filipino", "Mandarin Sederhana", "Mandarin Tradisional",
            "Jepang", "Korea", "Hindi", "Bengali", "Myanmar", "Khmer"};

    private Bahasa() {
    }

    public static String pilihan(Context ctx) {
        String k = HubState.get(ctx, "bahasa.pilihan", "id");
        for (String sah : KODE) if (sah.equals(k)) return k;
        return "id";
    }

    public static void simpan(Context ctx, String kode) {
        HubState.set(ctx, "bahasa.pilihan", kode);
    }

    public static String namaAktif(Context ctx) {
        String k = pilihan(ctx);
        for (int i = 0; i < KODE.length; i++) {
            if (KODE[i].equals(k)) return NAMA_ASLI[i];
        }
        return NAMA_ASLI[0];
    }

    /** Terjemahkan satu teks antarmuka ke bahasa pilihan. */
    public static String t(Context ctx, String teks) {
        if (teks == null || teks.isEmpty()) return teks;
        Map<String, String> kamus = BahasaData.kamus(pilihan(ctx));
        if (kamus == null) return teks;
        String pas = kamus.get(teks);
        if (pas != null) return pas;
        // Teks gabungan dinamis: ganti potongan awal dan akhir yang
        // dikenal kamus, sisanya (nama, angka) tetap apa adanya.
        String hasil = teks;
        String awalTerpanjang = null;
        String akhirTerpanjang = null;
        for (String kunci : kamus.keySet()) {
            if (kunci.length() < 3) continue;
            if (hasil.startsWith(kunci) && hasil.length() > kunci.length()
                    && (awalTerpanjang == null
                    || kunci.length() > awalTerpanjang.length())) {
                awalTerpanjang = kunci;
            }
            if (hasil.endsWith(kunci) && hasil.length() > kunci.length()
                    && (akhirTerpanjang == null
                    || kunci.length() > akhirTerpanjang.length())) {
                akhirTerpanjang = kunci;
            }
        }
        if (awalTerpanjang != null) {
            hasil = kamus.get(awalTerpanjang)
                    + hasil.substring(awalTerpanjang.length());
        }
        if (akhirTerpanjang != null && hasil.endsWith(akhirTerpanjang)
                && hasil.length() > akhirTerpanjang.length()) {
            hasil = hasil.substring(0, hasil.length() - akhirTerpanjang.length())
                    + kamus.get(akhirTerpanjang);
        }
        return hasil;
    }

    /** Sapu pohon view: terjemahkan teks dan hint yang dikenal. */
    public static void pohon(Context ctx, View akar) {
        if (akar == null) return;
        if (akar instanceof TextView && !(akar instanceof EditText)) {
            TextView tv = (TextView) akar;
            CharSequence teks = tv.getText();
            if (teks != null && teks.length() > 0) {
                String baru = t(ctx, teks.toString());
                if (!baru.equals(teks.toString())) tv.setText(baru);
            }
        }
        if (akar instanceof EditText) {
            CharSequence hint = ((EditText) akar).getHint();
            if (hint != null && hint.length() > 0) {
                String baru = t(ctx, hint.toString());
                if (!baru.equals(hint.toString())) {
                    ((EditText) akar).setHint(baru);
                }
            }
        }
        CharSequence cd = akar.getContentDescription();
        if (cd != null && cd.length() > 0) {
            String baru = t(ctx, cd.toString());
            if (!baru.equals(cd.toString())) akar.setContentDescription(baru);
        }
        if (akar instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) akar;
            for (int i = 0; i < g.getChildCount(); i++) {
                pohon(ctx, g.getChildAt(i));
            }
        }
    }

    /** Pengganti Toast.makeText yang menerjemahkan pesannya. */
    public static Toast toast(Context ctx, CharSequence teks, int durasi) {
        return Toast.makeText(ctx,
                teks == null ? null : t(ctx, teks.toString()), durasi);
    }
}
