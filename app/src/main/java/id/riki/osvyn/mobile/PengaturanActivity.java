package id.riki.osvyn.mobile;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
        et.setBackground(round(darkTheme ? 0xFF1E1E24 : 0xFFF1F1F4, 12, 0));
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

    private void bangunTampilan() {
        isi.addView(kepalaGrup("TAMPILAN"));
        int pilihan = BridgeState.temaPilihan(this);
        String nama = pilihan == 1 ? "Gelap" : pilihan == 2 ? "Terang" : "Ikuti ponsel";
        isi.addView(barisMenu("Tema", nama, v -> {
            int berikut = (BridgeState.temaPilihan(this) + 1) % 3;
            BridgeState.setTemaPilihan(this, berikut);
            recreate();
        }));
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
