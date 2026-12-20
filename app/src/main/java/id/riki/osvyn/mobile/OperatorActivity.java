package id.riki.osvyn.mobile;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Operator Mobile (paket Operator Mobile tahap 3, papan ACC
 * Master 2026-12-10): daftar registri operator dari Hub
 * (GET /v1/operator), penanda aman/berisiko dari kelas risiko
 * registri, hasil perintah terakhir tampil apa adanya termasuk
 * gagalnya. Validasi registri di Hub tetap penentu; layar ini
 * hanya meneruskan kunci ke JalankanOperatorActivity.
 * Tahap 4 bahasa alami: isian di permukaan yang sama ini,
 * uraian PenguraiOperator hanya mendarat ke kunci registri
 * yang termuat, hasil uraian terbaca sebelum jalan, yang
 * berisiko atau massal berhenti di konfirmasi
 * JalankanOperatorActivity, luar registri ditolak
 * berpenjelasan. Label netral, nol hijau.
 */
public class OperatorActivity extends TabDasar {

    static String labelKunci(String kunci) {
        switch (kunci) {
            case "profil.bangunkan": return "Bangunkan profil";
            case "profil.tidurkan": return "Tidurkan profil";
            case "companion.putar_kunci": return "Putar kunci mesin";
            case "profil.tambah": return "Tambah profil";
            case "profil.hapus": return "Hapus profil";
            case "profil.ganti_nama": return "Ganti nama profil";
            case "bridge.buka": return "Buka Bridge";
            case "bridge.tutup": return "Tutup Bridge";
            default: return kunci;
        }
    }

    static String labelParameter(String kunci) {
        if (kunci.startsWith("profil.") || kunci.startsWith("panel.")
                || kunci.startsWith("split.panel") || kunci.startsWith("navigasi.")
                || kunci.startsWith("jaringan.")) return "parameter: profil";
        return "parameter: tidak ada";
    }

    static boolean butuhTarget(String kunci) {
        return labelParameter(kunci).endsWith("profil");
    }

