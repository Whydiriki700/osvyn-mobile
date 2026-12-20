package id.riki.osvyn.mobile;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Jalankan satu perintah operator (papan ACC Master
 * 2026-12-10): parameter profil dipilih dari daftar Hub,
 * identitas operator dinyatakan, validasi registri di Hub
 * tetap penentu (risiko, idempoten, identitas tidak
 * dilewati). Hasil, termasuk gagalnya, disimpan apa adanya
 * untuk kartu Hasil terakhir di daftar operator.
 * Bahasa alami tahap 4: target, parameter urutan ids, dan
 * sasaran massal bisa datang terisi dari hasil uraian
 * OperatorActivity; yang berisiko atau massal berhenti di
 * dialog konfirmasi dulu sebelum POST /v1/operator yang sama.
 */
public class JalankanOperatorActivity extends TabDasar {

    private String kunci = "";
    private String targetId = "";
    private String targetNama = "";
    private LinearLayout pemilih;
    private EditText parameterJson;
    private TextView tombolJalankan;
    private boolean perluKonfirmasi;
    private boolean terkonfirmasi;
    private boolean modeMassal;
    private java.util.ArrayList<String> massalIds = new java.util.ArrayList<>();
    private java.util.ArrayList<String> massalNama = new java.util.ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        kunci = getIntent().getStringExtra("kunci");
        if (kunci == null) kunci = "";
        String label = getIntent().getStringExtra("label");
        perluKonfirmasi = getIntent().getBooleanExtra("konfirmasi", false);
        modeMassal = getIntent().getBooleanExtra("massal", false);
        java.util.ArrayList<String> mIds = getIntent().getStringArrayListExtra("massal_ids");
        java.util.ArrayList<String> mNama = getIntent().getStringArrayListExtra("massal_nama");
        if (mIds != null) massalIds = mIds;
        if (mNama != null) massalNama = mNama;
        String tId = getIntent().getStringExtra("target_id");
        String tNama = getIntent().getStringExtra("target_nama");
        if (tId != null) targetId = tId;
        if (tNama != null) targetNama = tNama;
        bingkai(NavBar.LAINNYA, label != null ? label : OperatorActivity.labelKunci(kunci));

        if (modeMassal) {
            isi.addView(kepalaGrup("SASARAN MASSAL"));
            if (massalIds.isEmpty()) {
                isi.addView(tv("Tidak ada profil yang perlu diubah; semua sudah sesuai.",
                        13.5f, INK2, null));
            } else {
                for (String nama : massalNama) {
                    isi.addView(tv(nama, 14, INK, null));
                }
                isi.addView(tv(massalIds.size() + " perintah satuan lewat rute yang sama.",
                        12.5f, INK3, null));
            }
        } else if (OperatorActivity.butuhTarget(kunci)) {
            isi.addView(kepalaGrup("PROFIL"));
            pemilih = new LinearLayout(this);
            pemilih.setOrientation(LinearLayout.VERTICAL);
            pemilih.addView(tv("Memuat profil Hub...", 13.5f, INK2, null));
            isi.addView(pemilih);
            muatProfil();
        }

        isi.addView(kepalaGrup("PARAMETER (JSON, BOLEH KOSONG)"));
        parameterJson = new EditText(this);
        parameterJson.setHint("{}");
        parameterJson.setTextSize(13.5f);
        parameterJson.setTextColor(INK);
        parameterJson.setHintTextColor(INK3);
        parameterJson.setInputType(InputType.TYPE_CLASS_TEXT);
        parameterJson.setBackground(round(PANEL, 12, GARIS));
        parameterJson.setPadding(dp(14), dp(12), dp(14), dp(12));
        String parAwal = getIntent().getStringExtra("parameter");
        if (parAwal != null) parameterJson.setText(parAwal);
        isi.addView(parameterJson);

        isi.addView(kepalaGrup("IDENTITAS OPERATOR"));
        isi.addView(tv("Master · HP ini", 14, INK, null));
        isi.addView(tv("Validasi registri di Hub tetap penentu:\n"
                + "risiko, idempoten, identitas tidak dilewati.", 13, INK3, null));

        TextView batal = tv("Batal", 14, NavBar.AKSEN, Fonts.semibold(this));
        batal.setGravity(Gravity.CENTER);
        batal.setPadding(dp(16), dp(14), dp(16), dp(10));
        batal.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(28);
        batal.setLayoutParams(blp);
        isi.addView(batal);

