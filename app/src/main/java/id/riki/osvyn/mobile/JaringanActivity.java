package id.riki.osvyn.mobile;

import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;

/** Dashboard Jaringan 1.9.9: config WireGuard berbendera besar,
 *  timezone per profil, impor config, alamat Bridge. Settings
 *  lama cukup satu baris pintu masuk ke halaman ini. */
public class JaringanActivity extends TabDasar {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.LAINNYA, "Jaringan");
        bangun();
    }

    private void segar() {
        isi.removeAllViews();
        isi.addView(Ui.wordmark(this, 22));
        TextView h = tv("Jaringan", 20, INK, Fonts.semibold(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        h.setLayoutParams(lp);
        isi.addView(h);
        bangun();
    }

    private void bangun() {
        isi.addView(kepalaGrup("CONFIG WIREGUARD"));
        JSONArray daftar = DaftarWireGuard.daftar(this);
        if (daftar.length() == 0) {
            isi.addView(barisMenu("Belum ada config", "Impor dulu", null));
        }
        for (int i = 0; i < daftar.length(); i++) {
            String nama = daftar.optString(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(10), dp(4), dp(10));
            row.setMinimumHeight(dp(56));
            TextView bendera = new TextView(this);
            bendera.setText(DaftarWireGuard.bendera(nama));
            bendera.setTextSize(30);
            bendera.setPadding(0, 0, dp(14), 0);
            row.addView(bendera);
            LinearLayout teks = new LinearLayout(this);
            teks.setOrientation(LinearLayout.VERTICAL);
            teks.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            teks.addView(tv(nama, 14, INK, Fonts.semibold(this)));
            String kode = ZonaProfil.kodeNegara(nama);
            teks.addView(tv(kode.isEmpty() ? "WireGuard" : kode + " · WireGuard",
                    12, INK3, Fonts.regular(this)));
            row.addView(teks);
            isi.addView(row);
        }
        isi.addView(barisMenu("Impor config WireGuard",
                daftar.length() + " config", v -> {
                    android.content.Intent it = new android.content.Intent(
                            android.content.Intent.ACTION_OPEN_DOCUMENT);
                    it.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                    it.setType("*/*");
                    try { startActivityForResult(it, 8201); } catch (Exception e) { }
                }));

        isi.addView(kepalaGrup("ZONA WAKTU PROFIL"));
        for (ProfileStore.Profile profil : ProfileStore.load(this)) {
            String config = ZonaProfil.configProfil(this, profil.id);
            String kanan = (config.isEmpty() ? "" : DaftarWireGuard.bendera(config) + " ")
                    + ZonaProfil.zona(this, profil.id);
            isi.addView(barisMenu(profil.name, kanan, v -> bukaZonaProfil(profil)));
        }

        isi.addView(kepalaGrup("BRIDGE"));
        String alamat = JembatanKlien.alamat(this);
        isi.addView(barisMenu("Alamat Bridge (Tailscale PC)",
                alamat.isEmpty() ? "Belum terpasang" : alamat, v -> bukaAlamat()));
    }

    private void bukaAlamat() {
        android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(16));
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(Ui.palet(this).panel);
        bg.setCornerRadius(dp(16));
        card.setBackground(bg);
        card.addView(tv("Alamat Bridge (Tailscale PC)", 16, INK, Fonts.semibold(this)));
        EditText input = new EditText(this);
        input.setText(JembatanKlien.alamat(this));
        input.setHint("http://100.x.x.x:8791");
        input.setTextColor(INK);
        card.addView(input);
        TextView simpan = tv("Simpan", 14, NavBar.AKSEN, Fonts.semibold(this));
        simpan.setGravity(Gravity.CENTER);
        simpan.setPadding(dp(16), dp(13), dp(16), dp(13));
        simpan.setMinimumHeight(dp(52));
        simpan.setOnClickListener(v -> {
            JembatanKlien.pref(this).edit()
                    .putString("alamat", input.getText().toString().trim()).apply();
            dlg.dismiss();
            segar();
        });
        card.addView(simpan);
        dlg.setContentView(card);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void bukaZonaProfil(ProfileStore.Profile profil) {
        android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(16));
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(Ui.palet(this).panel);
        bg.setCornerRadius(dp(16));
        card.setBackground(bg);
        card.addView(tv("Zona waktu profil", 16, INK, Fonts.semibold(this)));
        TextView sub = tv(profil.name, 12, INK3, Fonts.regular(this));
        sub.setPadding(0, dp(4), 0, dp(8));
        card.addView(sub);
        android.widget.ScrollView gulir = new android.widget.ScrollView(this);
        LinearLayout daftar = new LinearLayout(this);
        daftar.setOrientation(LinearLayout.VERTICAL);
        JSONArray configs = DaftarWireGuard.daftar(this);
        if (configs.length() > 0) {
            daftar.addView(tv("Config WireGuard profil", 11, INK3, Fonts.semibold(this)));
            for (int i = 0; i < configs.length(); i++) {
                String nama = configs.optString(i);
                boolean aktif = nama.equals(ZonaProfil.configProfil(this, profil.id));
                TextView row = tv(DaftarWireGuard.bendera(nama) + "  " + nama
                        + (aktif ? "  ·  Dipakai" : ""), 15, INK, Fonts.regular(this));
                row.setPadding(dp(4), dp(11), dp(4), dp(11));
                row.setMinimumHeight(dp(52));
                row.setOnClickListener(v -> {
                    ZonaProfil.simpanConfig(this, profil.id, nama);
                    dlg.dismiss();
                    segar();
                });
                daftar.addView(row);
            }
        }
        daftar.addView(tv("Pilih zona waktu", 11, INK3, Fonts.semibold(this)));
        for (String zona : ZonaProfil.ZONA) {
            boolean aktif = zona.equals(ZonaProfil.zona(this, profil.id));
            TextView row = tv(zona + (aktif ? "  ·  Dipakai" : ""),
                    13.5f, INK, Fonts.regular(this));
            row.setPadding(dp(4), dp(11), dp(4), dp(11));
            row.setMinimumHeight(dp(52));
            row.setOnClickListener(v -> {
                ZonaProfil.simpanZona(this, profil.id, zona);
                dlg.dismiss();
                segar();
            });
            daftar.addView(row);
        }
        gulir.addView(daftar);
        card.addView(gulir, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(420)));
        dlg.setContentView(card);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
                                    android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 8201 && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            int masuk = DaftarWireGuard.impor(this, data.getData());
            Bahasa.toast(this, masuk > 0 ? "Config WireGuard masuk" : "Config tidak terbaca",
                    Toast.LENGTH_LONG).show();
            segar();
        }
    }
}
