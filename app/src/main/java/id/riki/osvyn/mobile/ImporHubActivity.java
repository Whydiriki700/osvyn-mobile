package id.riki.osvyn.mobile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/**
 * Impor profil Hub ke HP (paket Operator Mobile tahap 4,
 * vonis audit tahap 1, papan ACC Master 2026-12-10): pemilih
 * dari GET /v1/profiles, konfirmasi jujur sebelum impor,
 * nama dan foto avatar berpindah utuh, sesi login tidak
 * berpindah (login satu kali di HP), zona waktu tidak ikut,
 * salinan satu kali bukan tautan sinkron.
 */
public class ImporHubActivity extends TabDasar {

    private JSONArray profilHub;
    private int terpilih = -1;
    private LinearLayout daftar;
    private TextView tombolLanjut;

    /** Ubin avatar persis papan: foto bila ada, huruf awal bila tidak. */
    static View ubinAvatar(Context ctx, String nama, Bitmap foto,
                           int ukuran, int ink, int bg) {
        if (foto != null) {
            ImageView iv = new ImageView(ctx);
            iv.setImageBitmap(foto);
            iv.setLayoutParams(new LinearLayout.LayoutParams(ukuran, ukuran));
            return iv;
        }
        TextView t = new TextView(ctx);
        String bersih = nama == null ? "" : nama.trim();
        String awal = bersih.isEmpty() ? "?"
                : bersih.substring(0, Math.min(2, bersih.length())).toUpperCase();
        t.setText(awal);
        t.setTextSize(13);
        t.setTextColor(bg);
        t.setTypeface(Fonts.semibold(ctx));
        t.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setColor(ink);
        g.setCornerRadius(ukuran * 0.28f);
        t.setBackground(g);
        t.setLayoutParams(new LinearLayout.LayoutParams(ukuran, ukuran));
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tampilPemilih();
    }

    private void tampilPemilih() {
        bingkai(NavBar.LAINNYA, "Impor dari Hub");
        isi.addView(tv("Pilih profil Hub untuk masuk ke HP ini", 13, INK3, null));
        SectionTambahan.tambahSection(this, isi);
        daftar = new LinearLayout(this);
        daftar.setOrientation(LinearLayout.VERTICAL);
        isi.addView(daftar);
        tombolLanjut = tombolUtama("Lanjut impor");
        tombolLanjut.setOnClickListener(v -> {
            if (terpilih < 0) {
                Bahasa.toast(this, "Pilih profil dulu", Toast.LENGTH_SHORT).show();
                return;
            }
            tampilKonfirmasi();
        });
        isi.addView(tombolLanjut);
        muat();
    }

