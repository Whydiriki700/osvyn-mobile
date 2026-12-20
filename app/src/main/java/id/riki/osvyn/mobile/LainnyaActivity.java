package id.riki.osvyn.mobile;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Lainnya tab (1.8.0): the official home of the additional entries
 * (Master's order, 3 Dec 2026). Every row carries the implemented
 * logo slot on its left: a fixed box holding the entry's logo, or
 * the neutral glyph for entries without one. Pool shows the live
 * Hub profile states in a sheet; Muse Operation opens the same
 * Space the Hub buttons open; Jembatan Perangkat reports the
 * pairing state; Lisensi reports this installation's edition;
 * Pengaturan opens the full settings screen.
 */
public class LainnyaActivity extends TabDasar {

    private static final String URL_MUSE_OPERATION =
            "https://muse.ai/s/muse-operation-2-kxp6jxixtxjkxn7xu/EdbWHqz4dEpPYaD5PSq-pt86Lao0o3A-ypDchUkVmVc";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.LAINNYA, "Lainnya");
        isi.addView(barisMenuSlot("Pool", "Sumber: Vynlight", R.drawable.ic_lainnya_pool, v -> tampilPool()));
        isi.addView(barisMenuSlot("Muse Operation", "Berjalan", R.drawable.ic_lainnya_muse, v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(URL_MUSE_OPERATION)));
            } catch (Exception ignored) {
            }
        }));
        isi.addView(barisMenuSlot("Jembatan Perangkat",
                JembatanKlien.statusSatu(this),
                R.drawable.ic_lainnya_jembatan,
                v -> startActivity(new Intent(this, MainActivity.class))));
        isi.addView(barisMenuSlot("Lisensi",
                ProfileStore.subjudulLisensi(), R.drawable.ic_lainnya_lisensi,
                v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                android.net.Uri.parse(ProfileStore.URL_LISENSI_WEB)));
                    } catch (Exception e) { /* tidak ada peramban: baris tetap penunjuk */ }
                }));
        isi.addView(barisMenuSlot("Operator", "Registri Hub", R.drawable.ic_slot_netral,
                v -> startActivity(new Intent(this, OperatorActivity.class))));
        isi.addView(barisMenuSlot("Impor profil dari Hub", null, R.drawable.ic_slot_netral,
                v -> startActivity(new Intent(this, ImporHubActivity.class))));
        isi.addView(barisMenuSlot("Pengaturan", null, R.drawable.ic_lainnya_pengaturan,
                v -> startActivity(new Intent(this, PengaturanActivity.class))));
    }

    private void tampilPool() {
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, 0));
        card.setPadding(dp(20), dp(16), dp(20), dp(14));
        card.addView(tv("Pool · Sumber Vynlight", 16, INK, Fonts.semibold(this)));
        TextView isiTv = tv("Memuat keadaan profil di Hub...", 13.5f, INK2, null);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(8);
        isiTv.setLayoutParams(ilp);
        card.addView(isiTv);
        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            dlg.getWindow().setGravity(Gravity.BOTTOM);
        }
        dlg.show();
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/profiles");
            runOnUiThread(() -> {
                if (r == null) {
                    isiTv.setText("Bridge tidak terjangkau. Urutan Sumber Pool diatur di Hub.");
                    return;
                }
                JSONArray arr = r.optJSONArray("profil");
                StringBuilder sb = new StringBuilder();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject p = arr.optJSONObject(i);
                        if (p == null) continue;
                        sb.append(p.optString("nama")).append(" · ")
                                .append(p.optString("status"));
                        if (p.optInt("antre") > 0) sb.append(" · antre ").append(p.optInt("antre"));
                        sb.append("\n");
                    }
                }
                sb.append("\nUrutan Sumber Pool diatur di Hub (panel Sumber Pool).");
                isiTv.setText(sb.toString().trim());
            });
        }).start();
    }
}
