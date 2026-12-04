package id.riki.osvyn.mobile;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One Bridge conversation (1.8.0): the transcript from the PC Bridge,
 * a composer whose send button follows the Muse app pattern
 * (Master's order: a filled accent circle, the white up arrow fit
 * and exactly in the centre, centred against the writing column),
 * the three-dot typing indicator while the profile answers, and the
 * per-conversation mute in the header, writing the same BridgeState
 * key the Settings screen reads.
 */
public class BridgeRoomActivity extends TabDasar {

    private int convId;
    private String nama;
    private String lawan;
    private boolean grup;
    private LinearLayout kolom;
    private ScrollView gulir;
    private EditText tulis;
    private ImageView tombolBisu;
    private LinearLayout tumpukan;
    private LinearLayout pita;
    private java.util.Map<String, android.graphics.Bitmap> fotoMap =
            new java.util.HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean jalan = false;
    private int jumlahTerakhir = -1;
    private boolean sedangMenjawab = false;
    private final Runnable putaran = new Runnable() {
        @Override public void run() {
            muat();
            if (jalan) handler.postDelayed(this, 2500);
        }
    };
    private final Runnable denyutTitik = new Runnable() {
        @Override public void run() {
            gambarTitik();
            if (sedangMenjawab) handler.postDelayed(this, 400);
        }
    };
    private View[] titikDots;
    private int faseTitik = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        convId = getIntent().getIntExtra("conv", 0);
        nama = getIntent().getStringExtra("nama");
        lawan = getIntent().getStringExtra("lawan");
        grup = getIntent().getBooleanExtra("grup", false);
        if (nama == null) nama = "Chat";
        if (lawan == null) lawan = "";