        tombolJalankan = tv("Jalankan", 15, 0xFFFFFFFF, Fonts.semibold(this));
        tombolJalankan.setGravity(Gravity.CENTER);
        tombolJalankan.setBackground(Ui.press(Ui.AKSEN_ISI, Ui.AKSEN_UTAMA_TEKAN, dp(14), 0));
        tombolJalankan.setPadding(dp(16), dp(15), dp(16), dp(15));
        tombolJalankan.setOnClickListener(v -> jalankan());
        isi.addView(tombolJalankan);
    }

    private void muatProfil() {
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            runOnUiThread(() -> {
                pemilih.removeAllViews();
                JSONArray arr = r == null ? null : r.optJSONArray("profil");
                if (arr == null || arr.length() == 0) {
                    pemilih.addView(tv("Profil Hub tidak terjangkau.", 13.5f, palet.red, null));
                    return;
                }
                java.util.Map<String, android.graphics.Bitmap> foto = petaFoto(arr);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject p = arr.optJSONObject(i);
                    if (p == null) continue;
                    pemilih.addView(barisProfil(p, foto.get(p.optString("id"))));
                }
            });
        }).start();
    }

    private View barisProfil(JSONObject p, android.graphics.Bitmap foto) {
        String id = p.optString("id");
        String nama = p.optString("nama", id);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(12), GARIS));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);
        row.addView(ImporHubActivity.ubinAvatar(this, nama, foto, dp(36), INK, BG));
        TextView t = tv(nama, 14, INK, Fonts.semibold(this));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(10);
        t.setLayoutParams(tlp);
        row.addView(t);
        TextView centang = tv("✓", 16, NavBar.AKSEN, Fonts.semibold(this));
        centang.setVisibility(id.equals(targetId) ? View.VISIBLE : View.INVISIBLE);
        row.addView(centang);
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            targetId = id;
            targetNama = nama;
            for (int i = 0; i < pemilih.getChildCount(); i++) {
                View anak = pemilih.getChildAt(i);
                if (anak instanceof LinearLayout) {
                    View c = ((LinearLayout) anak).getChildAt(2);
                    if (c != null) c.setVisibility(anak == row ? View.VISIBLE : View.INVISIBLE);
                }
            }
        });
        return row;
    }

    private void jalankan() {
        if (modeMassal && massalIds.isEmpty()) {
            Bahasa.toast(this, "Tidak ada sasaran massal", Toast.LENGTH_SHORT).show();
            return;
        }
        if (perluKonfirmasi && !terkonfirmasi) {
            String ringkas = OperatorActivity.labelKunci(kunci)
                    + (modeMassal ? " \u00b7 " + massalIds.size() + " profil"
                            : targetNama.isEmpty() ? "" : " \u00b7 " + targetNama)
                    + "\n" + kunci + " \u00b7 "
                    + (modeMassal ? "massal" : "berisiko") + ", konfirmasi dulu.";
            dialogKonfirmasi(ringkas, () -> {
                terkonfirmasi = true;
                jalankan();
            });
            return;
        }
        if (!modeMassal && OperatorActivity.butuhTarget(kunci) && targetId.isEmpty()) {
            Bahasa.toast(this, "Pilih profil dulu", Toast.LENGTH_SHORT).show();
            return;
        }
        JSONObject parameter = null;
        String mentah = parameterJson.getText().toString().trim();
        if (!mentah.isEmpty()) {
            try {
                parameter = new JSONObject(mentah);
            } catch (Exception e) {
                Bahasa.toast(this, "Parameter bukan JSON yang sah", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        tombolJalankan.setEnabled(false);
        tombolJalankan.setText("Menjalankan...");
        final JSONObject par = parameter;
        new Thread(() -> {
            String judul = OperatorActivity.labelKunci(kunci)
                    + (modeMassal ? " " + massalIds.size() + " profil"
                            : targetNama.isEmpty() ? "" : " " + targetNama);
            String teks;
            boolean gagal;
            try {
                if (modeMassal) {
                    int berhasil = 0;
                    StringBuilder gagalDaftar = new StringBuilder();
                    for (int i = 0; i < massalIds.size(); i++) {
                        JSONObject badanM = new JSONObject();
                        badanM.put("kunci", kunci);
                        badanM.put("target", massalIds.get(i));
                        if (par != null) badanM.put("parameter", par);
                        int[] statusM = new int[1];
                        JSONObject rm = JembatanKlien.postRinci(this, "/v1/operator", badanM, statusM);
                        if (rm != null && rm.optBoolean("ok")) {
                            berhasil++;
                        } else {
                            String galatM = rm == null ? "" : rm.optString("error", "");
                            gagalDaftar.append("\n").append(
                                    i < massalNama.size() ? massalNama.get(i) : massalIds.get(i))
                                    .append(": ").append(galatM.isEmpty()
                                            ? (statusM[0] == 0 ? "Hub tidak terjangkau" : "HTTP " + statusM[0])
                                            : galatM);
                        }
                    }
                    gagal = berhasil < massalIds.size();
                    teks = berhasil + " dari " + massalIds.size() + " berhasil."
                            + gagalDaftar;
                } else {
                JSONObject badan = new JSONObject();
                badan.put("kunci", kunci);
                if (!targetId.isEmpty()) badan.put("target", targetId);
                if (par != null) badan.put("parameter", par);
                int[] status = new int[1];
                JSONObject r = JembatanKlien.postRinci(this, "/v1/operator", badan, status);
                if (r != null && r.optBoolean("ok")) {
                    gagal = false;
                    teks = ringkasHasil(r.optString("hasil", ""));
                } else {
                    gagal = true;
                    String galat = r == null ? "" : r.optString("error", "");
                    teks = "Gagal: " + (galat.isEmpty()
                            ? (status[0] == 0 ? "Hub tidak terjangkau" : "HTTP " + status[0])
                            : galat);
                }
                }
            } catch (Exception e) {
                gagal = true;
                teks = "Gagal: " + e.getMessage();
            }
            JembatanKlien.pref(this).edit()
                    .putString("operator_hasil_judul", judul)
                    .putString("operator_hasil_teks", teks)
                    .putBoolean("operator_hasil_gagal", gagal)
                    .apply();
            final String t = teks;
            runOnUiThread(() -> {
                Bahasa.toast(this, t, Toast.LENGTH_LONG).show();
                finish();
            });
        }).start();
    }

    /** Konfirmasi berisiko/massal, pola panel dialog yang ada. */
    private void dialogKonfirmasi(String ringkas, Runnable lanjut) {
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout kartu = new LinearLayout(this);
        kartu.setOrientation(LinearLayout.VERTICAL);
        kartu.setBackground(round(PANEL, 16, 0));
        kartu.setPadding(dp(24), dp(22), dp(24), dp(20));
        kartu.addView(tv("Konfirmasi dulu", 18, INK, Fonts.bold(this)));
        TextView m = tv(ringkas, 13.5f, INK2, null);
        m.setLineSpacing(0, 1.4f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(8);
        m.setLayoutParams(mlp);
        kartu.addView(m);
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        baris.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp2.topMargin = dp(20);
        baris.setLayoutParams(blp2);
        TextView batal = tv("Batal", 14, INK2, Fonts.semibold(this));
        batal.setPadding(dp(16), dp(10), dp(16), dp(10));
        batal.setOnClickListener(v -> dlg.dismiss());
        baris.addView(batal);
        TextView jalan = tv("Jalankan", 14, 0xFFFFFFFF, Fonts.semibold(this));
        jalan.setBackground(Ui.press(Ui.AKSEN_ISI, Ui.AKSEN_UTAMA_TEKAN, dp(12), 0));
        jalan.setPadding(dp(18), dp(10), dp(18), dp(10));
        jalan.setOnClickListener(v -> {
            dlg.dismiss();
            lanjut.run();
        });
        baris.addView(jalan);
        kartu.addView(baris);
        dlg.setContentView(kartu);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(0));
            dlg.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    /** Hasil operator adalah string JSON amplop; tampilkan
     *  status akhirnya apa adanya, bukan karangan. */
    private static String ringkasHasil(String hasil) {
        if (hasil == null || hasil.isEmpty()) return "Berhasil.";
        try {
            JSONObject o = new JSONObject(hasil);
            String status = o.optString("status_akhir", "");
            if (!status.isEmpty()) return "Status akhir: " + status + ".";
        } catch (Exception ignored) {
        }
        return hasil.length() > 300 ? hasil.substring(0, 300) : hasil;
    }
}
