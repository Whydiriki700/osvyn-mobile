package id.riki.osvyn.mobile;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;

/**
 * Pengaturan (1.8.0), grouped the VD way: Akun (the place to enter
 * an email account or other accounts, Master's order), Tampilan
 * (theme), Notifikasi (message sound on by default, global and
 * per-conversation mute, preview), Aplikasi (license, version,
 * updates). The notification switches write BridgeState, the same
 * store the chat room header and the poller read.
 */
public class PengaturanActivity extends TabDasar {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.LAINNYA, "Pengaturan");
        bangunAkun();
        bangunTampilan();
        bangunNotifikasi();
        bangunAplikasi();
    }

    private void segar() {
        isi.removeAllViews();
        isi.addView(Ui.wordmark(this, 22));
        TextView h = tv("Pengaturan", 20, INK, Fonts.semibold(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        h.setLayoutParams(lp);
        isi.addView(h);
        bangunAkun();
        bangunTampilan();
        bangunNotifikasi();
        bangunAplikasi();
    }

    // ---------- Akun ----------

    private void bangunAkun() {
        isi.addView(kepalaGrup("AKUN"));
        JSONArray akun = BridgeState.akunList(this);
        for (int i = 0; i < akun.length(); i++) {
            final int idx = i;
            isi.addView(barisMenu(akun.optString(i), "Hapus", v -> {
                BridgeState.akunHapus(this, idx);
                segar();
            }));
        }
        isi.addView(barisMenu("Email", "Tambah", v -> dialogTambahAkun("Email")));
        isi.addView(barisMenu("Akun lain", "Tambah", v -> dialogTambahAkun("Akun")));
    }

    private void dialogTambahAkun(String jenis) {
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, 0));
        card.setPadding(dp(20), dp(16), dp(20), dp(14));
        card.addView(tv("Tambah " + jenis.toLowerCase(), 16, INK, Fonts.semibold(this)));
        EditText et = new EditText(this);
        et.setHint(jenis.equals("Email") ? "nama@email.com" : "Nama akun / layanan");
        et.setTextColor(INK);
        et.setHintTextColor(INK3);
        et.setTextSize(14f);
        et.setTypeface(Fonts.regular(this));
        et.setSingleLine(true);
        et.setBackground(round(warnaRedup(), 12, 0));
        et.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = dp(12);
        et.setLayoutParams(elp);
        card.addView(et);
        TextView simpan = tv("Simpan", 15, NavBar.AKSEN, Fonts.semibold(this));
        simpan.setGravity(Gravity.RIGHT);
        simpan.setPadding(dp(4), dp(14), dp(4), dp(4));
        simpan.setOnClickListener(v -> {
            String nilai = et.getText().toString().trim();
            if (!nilai.isEmpty()) {
                BridgeState.akunTambah(this, nilai);
                dlg.dismiss();
                segar();
            }
        });
        card.addView(simpan);
        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            dlg.getWindow().setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }

    // ---------- Tampilan ----------

    /**
     * Theme picker (1.8.2, VD-locked form): a section inside the
     * existing Settings layout, three rows in Master's order
     * HITAM, PUTIH, KRIM. Each row's swatch depicts THAT theme
     * itself (its own BG, PANEL chip, INK bar) and never follows
     * the active theme; the active row carries the accent outline
     * (AKSEN_KRIM on KRIM, through the resolver's stroke accent)
     * plus the family gradient check badge. Picking applies at
     * once: the value is committed synchronously first, then the
     * screen recreates in the new theme, which is its own live
     * preview. Picking the already-active theme does nothing.
     */
    private void bangunTampilan() {
        isi.addView(kepalaGrup("TAMPILAN"));
        int aktif = Ui.tema(this);
        isi.addView(barisTema(Ui.TEMA_HITAM, "Hitam", "Gelap pekat, kontras tinggi", aktif));
        isi.addView(barisTema(Ui.TEMA_PUTIH, "Putih", "Terang bersih", aktif));
        isi.addView(barisTema(Ui.TEMA_KRIM, "Krim", "Hangat, lembut di mata", aktif));
    }

    private View barisTema(final int tema, String nama, String deskriptor, int temaAktif) {
        final boolean aktif = tema == temaAktif;
        Ui.Palet pTema = Ui.palet(tema);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(18),
                aktif ? palet.aksenGores : GARIS));
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            row.setElevation(dp(2));
        }
        row.setPadding(dp(14), 0, dp(14), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);

        // Swatch: a 44x44 tile painting the theme itself (ground,
        // panel chip with its hairline, one ink bar).
        FrameLayout swatch = new FrameLayout(this);
        swatch.setBackground(round(pTema.bg, 12, pTema.garis));
        swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        View keping = new View(this);
        keping.setBackground(round(pTema.panel, 7, pTema.garis));
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(dp(26), dp(17));
        klp.gravity = Gravity.TOP | Gravity.LEFT;
        klp.leftMargin = dp(6);
        klp.topMargin = dp(6);
        keping.setLayoutParams(klp);
        swatch.addView(keping);
        View batang = new View(this);
        batang.setBackground(round(pTema.ink, 3, 0));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(16), dp(5));
        blp.gravity = Gravity.BOTTOM | Gravity.LEFT;
        blp.leftMargin = dp(6);
        blp.bottomMargin = dp(6);
        batang.setLayoutParams(blp);
        swatch.addView(batang);
        row.addView(swatch);

        LinearLayout teks = new LinearLayout(this);
        teks.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(14);
        teks.setLayoutParams(tlp);
        teks.addView(tv(nama, 15, INK, Fonts.display(this)));
        TextView d = tv(deskriptor, 12.5f, INK2, Fonts.body(this));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(2);
        d.setLayoutParams(dlp);
        teks.addView(d);
        row.addView(teks);

        if (aktif) {
            FrameLayout lencana = Ui.lencanaCentang(this, 26, 15, 0, 0);
            lencana.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
            row.addView(lencana);
        }
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            if (tema == Ui.tema(this)) return;
            BridgeState.setTemaPilihan(this, tema);
            recreate();
        });
        return row;
    }


    // ---------- Notifikasi ----------

    private View barisSaklar(String judul, boolean nyala, View.OnClickListener aksi) {
        return barisMenu(judul, nyala ? "Aktif" : "Mati", aksi);
    }

    private void bangunNotifikasi() {
        isi.addView(kepalaGrup("NOTIFIKASI"));
        isi.addView(barisSaklar("Bunyi pesan masuk", BridgeState.bunyiPesan(this), v -> {
            BridgeState.setBunyiPesan(this, !BridgeState.bunyiPesan(this));
            segar();
        }));
        isi.addView(barisSaklar("Bisu semua percakapan", BridgeState.bisuGlobal(this), v -> {
            BridgeState.setBisuGlobal(this, !BridgeState.bisuGlobal(this));
            segar();
        }));
        isi.addView(barisMenu("Bisu per percakapan", "Atur di ruang chat", null));
        isi.addView(barisSaklar("Pratinjau pesan", BridgeState.pratinjauPesan(this), v -> {
            BridgeState.setPratinjauPesan(this, !BridgeState.pratinjauPesan(this));
            segar();
        }));
    }

    // ---------- Aplikasi ----------

    private void bangunAplikasi() {
        isi.addView(kepalaGrup("APLIKASI"));
        isi.addView(barisMenu("Lisensi",
                ProfileStore.MAX_PROFILES <= 0 ? "Edisi Master" : "Edisi Pengguna", null));
        isi.addView(barisMenu("Versi", JembatanKlien.versiApp(this) + " · Migrasi Hub", null));
        isi.addView(barisMenu("Pembaruan", "Periksa di halaman Profil", v ->
                startActivity(new android.content.Intent(this, MainActivity.class))));
    }
}