        terapkanTema();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                darkTheme ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);

        // Header: back, name, mute.
        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        kepala.setBackgroundColor(PANEL);
        kepala.setPadding(dp(4), dp(6), dp(12), dp(6));
        TextView kembali = tv("‹", 30, INK, Fonts.regular(this));
        kembali.setGravity(Gravity.CENTER);
        kembali.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        kembali.setOnClickListener(v -> finish());
        kepala.addView(kembali);
        TextView nm = tv(nama + (grup ? " · Grup" : ""), 16, INK, Fonts.semibold(this));
        nm.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nm.setMaxLines(1);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        kepala.addView(nm);
        tumpukan = new LinearLayout(this);
        tumpukan.setOrientation(LinearLayout.HORIZONTAL);
        tumpukan.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.rightMargin = dp(10);
        tumpukan.setLayoutParams(tlp);
        kepala.addView(tumpukan);
        tombolBisu = new ImageView(this);
        tombolBisu.setImageResource(R.drawable.ic_bisu);
        tombolBisu.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        tombolBisu.setOnClickListener(v -> {
            Ui.haptic(v);
            boolean kini = BridgeState.bisuPercakapan(this, convId);
            BridgeState.setBisuPercakapan(this, convId, !kini);
            segarBisu();
        });
        kepala.addView(tombolBisu);
        shell.addView(kepala);
        View garis = new View(this);
        garis.setBackgroundColor(GARIS);
        garis.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f))));
        shell.addView(garis);
        pita = pitaLuring(this::muat);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(dp(12), dp(8), dp(12), 0);
        pita.setLayoutParams(plp);
        shell.addView(pita);

        gulir = new ScrollView(this);
        gulir.setBackgroundColor(BG);
        gulir.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        kolom = new LinearLayout(this);
        kolom.setOrientation(LinearLayout.VERTICAL);
        kolom.setPadding(dp(14), dp(12), dp(14), dp(12));
        gulir.addView(kolom);
        shell.addView(gulir);

        // Composer: writing column + the Muse-pattern send button,
        // vertically centred against each other.
        LinearLayout komposer = new LinearLayout(this);
        komposer.setOrientation(LinearLayout.HORIZONTAL);
        komposer.setGravity(Gravity.CENTER_VERTICAL);
        komposer.setBackgroundColor(PANEL);
        komposer.setPadding(dp(12), dp(10), dp(12), dp(10));
        tulis = new EditText(this);
        tulis.setHint(grup ? "Tulis pengumuman ke grup..." : "Tulis pesan...");
        tulis.setHintTextColor(INK3);
        tulis.setTextColor(INK);
        tulis.setTextSize(14f);
        tulis.setTypeface(Fonts.regular(this));
        tulis.setBackground(round(darkTheme ? 0xFF1E1E24 : 0xFFF1F1F4, 22, 0));
        tulis.setPadding(dp(16), dp(11), dp(16), dp(11));
        tulis.setMaxLines(4);
        tulis.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        komposer.addView(tulis);

        LinearLayout kirim = new LinearLayout(this);
        kirim.setGravity(Gravity.CENTER);
        GradientDrawable kb = new GradientDrawable();
        kb.setShape(GradientDrawable.OVAL);
        kb.setColor(NavBar.AKSEN);
        kirim.setBackground(kb);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(dp(44), dp(44));
        klp.leftMargin = dp(10);
        kirim.setLayoutParams(klp);
        ImageView panah = new ImageView(this);
        panah.setImageResource(R.drawable.ic_panah_atas);
        panah.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        kirim.addView(panah);
        kirim.setOnClickListener(v -> {
            Ui.haptic(v);
            if (Ui.motionOk(this)) {
                v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(120)
                        .setInterpolator(Ui.EASE)
                        .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f)
                                .setDuration(120).setInterpolator(Ui.EASE).start())
                        .start();
            }
            kirimPesan();
        });
        komposer.addView(kirim);
        shell.addView(komposer);
        setContentView(shell);
        segarBisu();
        if (convId == 0) {
            kolom.addView(catatan("Tulis pesan pertama untuk " + nama + "."));
        }
    }

    private void segarBisu() {
        boolean bisu = convId > 0 && BridgeState.bisuPercakapan(this, convId);
        tombolBisu.setColorFilter(bisu ? NavBar.AKSEN : INK3);
        tombolBisu.setAlpha(bisu ? 1f : 0.75f);
    }

    private View catatan(String teks) {
        TextView t = tv(teks, 13, INK3, null);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20);
        t.setLayoutParams(lp);
        return t;
    }

    @Override
    protected void onResume() {
        super.onResume();
        jalan = true;
        handler.post(putaran);
    }

    @Override
    protected void onPause() {
        super.onPause();
        jalan = false;
        handler.removeCallbacks(putaran);
        handler.removeCallbacks(denyutTitik);
    }

    private void muat() {
        if (convId == 0) return;
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/conversations/" + convId, 4000, 8000);
            JSONObject pr = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            if (pr != null) fotoMap = petaFoto(pr.optJSONArray("profil"));
            handler.post(() -> {
                if (r == null) {
                    // Offline: the transcript stays; only the ribbon shows.
                    pita.setVisibility(View.VISIBLE);
                } else {
                    gambar(r);
                }
            });
        }).start();
    }

    private void gambar(JSONObject r) {
        pita.setVisibility(View.GONE);
        if (grup) gambarTumpukan(r);
        JSONArray riw = r.optJSONArray("riwayat");
        int n = riw == null ? 0 : riw.length();
        boolean menjawab = false;
        if (riw != null && n > 0) {
            JSONObject terakhir = riw.optJSONObject(n - 1);
            menjawab = terakhir != null
                    && "master".equals(terakhir.optString("dari"))
                    && "berjalan".equals(r.optString("status"));
        }
        if (n == jumlahTerakhir && menjawab == sedangMenjawab) return;
        int sebelum = jumlahTerakhir;
        jumlahTerakhir = n;
        sedangMenjawab = menjawab;
        kolom.removeAllViews();
        if (riw != null) {
            for (int i = 0; i < n; i++) {
                JSONObject e = riw.optJSONObject(i);
                // Only bubbles that are actually new animate in;
                // the existing column is redrawn still (VD verdict
                // item 14, Note 8 jank guard).
                if (e != null) kolom.addView(gelembung(e, i >= Math.max(sebelum, 0)));
            }
        }
        if (menjawab) {
            kolom.addView(bangunTitik());
            handler.removeCallbacks(denyutTitik);
            handler.post(denyutTitik);
        }
        gulir.post(() -> gulir.fullScroll(View.FOCUS_DOWN));
    }

    /** Member avatar stack in the group header (VD verdict item 9). */
    private void gambarTumpukan(JSONObject r) {
        JSONArray ids = r.optJSONArray("anggota");
        JSONArray namas = r.optJSONArray("anggota_nama");
        if (ids == null || namas == null) return;
        if (tumpukan.getChildCount() == Math.min(ids.length(), 5)) return;
        tumpukan.removeAllViews();
        int maks = Math.min(ids.length(), 4);
        for (int i = 0; i < maks; i++) {
            String idA = ids.optString(i);
            String namaA = namas.optString(i, idA);
            View av;
            android.graphics.Bitmap fotoA = fotoMap.get(idA);
            if (fotoA != null) {
                ImageView fiv = new ImageView(this);
                fiv.setImageBitmap(fotoA);
                av = fiv;
            } else {
                TextView tvA = new TextView(this);
                tvA.setText(namaA.trim().isEmpty() ? "?"
                        : namaA.trim().substring(0, 1).toUpperCase());
                tvA.setTextColor(Color.WHITE);
                tvA.setTextSize(10);
                tvA.setTypeface(Fonts.semibold(this));
                tvA.setGravity(Gravity.CENTER);
                GradientDrawable ac = new GradientDrawable();
                ac.setShape(GradientDrawable.OVAL);
                ac.setColor(ProfileStore.AURA[Math.abs(namaA.hashCode())
                        % ProfileStore.AURA.length]);
                ac.setStroke(dp(2), PANEL);
                tvA.setBackground(ac);
                av = tvA;
            }
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(26), dp(26));
            if (i > 0) alp.leftMargin = dp(-8);
            av.setLayoutParams(alp);
            tumpukan.addView(av);
        }
        if (ids.length() > maks) {
            TextView lebih = new TextView(this);
            lebih.setText("+" + (ids.length() - maks));
            lebih.setTextColor(INK2);
            lebih.setTextSize(10);
            lebih.setTypeface(Fonts.semibold(this));
            lebih.setGravity(Gravity.CENTER);
            GradientDrawable lc = new GradientDrawable();
            lc.setShape(GradientDrawable.OVAL);
            lc.setColor(warnaRedup());
            lc.setStroke(dp(2), PANEL);
            lebih.setBackground(lc);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(26), dp(26));
            llp.leftMargin = dp(-8);
            lebih.setLayoutParams(llp);
            tumpukan.addView(lebih);
        }
    }

    /**
     * Typing indicator (VD verdict item 14): three graphic dots in
     * a small bubble, pulsing in transform and opacity on the house
     * motion token. No phase text.
     */
    private View bangunTitik() {
        LinearLayout gelembungTitik = new LinearLayout(this);
        gelembungTitik.setOrientation(LinearLayout.HORIZONTAL);
        gelembungTitik.setGravity(Gravity.CENTER_VERTICAL);
        gelembungTitik.setBackground(round(darkTheme ? 0xFF1E1E24 : 0xFFFFFFFF, 16, GARIS));
        gelembungTitik.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        gelembungTitik.setLayoutParams(lp);
        titikDots = new View[3];
        for (int i = 0; i < 3; i++) {
            View dot = new View(this);
            GradientDrawable dc = new GradientDrawable();
            dc.setShape(GradientDrawable.OVAL);
            dc.setColor(INK3);
            dot.setBackground(dc);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(7), dp(7));
            if (i > 0) dlp.leftMargin = dp(5);
            dot.setLayoutParams(dlp);
            dot.setAlpha(0.4f);
            gelembungTitik.addView(dot);
            titikDots[i] = dot;
        }
        return gelembungTitik;
    }

    private void gambarTitik() {
        if (titikDots == null) return;
        for (int i = 0; i < titikDots.length; i++) {
            if (titikDots[i] == null) continue;
            boolean aktif = (faseTitik % 3) == i;
            titikDots[i].animate()
                    .alpha(aktif ? 1f : 0.4f)
                    .scaleX(aktif ? 1.2f : 0.85f)
                    .scaleY(aktif ? 1.2f : 0.85f)
                    .setDuration(180)
                    .setInterpolator(Ui.EASE)
                    .start();
        }
        faseTitik++;
    }

    private View gelembung(JSONObject e, boolean animasiMasuk) {
        boolean dariMaster = "master".equals(e.optString("dari"));
        String teks = e.optString("teks", "");
        if (teks.isEmpty() && !e.optString("media", "").isEmpty()) teks = "[Media terlampir]";
        if (teks.isEmpty() && !e.optString("suara", "").isEmpty()) teks = "[Pesan suara]";
        LinearLayout bungkus = new LinearLayout(this);
        bungkus.setOrientation(LinearLayout.VERTICAL);
        bungkus.setGravity(dariMaster ? Gravity.RIGHT : Gravity.LEFT);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(6);
        bungkus.setLayoutParams(blp);
        if (grup && !dariMaster) {
            TextView pengirim = tv(e.optString("dari_nama", e.optString("dari")),
                    12f, ProfileStore.AURA[Math.abs(e.optString("dari").hashCode())
                            % ProfileStore.AURA.length], Fonts.semibold(this));
            bungkus.addView(pengirim);
        }
        TextView b = tv(teks, 14f, dariMaster ? Color.WHITE : INK, Fonts.regular(this));
        b.setLineSpacing(0, 1.35f);
        b.setBackground(round(dariMaster ? NavBar.AKSEN
                : (darkTheme ? 0xFF1E1E24 : 0xFFFFFFFF), 16,
                dariMaster ? 0 : GARIS));
        b.setPadding(dp(13), dp(9), dp(13), dp(9));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = dp(2);
        b.setLayoutParams(glp);
        bungkus.addView(b);
        if (animasiMasuk && Ui.motionOk(this)) {
            bungkus.setAlpha(0f);
            bungkus.setTranslationY(dp(4));
            bungkus.animate().alpha(1f).translationY(0f).setDuration(200)
                    .setInterpolator(Ui.EASE).start();
        }
        return bungkus;
    }

    private void kirimPesan() {
        String teks = tulis.getText().toString().trim();
        if (teks.isEmpty() || lawan.isEmpty()) return;
        tulis.setText("");
        new Thread(() -> {
            JSONObject badan = new JSONObject();
            try {
                badan.put("from", "master");
                badan.put("to", lawan);
                badan.put("text", teks);
            } catch (Exception ignored) {
            }
            JSONObject r = JembatanKlien.post(this, "/v1/messages", badan);
            handler.post(() -> {
                if (r == null || r.has("error")) {
                    tulis.setText(teks);
                    android.widget.Toast.makeText(this,
                            r == null ? "Bridge tidak terjangkau"
                                    : r.optString("error", "Gagal mengirim"),
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                if (convId == 0) {
                    JSONArray dibuat = r.optJSONArray("dibuat");
                    if (dibuat != null && dibuat.length() > 0) {
                        convId = dibuat.optJSONObject(0).optInt("percakapan", 0);
                        segarBisu();
                    }
                }
                jumlahTerakhir = -1;
                muat();
            });
        }).start();
    }
}