    private LinearLayout daftar;
    private LinearLayout hasilKartu;
    private LinearLayout wadahUraian;
    private EditText isianAlami;
    private final java.util.Map<String, String> risikoRegistri = new java.util.HashMap<>();
    private final java.util.List<PenguraiOperator.Profil> profilHub = new java.util.ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.LAINNYA, "Operator");
        TextView sub = tv("Registri perintah dari Hub", 13, INK3, null);
        isi.addView(sub);
        isianAlami = new EditText(this);
        isianAlami.setHint("Ketik perintah, mis. tidurkan Luna");
        isianAlami.setTextSize(14);
        isianAlami.setTextColor(INK);
        isianAlami.setHintTextColor(INK3);
        isianAlami.setSingleLine(true);
        isianAlami.setInputType(InputType.TYPE_CLASS_TEXT);
        isianAlami.setBackground(round(PANEL, 12, GARIS));
        isianAlami.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(12);
        isianAlami.setLayoutParams(ilp);
        isianAlami.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) { renderUraian(); }
        });
        isi.addView(isianAlami);
        wadahUraian = new LinearLayout(this);
        wadahUraian.setOrientation(LinearLayout.VERTICAL);
        isi.addView(wadahUraian);
        daftar = new LinearLayout(this);
        daftar.setOrientation(LinearLayout.VERTICAL);
        isi.addView(daftar);
        hasilKartu = new LinearLayout(this);
        hasilKartu.setOrientation(LinearLayout.VERTICAL);
        isi.addView(hasilKartu);
        tampilHasilTerakhir();
        muat();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bahasa.pohon(this, getWindow().getDecorView());
        tampilHasilTerakhir();
    }

    private void tampilHasilTerakhir() {
        hasilKartu.removeAllViews();
        String judul = JembatanKlien.pref(this).getString("operator_hasil_judul", "");
        if (judul.isEmpty()) return;
        String teks = JembatanKlien.pref(this).getString("operator_hasil_teks", "");
        boolean gagal = JembatanKlien.pref(this).getBoolean("operator_hasil_gagal", false);
        LinearLayout kartu = kartu();
        kartu.addView(tv("Hasil terakhir", 14, INK, Fonts.semibold(this)));
        kartu.addView(tv(judul, 13, INK2, null));
        TextView t = tv(teks, 13, gagal ? palet.red : INK2, null);
        kartu.addView(t);
        kartu.addView(tv("Hasil tampil apa adanya, termasuk gagalnya.", 12, INK3, null));
        hasilKartu.addView(kartu);
    }

    private LinearLayout kartu() {
        LinearLayout k = new LinearLayout(this);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setBackground(round(PANEL, 14, GARIS));
        k.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        k.setLayoutParams(lp);
        return k;
    }

    private void muat() {
        daftar.removeAllViews();
        if (!JembatanKlien.suiteJembatan()) {
            daftar.addView(tv("Operator tidak ada di edisi ini.", 13.5f, INK2, null));
            return;
        }
        daftar.addView(rangkaDaftar(3));
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/operator", 4000, 8000);
            JSONObject rp = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            runOnUiThread(() -> {
                profilHub.clear();
                JSONArray parr = rp == null ? null : rp.optJSONArray("profil");
                if (parr != null) {
                    for (int i = 0; i < parr.length(); i++) {
                        JSONObject pr = parr.optJSONObject(i);
                        if (pr == null) continue;
                        profilHub.add(new PenguraiOperator.Profil(
                                pr.optString("id"), pr.optString("nama", pr.optString("id")),
                                pr.optString("status", "")));
                    }
                }
                risikoRegistri.clear();
                JSONArray rarr = r == null ? null : r.optJSONArray("operator");
                if (rarr != null) {
                    for (int i = 0; i < rarr.length(); i++) {
                        JSONObject b = rarr.optJSONObject(i);
                        if (b != null) risikoRegistri.put(b.optString("kunci"), b.optString("risiko"));
                    }
                }
                renderUraian();
                daftar.removeAllViews();
                JSONArray arr = r == null ? null : r.optJSONArray("operator");
                if (arr == null) {
                    LinearLayout pita = pitaLuring(this::muat);
                    pita.setVisibility(View.VISIBLE);
                    daftar.addView(pita);
                    daftar.addView(tv("Registri operator tidak terjangkau dari Hub.",
                            13.5f, INK2, null));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject b = arr.optJSONObject(i);
                    if (b == null) continue;
                    daftar.addView(barisOperator(b));
                }
            });
        }).start();
    }

    private View barisOperator(JSONObject b) {
        String kunci = b.optString("kunci");
        String risiko = b.optString("risiko");
        boolean berisiko = "ubah-sensitif".equals(risiko);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        LinearLayout teks = new LinearLayout(this);
        teks.setOrientation(LinearLayout.VERTICAL);
        teks.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        teks.addView(tv(labelKunci(kunci), 14.5f, INK, Fonts.semibold(this)));
        teks.addView(tv(labelParameter(kunci), 12.5f, INK3, null));
        row.addView(teks);
        row.addView(tv(berisiko ? "berisiko" : "aman", 12,
                berisiko ? palet.red : INK3, Fonts.semibold(this)));
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            Intent in = new Intent(this, JalankanOperatorActivity.class);
            in.putExtra("kunci", kunci);
            in.putExtra("risiko", risiko);
            startActivity(in);
            overridePendingTransition(R.anim.tab_masuk, R.anim.tab_keluar);
        });
        if (Ui.motionOk(this)) {
            row.setAlpha(0f);
            row.animate().alpha(1f).setDuration(200).setInterpolator(Ui.EASE).start();
        }
        return row;
    }

    /** Hasil uraian bahasa alami, terbaca sebelum jalan. */
    private void renderUraian() {
        if (wadahUraian == null) return;
        wadahUraian.removeAllViews();
        String q = isianAlami.getText().toString().trim();
        if (q.isEmpty() || q.indexOf(' ') < 0) return;
        PenguraiOperator.Hasil h = PenguraiOperator.urai(q, profilHub, risikoRegistri);
        if (!h.sah()) {
            TextView tolak = tv(h.ditolak, 13, INK2, null);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(10);
            tolak.setLayoutParams(tlp);
            wadahUraian.addView(tolak);
            return;
        }
        LinearLayout kartu = kartu();
        kartu.addView(tv("HASIL URAIAN", 11.5f, INK3, Fonts.semibold(this)));
        String judul = h.entri.label + (h.target != null ? " \u00b7 " + h.target.nama : "");
        kartu.addView(tv(judul, 14.5f, INK, Fonts.semibold(this)));
        String petunjuk = h.entri.kunci + " \u00b7 " + (h.entri.massal
                ? "massal " + h.sasaranMassal.size() + " profil, konfirmasi dulu"
                : h.berisiko ? "berisiko, konfirmasi dulu" : "aman");
        if (!h.idsUrutan.isEmpty()) {
            petunjuk += " \u00b7 parameter ids " + h.idsUrutan.size() + " profil";
        }
        kartu.addView(tv(petunjuk, 12.5f, h.berisiko || h.entri.massal ? palet.red : INK3, null));
        kartu.setOnClickListener(v -> {
            Ui.haptic(v);
            Intent in = new Intent(this, JalankanOperatorActivity.class);
            in.putExtra("kunci", h.entri.kunci);
            in.putExtra("risiko", risikoRegistri.get(h.entri.kunci));
            in.putExtra("label", h.entri.label);
            in.putExtra("konfirmasi", h.perluKonfirmasi);
            in.putExtra("massal", h.entri.massal);
            if (h.target != null) {
                in.putExtra("target_id", h.target.id);
                in.putExtra("target_nama", h.target.nama);
            }
            if (h.entri.massal) {
                java.util.ArrayList<String> ids = new java.util.ArrayList<>();
                java.util.ArrayList<String> nama = new java.util.ArrayList<>();
                for (PenguraiOperator.Profil pr : h.sasaranMassal) {
                    ids.add(pr.id);
                    nama.add(pr.nama);
                }
                in.putStringArrayListExtra("massal_ids", ids);
                in.putStringArrayListExtra("massal_nama", nama);
            }
            if (!h.idsUrutan.isEmpty()) {
                try {
                    JSONObject par = new JSONObject();
                    par.put("ids", new JSONArray(h.idsUrutan));
                    in.putExtra("parameter", par.toString());
                } catch (Exception ignored) {
                }
            }
            startActivity(in);
            overridePendingTransition(R.anim.tab_masuk, R.anim.tab_keluar);
        });
        wadahUraian.addView(kartu);
    }
}