    private TextView tombolUtama(String teks) {
        TextView t = tv(teks, 15, 0xFFFFFFFF, Fonts.semibold(this));
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.press(Ui.AKSEN_ISI, Ui.AKSEN_UTAMA_TEKAN, dp(14), 0));
        t.setPadding(dp(16), dp(15), dp(16), dp(15));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20);
        t.setLayoutParams(lp);
        return t;
    }

    private void muat() {
        if (!JembatanKlien.suiteJembatan()) {
            daftar.addView(tv("Impor dari Hub tidak ada di edisi ini.", 13.5f, INK2, null));
            return;
        }
        daftar.addView(rangkaDaftar(3));
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            runOnUiThread(() -> {
                daftar.removeAllViews();
                profilHub = r == null ? null : r.optJSONArray("profil");
                if (profilHub == null || profilHub.length() == 0) {
                    LinearLayout pita = pitaLuring(this::muat);
                    pita.setVisibility(View.VISIBLE);
                    daftar.addView(pita);
                    daftar.addView(tv("Profil Hub tidak terjangkau.", 13.5f, INK2, null));
                    return;
                }
                java.util.Map<String, Bitmap> foto = petaFoto(profilHub);
                for (int i = 0; i < profilHub.length(); i++) {
                    JSONObject p = profilHub.optJSONObject(i);
                    if (p == null) continue;
                    daftar.addView(barisPilih(i, p, foto.get(p.optString("id"))));
                }
            });
        }).start();
    }

    private View barisPilih(int idx, JSONObject p, Bitmap foto) {
        String nama = p.optString("nama", p.optString("id"));
        String status = p.optString("status", "");
        boolean bangun = status.contains("bangun") || status.contains("aktif")
                || status.contains("hidup");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14),
                idx == terpilih ? NavBar.AKSEN : GARIS));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        row.addView(ubinAvatar(this, nama, foto, dp(44), INK, BG));
        LinearLayout teks = new LinearLayout(this);
        teks.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        teks.setLayoutParams(tlp);
        TextView n = tv(nama, 14.5f, INK, Fonts.semibold(this));
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        teks.addView(n);
        teks.addView(tv(bangun ? "Bangun di Hub" : "Tidur di Hub", 12.5f, INK3, null));
        row.addView(teks);
        TextView centang = tv("✓", 18, NavBar.AKSEN, Fonts.semibold(this));
        centang.setVisibility(idx == terpilih ? View.VISIBLE : View.INVISIBLE);
        row.addView(centang);
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            terpilih = idx;
            tombolLanjut.setText("Lanjut impor " + nama);
            muatUlangBaris();
        });
        return row;
    }

    private void muatUlangBaris() {
        // Gambar ulang daftar dari muatan yang sama supaya
        // bingkai terpilih dan centang berpindah.
        java.util.Map<String, Bitmap> foto = petaFoto(profilHub);
        daftar.removeAllViews();
        for (int i = 0; i < profilHub.length(); i++) {
            JSONObject p = profilHub.optJSONObject(i);
            if (p == null) continue;
            daftar.addView(barisPilih(i, p, foto.get(p.optString("id"))));
        }
    }

    private void tampilKonfirmasi() {
        JSONObject p = profilHub.optJSONObject(terpilih);
        if (p == null) return;
        String nama = p.optString("nama", p.optString("id"));
        Bitmap foto = petaFoto(profilHub).get(p.optString("id"));
        bingkai(NavBar.LAINNYA, "Impor " + nama);
        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        kepala.addView(ubinAvatar(this, nama, foto, dp(52), INK, BG));
        LinearLayout kt = new LinearLayout(this);
        kt.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ktlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ktlp.leftMargin = dp(12);
        kt.setLayoutParams(ktlp);
        kt.addView(tv(nama, 16, INK, Fonts.semibold(this)));
        kt.addView(tv("Nama dan foto dari Hub", 12.5f, INK3, null));
        kepala.addView(kt);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(16);
        kepala.setLayoutParams(hlp);
        isi.addView(kepala);

        isi.addView(blok("Berpindah utuh", NavBar.AKSEN,
                "Nama profil dan foto avatar masuk ke HP ini."));
        isi.addView(blok("Tidak berpindah", palet.red,
                "Sesi login tidak ikut. Sesudah impor, login satu kali di HP ini."));
        isi.addView(blok("Tidak ikut", INK,
                "Zona waktu Hub tidak ikut; profil HP memakai zona HP."));
        TextView salinan = tv("Salinan satu kali, bukan tautan sinkron.",
                13.5f, INK, Fonts.semibold(this));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(16);
        salinan.setLayoutParams(slp);
        isi.addView(salinan);

        TextView batal = tv("Batal", 14, NavBar.AKSEN, Fonts.semibold(this));
        batal.setGravity(Gravity.CENTER);
        batal.setPadding(dp(16), dp(14), dp(16), dp(10));
        batal.setOnClickListener(v -> tampilPemilih());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(28);
        batal.setLayoutParams(blp);
        isi.addView(batal);

        TextView impor = tombolUtama("Impor " + nama + " ke HP ini");
        impor.setOnClickListener(v -> lakukanImpor(p, nama));
        isi.addView(impor);
    }

    private View blok(String judul, int warna, String badan) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        b.setLayoutParams(lp);
        b.addView(tv(judul, 14, warna, Fonts.semibold(this)));
        b.addView(tv(badan, 13.5f, INK2, null));
        return b;
    }

    private void lakukanImpor(JSONObject p, String nama) {
        List<ProfileStore.Profile> profiles = ProfileStore.load(this);
        if (!ProfileStore.canAdd(profiles)) {
            Bahasa.toast(this, "Batas profil edisi ini tercapai ("
                    + ProfileStore.MAX_PROFILES + ")", Toast.LENGTH_LONG).show();
            return;
        }
        int slot = ProfileStore.freeSlot(profiles);
        if (slot < 0) {
            Bahasa.toast(this, "Tidak ada slot profil bebas", Toast.LENGTH_LONG).show();
            return;
        }
        String idBaru = "profil-" + System.currentTimeMillis();
        ProfileStore.Profile baru = new ProfileStore.Profile(idBaru, nama, slot, slot - 1);
        String avatar = p.optString("avatar", "");
        if (avatar.startsWith("data:image")) {
            int koma = avatar.indexOf(',');
            if (koma > 0) {
                try {
                    byte[] mentah = Base64.decode(avatar.substring(koma + 1), Base64.DEFAULT);
                    Bitmap bmp = BitmapFactory.decodeByteArray(mentah, 0, mentah.length);
                    if (bmp != null) {
                        int maks = Math.max(bmp.getWidth(), bmp.getHeight());
                        if (maks > 512) {
                            float skala = 512f / maks;
                            bmp = Bitmap.createScaledBitmap(bmp,
                                    Math.max(1, (int) (bmp.getWidth() * skala)),
                                    Math.max(1, (int) (bmp.getHeight() * skala)), true);
                        }
                        File dir = new File(getFilesDir(), "profile_photos");
                        if (!dir.exists()) dir.mkdirs();
                        String berkas = "foto-" + Math.abs(idBaru.hashCode()) + ".jpg";
                        try (FileOutputStream out = new FileOutputStream(new File(dir, berkas))) {
                            bmp.compress(Bitmap.CompressFormat.JPEG, 88, out);
                        }
                        baru.photo = berkas;
                    }
                } catch (Exception ignored) {
                    // Foto rusak: profil tetap masuk dengan avatar huruf.
                }
            }
        }
        profiles.add(baru);
        ProfileStore.save(this, profiles);
        Bahasa.toast(this, nama + " terimpor. Login satu kali di HP ini.",
                Toast.LENGTH_LONG).show();
        Intent in = new Intent(this, MainActivity.class);
        in.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(in);
        finish();
    }
}
