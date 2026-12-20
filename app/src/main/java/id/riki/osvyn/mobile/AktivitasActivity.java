package id.riki.osvyn.mobile;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Aktivitas tab (1.8.0): the live state of the PC Bridge (info,
 * profile readiness) and the newest conversation activity, the same
 * data the Hub's Aktivitas view is built from. Read-only in this
 * wave; the deep activity surfaces arrive with the connector wave.
 */
public class AktivitasActivity extends TabDasar {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout daftar;
    private LinearLayout pita;
    private boolean pernahBerhasil = false;
    private boolean jalan = false;
    private final Runnable putaran = new Runnable() {
        @Override public void run() {
            muat();
            if (jalan) handler.postDelayed(this, 5000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.AKTIVITAS, "Aktivitas");
        pita = pitaLuring(this::muat);
        isi.addView(pita);
        daftar = new LinearLayout(this);
        daftar.setOrientation(LinearLayout.VERTICAL);
        isi.addView(daftar);
        daftar.addView(rangkaDaftar(3));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bahasa.pohon(this, getWindow().getDecorView());
        jalan = true;
        handler.post(putaran);
    }

    @Override
    protected void onPause() {
        super.onPause();
        jalan = false;
        handler.removeCallbacks(putaran);
    }

    private void muat() {
        if (!JembatanKlien.terpasang(this)) {
            daftar.removeAllViews();
            daftar.addView(tv("Belum terhubung ke Hub. Pasang perangkat dulu di halaman Profil.",
                    13, INK3, null));
            return;
        }
        new Thread(() -> {
            JSONObject info = JembatanKlien.get(this, "/v1/info", 4000, 8000);
            JSONObject profil = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            JSONObject perc = JembatanKlien.get(this, "/v1/conversations", 4000, 8000);
            handler.post(() -> gambar(info, profil, perc));
        }).start();
    }

    private void gambar(JSONObject info, JSONObject profil, JSONObject perc) {
        if (info == null) {
            // Offline: the last content stays; only the ribbon shows.
            pita.setVisibility(View.VISIBLE);
            if (!pernahBerhasil) {
                daftar.removeAllViews();
                daftar.addView(tv("Belum ada data. Periksa Hub di PC dan koneksi Tailscale.",
                        12, INK3, null));
            }
            return;
        }
        pita.setVisibility(View.GONE);
        pernahBerhasil = true;
        daftar.removeAllViews();
        int total = 0, siap = 0;
        JSONArray pa = profil == null ? null : profil.optJSONArray("profil");
        if (pa != null) {
            total = pa.length();
            for (int i = 0; i < pa.length(); i++) {
                JSONObject p = pa.optJSONObject(i);
                if (p != null && !"tidur".equals(p.optString("status"))) siap++;
            }
        }
        daftar.addView(barisMenu("Bridge di PC", "Terhubung · port " + info.optInt("port"), null));
        daftar.addView(barisMenu("Profil di Hub", siap + " bangun dari " + total, null));
        daftar.addView(kepalaGrup("PERCAKAPAN TERBARU"));
        JSONArray ca = perc == null ? null : perc.optJSONArray("percakapan");
        if (ca == null || ca.length() == 0) {
            daftar.addView(tv("Belum ada aktivitas percakapan.", 12, INK3, null));
            return;
        }
        // Aturan bersih Aktivitas (paket poles 1.3 tahap 8, ACC
        // Master 2026-12-08): dedupe TAMPIL per pasangan/grup
        // SEBELUM batas 12 (yang tampil aktivitas terbarunya);
        // baris berbentuk kartu dua baris bersih: judul SATU baris
        // (nama profil, bukan id mentah), status teks sekunder
        // kecil di barisnya sendiri, pratinjau di baris sendiri,
        // tanpa chevron pada baris tanpa aksi. Toko Bridge tidak
        // diubah oleh permukaan ini.
        java.util.Set<String> sudah = new java.util.HashSet<>();
        int tampil = 0;
        for (int i = 0; i < ca.length() && tampil < 12; i++) {
            JSONObject c = ca.optJSONObject(i);
            if (c == null) continue;
            String kunci;
            if (c.optBoolean("grup")) {
                kunci = "grup:" + c.optLong("id");
            } else {
                String a = c.optString("a"), b = c.optString("b");
                kunci = "pas:" + (a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a);
            }
            if (!sudah.add(kunci)) continue;
            tampil++;
            daftar.addView(kartuPercakapan(c));
        }
    }

    /** Kartu percakapan bersih dua baris (tahap 8). */
    private View kartuPercakapan(JSONObject c) {
        JSONObject cuplikan = c.optJSONObject("cuplikan");
        String teks = cuplikan == null ? "" : cuplikan.optString("teks", "");
        String arah = null;
        if (cuplikan != null) {
            String dari = cuplikan.optString("dari", "");
            String dariNama = cuplikan.optString("dari_nama", dari);
            String keNama;
            if (c.optBoolean("grup")) {
                keNama = c.optString("nama", "Grup");
            } else if (dari.equals(c.optString("a"))) {
                keNama = c.optString("b_nama", c.optString("b"));
            } else {
                keNama = c.optString("a_nama", c.optString("a"));
            }
            if (!dariNama.isEmpty() && !keNama.isEmpty()) {
                arah = dariNama + " → " + keNama;
            }
        }
        String judulBaris = arah != null ? arah : (c.optBoolean("grup")
                ? c.optString("nama", "Grup")
                : ("master".equals(c.optString("a")) ? c.optString("b_nama")
                        : c.optString("a_nama")));
        LinearLayout kartu = new LinearLayout(this);
        kartu.setOrientation(LinearLayout.VERTICAL);
        kartu.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        kartu.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        kartu.setLayoutParams(lp);
        TextView judul = tv(judulBaris, 14, INK, Fonts.semibold(this));
        judul.setSingleLine(true);
        judul.setEllipsize(android.text.TextUtils.TruncateAt.END);
        kartu.addView(judul);
        TextView status = tv(c.optString("status"), 12, INK3, null);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(2);
        status.setLayoutParams(slp);
        kartu.addView(status);
        if (!teks.isEmpty()) {
            TextView pratinjau = tv(teks, 12, INK3, null);
            pratinjau.setMaxLines(2);
            pratinjau.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = dp(4);
            pratinjau.setLayoutParams(plp);
            kartu.addView(pratinjau);
        }
        return kartu;
    }
}
