package id.riki.osvyn.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.webkit.MimeTypeMap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Osvyn Mobile home: a port of the desktop Hub page (hub.html).
 * Light surface #FBFBFC, white cards with #E2E2E8 borders and 14dp radius,
 * AURA avatars with presence dots, Poppins brand type, blue primary button,
 * and the desktop stats strip. This activity never creates a WebView, so
 * the main process stays clean for the per-profile processes.
 */
public class MainActivity extends Activity {

    // Theme-varying colours are fields, not constants, since 1.5.0.
    // Since 1.8.2 they are ALL assigned from the one resolver in Ui
    // (Ui.palet: HITAM, PUTIH, KRIM) by applyTheme() before any view
    // is built; this class holds no theme colour literal of its own.
    private Ui.Palet palet;
    private int temaTerpasang = -1;
    private int INK;
    private int INK2;
    private int INK3;
    private int GARIS;
    private int BG;
    private int PANEL;
    private int TEKAN;
    private int TEKAN_LEMBUT;
    private static final int BLUE = Ui.AKSEN_UTAMA;
    private static final int BLUE_DARK = Ui.AKSEN_UTAMA_TEKAN;
    private static final int CYAN = Ui.AKSEN_ISI;
    private int GREEN;
    private int GREEN_BG;
    private int GRAY_BG;
    private int YELLOW;
    private int YELLOW_BG;
    private int RED;
    private int RED_BG;
    private boolean darkTheme = false;

    /** Theme resolution (1.8.2): the whole palette comes from the
     *  single resolver in Ui, so this applier can never drift from
     *  the TabDasar surfaces. Only the app chrome changes; Muse
     *  pages keep the site's own look. */
    private void applyTheme() {
        palet = Ui.palet(this);
        darkTheme = palet.gelap;
        INK = palet.ink;
        INK2 = palet.ink2;
        INK3 = palet.ink3;
        GARIS = palet.garis;
        BG = palet.bg;
        PANEL = palet.panel;
        TEKAN = palet.tekan;
        TEKAN_LEMBUT = palet.tekanLembut;
        GREEN = palet.green;
        GREEN_BG = palet.greenBg;
        GRAY_BG = palet.grayBg;
        YELLOW = palet.yellow;
        YELLOW_BG = palet.yellowBg;
        RED = palet.red;
        RED_BG = palet.redBg;
    }

    private LinearLayout listBox;
    private LinearLayout allBox;
    private android.widget.EditText cariProfil;
    private String kunciCari = "";
    private LinearLayout statsRow;
    // Simple deck (1.7.5, Master's order): the Hub home shows only the
    // main profiles in a fixed-height section, pinned first, then most
    // recently opened. Every other profile lives behind the "See all
    // profiles" button, in a panel carrying the full list. The section
    // height is NOT a hand-computed constant: refresh() measures the
    // first rendered card on the device and locks the section to
    // MAIN_DECK_MAX measured slots, so the third card is never clipped
    // at any screen size or system font scale (a fixed 393dp constant
    // clipped it on Master's phone, 2 Dec 2026).
    private static final int MAIN_DECK_MAX = 3;
    private android.app.Dialog allDialog;
    private LinearLayout allListBox;
    private List<ProfileStore.Profile> profiles = new ArrayList<>();
    private boolean shiftShowing = false;
    // 1.5.0 Hub live state: settings controls + update banner + a 3 s
    // signature loop that re-renders only when something changed.
    private final Handler hubHandler = new Handler(Looper.getMainLooper());
    private String lastHubSignature = "";
    private TextView updateBanner;
    private TextView freezeDesc;
    private Button freezeBtn;
    private TextView quietDesc;
    private Button quietBtn;
    private Button quietSetBtn;
    private TextView ecoDesc;
    private Button ecoBtn;
    private TextView watchDesc;
    private Button watchBtn;
    private TextView lockDesc;
    private Button lockBtn;
    private Button lockPinBtn;
    private TextView dlDesc;
    private Button dlFolderBtn;
    // Jembatan HP (1.7.6, edisi Master): status + kolom pasangan.
    private TextView jbStatus;
    private android.widget.EditText jbAlamat;
    private android.widget.EditText jbToken;
    private android.widget.EditText jbKode;
    private static final int REQ_EXPORT = 8001;
    private static final int REQ_IMPORT = 8002;
    private static final int REQ_PHOTO = 8003;
    private String fotoUntukId = "";
    private final Runnable hubTick = new Runnable() {
        @Override public void run() {
            String sig = hubSignature();
            if (!sig.equals(lastHubSignature)) {
                lastHubSignature = sig;
                refresh();
            }
            hubHandler.postDelayed(this, 3000);
        }
    };

    private String hubSignature() {
        return CallMode.freshOwner(this) + "|" + HubState.totalUnread(this)
                + "|" + HubState.manualFreeze(this) + "|" + HubState.quietEnabled(this)
                + "|" + HubState.eco(this) + "|" + HubState.lockEnabled(this)
                + "|" + HubState.latestVersion(this)
                + "|" + HubState.dlFolder(this) + "|" + sleepSignature()
                + "|" + deckSignature();
    }
    private String deckSignature() {
        StringBuilder sb = new StringBuilder();
        for (ProfileStore.Profile p : ProfileStore.load(this)) {
            sb.append(p.slot).append(p.pinned ? 'P' : '-').append(p.opened).append(';');
        }
        return sb.toString();
    }
    private String sleepSignature() {
        StringBuilder sb = new StringBuilder();
        for (ProfileStore.Profile p : ProfileStore.load(this)) {
            sb.append(HubState.isSleeping(this, p.slot) ? '1' : '0');
        }
        return sb.toString();
    }

    // Smoothness (1.4.1): profile rows animate in only on the first
    // Hub render. Replaying the staggered entrance on every onResume
    // made returning to the Hub feel slow; later refreshes are instant.
    private boolean hubAnimated = false;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    // ===== Jembatan HP (1.7.6): seksi pasangan khusus edisi Master.
    // Edisi User tidak menggambar seksi ini sama sekali, dan semua
    // komponen jembatan menolak bekerja di luar edisi Master.
    private android.widget.EditText jbKolom(String petunjuk, String isi) {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setHint(petunjuk);
        e.setText(isi);
        e.setTextSize(12.5f);
        e.setSingleLine(true);
        e.setTextColor(INK);
        e.setHintTextColor(INK3);
        e.setBackground(round(PANEL, 10, GARIS));
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        e.setLayoutParams(lp);
        return e;
    }

    private Button jbTombol(String teks) {
        Button b = new Button(this);
        b.setText(teks);
        b.setTextSize(12.5f);
        b.setTypeface(Fonts.semibold(this));
        b.setTextColor(Color.WHITE);
        b.setBackground(Ui.press(BLUE, BLUE_DARK, dp(10), 0));
        b.setPadding(dp(12), dp(9), dp(12), dp(9));
        b.setAllCaps(false);
        return b;
    }

    private void jbSegarStatus() {
        if (jbStatus == null) return;
        boolean pasang = JembatanKlien.terpasang(this);
        boolean jalan = LayananJembatan.sedangJalan(this);
        jbStatus.setText(pasang
                ? "Status: " + JembatanKlien.statusSatu(this)
                        + (jalan ? ", layanan jembatan JALAN (terlihat di bilah notifikasi)." : ", layanan berhenti.")
                : "Status: belum terpasang. Buat kode pasangan di Hub (Another Technologies > Perangkat Pasangan), lalu masukkan di sini.");
    }

    private void segarkanDirektori() {
        recreate();
    }

    // Berbayar fitur 3: status pool dan kesehatan Bridge beranda.
    private void bangunKartuStatusPool(LinearLayout root) {
        if (!JembatanKlien.suiteJembatan()) return;
        LinearLayout kartu = new LinearLayout(this);
        kartu.setOrientation(LinearLayout.VERTICAL);
        kartu.setBackground(round(PANEL, 16, GARIS));
        kartu.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.topMargin = dp(12);
        kartu.setLayoutParams(klp);
        kartu.addView(tv("Status pool dan Bridge", 15, INK, Fonts.bold(this)));
        TextView isi = tv("Memuat dari Hub...", 12, INK3, null);
        kartu.addView(isi);
        root.addView(kartu);
        new Thread(() -> {
            org.json.JSONObject r = JembatanKlien.get(this, "/v1/profiles");
            org.json.JSONObject g = JembatanKlien.get(this, "/v1/gen/status");
            runOnUiThread(() -> {
                if (r == null && g == null) {
                    isi.setText("Hub tidak terjangkau. Periksa Hub di PC dan Tailscale.");
                    Notify.postJenis(this, Notify.CH_POOL, 9101,
                            "Pool bermasalah", "Hub tidak terjangkau dari HP.");
                    return;
                }
                Notify.hapusJenis(this, 9101);
                StringBuilder sb = new StringBuilder();
                if (r != null) {
                    org.json.JSONArray a = r.optJSONArray("profil");
                    if (a == null) a = r.optJSONArray("profiles");
                    sb.append("Profil Hub: ").append(a == null ? "?" : a.length());
                }
                if (g != null) sb.append("  Pool: ").append(g.optString("status", "hidup"));
                isi.setText(sb.toString());
            });
        }, "status-pool").start();
    }

    private void bangunSeksiJembatan(LinearLayout root) {
        if (!JembatanKlien.suiteJembatan()) return;
        LinearLayout kartu = new LinearLayout(this);
        kartu.setOrientation(LinearLayout.VERTICAL);
        kartu.setBackground(round(PANEL, 16, GARIS));
        kartu.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.topMargin = dp(12);
        kartu.setLayoutParams(klp);
        root.addView(kartu);

        kartu.addView(tv("Jembatan HP", 15, INK, Fonts.bold(this)));
        jbStatus = tv("", 12, INK3, null);
        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp2.topMargin = dp(4);
        jbStatus.setLayoutParams(slp2);
        kartu.addView(jbStatus);

        android.content.SharedPreferences pr = JembatanKlien.pref(this);
        jbAlamat = jbKolom("Alamat Bridge (Tailscale PC)", JembatanKlien.alamat(this));
        kartu.addView(jbAlamat);
        jbToken = jbKolom("Token Bridge", pr.getString("token_bridge", ""));
        kartu.addView(jbToken);
        jbKode = jbKolom("Kode pasangan dari Hub (6 digit)", "");
        kartu.addView(jbKode);

        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(10);
        baris.setLayoutParams(blp);
        kartu.addView(baris);
        Button bPasang = jbTombol("Pasang");
        bPasang.setOnClickListener(v -> {
            pr.edit()
                    .putString("alamat", jbAlamat.getText().toString().trim())
                    .putString("token_bridge", jbToken.getText().toString().trim())
                    .apply();
            final String kode = jbKode.getText().toString().trim();
            jbStatus.setText("Memasangkan...");
            new Thread(() -> {
                // Pesan gagal terpisah sebab (1.7.7): token, kode,
                // kedaluwarsa, dan jangkauan masing-masing bunyinya
                // sendiri, supaya Master tahu persis yang salah.
                int hasil = JembatanKlien.pasangRinci(this, kode,
                        android.os.Build.MODEL == null ? "HP Master" : android.os.Build.MODEL);
                runOnUiThread(() -> {
                    if (hasil == JembatanKlien.PASANG_OK) {
                        LayananJembatan.mulai(this);
                        Bahasa.toast(this, "Terpasang. Layanan jembatan dimulai.", android.widget.Toast.LENGTH_LONG).show();
                    } else if (hasil == JembatanKlien.PASANG_TOKEN_KOSONG) {
                        Bahasa.toast(this, "Token Bridge masih kosong. Salin token dari kartu Perangkat Pasangan di Hub, tempel di kolom Token Bridge.", android.widget.Toast.LENGTH_LONG).show();
                    } else if (hasil == JembatanKlien.PASANG_TOKEN_SALAH) {
                        Bahasa.toast(this, "Token Bridge salah. Periksa lagi token yang disalin dari kartu Perangkat Pasangan di Hub.", android.widget.Toast.LENGTH_LONG).show();
                    } else if (hasil == JembatanKlien.PASANG_KODE_SALAH) {
                        Bahasa.toast(this, "Kode pasangan salah. Periksa lagi 6 digit yang tampil di Hub.", android.widget.Toast.LENGTH_LONG).show();
                    } else if (hasil == JembatanKlien.PASANG_KODE_KEDALUWARSA) {
                        Bahasa.toast(this, "Kode pasangan sudah kedaluwarsa. Buat kode baru di Hub (membuat kode baru membatalkan yang lama), lalu segera masukkan.", android.widget.Toast.LENGTH_LONG).show();
                    } else if (hasil == JembatanKlien.PASANG_TAK_TERJANGKAU) {
                        Bahasa.toast(this, "Bridge tidak terjangkau. Pastikan Osvyn Hub berjalan di PC dan Tailscale aktif di HP dan PC.", android.widget.Toast.LENGTH_LONG).show();
                    } else {
                        Bahasa.toast(this, "Pemasangan gagal. Coba lagi; bila berulang, periksa Hub di PC.", android.widget.Toast.LENGTH_LONG).show();
                    }
                    jbSegarStatus();
                });
            }, "jembatan-pasang").start();
        });
        baris.addView(bPasang);
        Button bLayanan = jbTombol("Mulai/Hentikan layanan");
        LinearLayout.LayoutParams bllp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bllp.leftMargin = dp(8);
        bLayanan.setLayoutParams(bllp);
        bLayanan.setOnClickListener(v -> {
            if (LayananJembatan.sedangJalan(this)) LayananJembatan.berhenti(this);
            else LayananJembatan.mulai(this);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::jbSegarStatus, 600);
        });
        baris.addView(bLayanan);

        LinearLayout baris2 = new LinearLayout(this);
        baris2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams b2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b2lp.topMargin = dp(8);
        baris2.setLayoutParams(b2lp);
        kartu.addView(baris2);
        Button bNotif = jbTombol("Izin akses notifikasi");
        bNotif.setOnClickListener(v -> {
            try {
                startActivity(new android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            } catch (Exception ignored) {
            }
        });
        // SMS + pendengar notifikasi hanya edisi Master (preseden
        // 1.8.10: izin RECEIVE_SMS membuat HP menolak pasang edisi
        // user). Di edisi lain tombolnya tidak tampil sama sekali.
        if (ProfileStore.MAX_PROFILES <= 0) baris2.addView(bNotif);
        Button bSms = jbTombol("Izin SMS");
        LinearLayout.LayoutParams bslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bslp.leftMargin = dp(8);
        bSms.setLayoutParams(bslp);
        bSms.setOnClickListener(v -> {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                try {
                    requestPermissions(new String[]{android.Manifest.permission.RECEIVE_SMS}, 7002);
                } catch (Exception ignored) {
                }
            }
        });
        if (ProfileStore.MAX_PROFILES <= 0) baris2.addView(bSms);
        jbSegarStatus();
    }

    private TextView tv(String text, float sp, int color, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(Bahasa.t(this, text));
        t.setTextSize(sp);
        t.setTextColor(color);
        if (tf != null) t.setTypeface(tf);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.terapkanGaya(this);
        applyTheme();
        temaTerpasang = palet.tema;
        Notify.ensureChannels(this);
        WatchService.start(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7001);
            } catch (Exception ignored) {
            }
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(Ui.visibilitasBilah(this));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.latar(this));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(18), dp(20), dp(28));
        scroll.addView(root);

        // Brand row: Osvyn. wordmark like the Hub sidebar
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.BOTTOM);
        // Official wordmark image (1.7.1), not typeset text.
        brand.addView(Ui.wordmark(this, 22));
        // Telegram channel icon (Master, 2026-11-30): opens the Osvyn
        // channel https://t.me/osvynofficial (NOT the bot; the bot link
        // stays on the update banner where it already lives).
        View tgSpacer = new View(this);
        tgSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        brand.addView(tgSpacer);
        ImageView tg = new ImageView(this);
        tg.setImageResource(R.drawable.ic_telegram);
        tg.setContentDescription("Telegram");
        int tgSize = dp(30);
        tg.setLayoutParams(new LinearLayout.LayoutParams(tgSize, tgSize));
        tg.setPadding(dp(2), dp(2), dp(2), dp(2));
        tg.setBackground(Ui.press(0x00000000, 0x14000000, dp(15), 0));
        tg.setClickable(true);
        tg.setOnClickListener(v -> {
            Ui.haptic(v);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://t.me/osvynofficial")));
            } catch (Exception ignored) {
            }
        });
        brand.addView(tg);
        root.addView(brand);
        root.addView(tv("Multi-account manager for Muse", 12, INK3, null));

        // Header row: H1 + primary action
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(20);
        head.setLayoutParams(hlp);
        TextView h1 = tv("Hub", 26, INK, Fonts.bold(this));
        h1.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(h1);
        Button add = new Button(this);
        add.setText("+ New profile");
        add.setTextSize(13.5f);
        add.setTypeface(Fonts.semibold(this));
        add.setTextColor(Color.WHITE);
        add.setBackground(Ui.press(BLUE, BLUE_DARK, dp(12), 0));
        add.setPadding(dp(18), dp(12), dp(18), dp(12));
        add.setAllCaps(false);
        add.setOnClickListener(v -> {
            Ui.haptic(v);
            v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).setInterpolator(Ui.EASE)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(Ui.EASE).start()).start();
            showAddDialog();
        });
        head.addView(add);
        root.addView(head);

        TextView sub = tv("All your Muse profiles in one place. Open, put to sleep, or manage them without switching tabs one by one.", 13.5f, INK3, null);
        sub.setLineSpacing(0, 1.45f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        sub.setLayoutParams(slp);
        root.addView(sub);

        // Stats strip with hairlines, like the Hub. Since 1.6.0 the
        // strip is four stat blocks (big number over a small label,
        // hairline dividers) instead of one run-on text line.
        statsRow = new LinearLayout(this);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statsRow.setPadding(0, dp(13), 0, dp(13));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = dp(22);
        statsRow.setLayoutParams(stlp);
        View topLine = new View(this);
        topLine.setBackgroundColor(GARIS);
        topLine.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout statsBox = new LinearLayout(this);
        statsBox.setOrientation(LinearLayout.VERTICAL);
        statsBox.setLayoutParams(stlp);
        statsBox.addView(topLine);
        statsBox.addView(statsRow);
        View botLine = new View(this);
        botLine.setBackgroundColor(GARIS);
        botLine.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        statsBox.addView(botLine);
        root.addView(statsBox);

        TextView section = tv("PROFILES", 11, INK3, Fonts.mono(this));
        section.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams seclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seclp.topMargin = dp(20);
        seclp.bottomMargin = dp(4);
        section.setLayoutParams(seclp);
        root.addView(section);

        // 1.8.0 profile directory (Master's pattern, 3 Dec 2026): a
        // search field pinned above the sectioned BANGUN/TIDUR list.
        // It filters both sections at once and never disappears, even
        // when a search matches nothing.
        cariProfil = new android.widget.EditText(this);
        cariProfil.setHint("Cari profil...");
        cariProfil.setHintTextColor(INK3);
        cariProfil.setTextColor(INK);
        cariProfil.setTextSize(14);
        cariProfil.setTypeface(Fonts.body(this));
        cariProfil.setSingleLine(true);
        cariProfil.setBackground(round(PANEL, 16, 0));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cariProfil.setElevation(dp(2));
        }
        cariProfil.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams carilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        carilp.topMargin = dp(10);
        cariProfil.setLayoutParams(carilp);
        cariProfil.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                kunciCari = s == null ? "" : s.toString().trim().toLowerCase();
                refresh();
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        root.addView(cariProfil);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        allBox = new LinearLayout(this);
        allBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(allBox);

        TextView note = tv("Profiles you leave alone park their renderer in the background, so the watcher still hears new messages and reopening is instant. Sleep on a profile card rests it fully: its page closes and it stops listening until you open it again. The watcher runs while the app has not been force stopped.", 12.5f, INK3, null);
        note.setLineSpacing(0, 1.35f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(22);
        note.setLayoutParams(nlp);
        root.addView(note);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            TextView hint = tv("Message notifications are off. Tap here to allow them, so new Muse messages can ring.", 12.5f, BLUE_DARK, Typeface.create("sans-serif", Typeface.BOLD));
            hint.setBackground(Ui.press(YELLOW_BG, 0xFFF7E7C4, dp(9), 0));
            hint.setPadding(dp(12), dp(9), dp(12), dp(9));
            LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hintLp.topMargin = dp(16);
            hint.setLayoutParams(hintLp);
            hint.setOnClickListener(v -> {
                Ui.haptic(v);
                try {
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7001);
                } catch (Exception ignored) {
                }
            });
            root.addView(hint);
        }

        // Update banner (1.5.0): hidden unless the repo carries a
        // newer version than the installed one.
        updateBanner = tv("", 12.5f, BLUE_DARK, Typeface.create("sans-serif", Typeface.BOLD));
        updateBanner.setBackground(Ui.press(GREEN_BG, 0xFFD3EDDD, dp(9), 0));
        updateBanner.setPadding(dp(12), dp(9), dp(12), dp(9));
        updateBanner.setVisibility(View.GONE);
        LinearLayout.LayoutParams ublp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ublp.topMargin = dp(16);
        updateBanner.setLayoutParams(ublp);
        updateBanner.setOnClickListener(v -> {
            Ui.haptic(v);
            Pembaruan.buka(this);
        });
        root.addView(updateBanner);

        // Settings section (1.5.0): every switch writes the shared
        // HubState the other processes read.
        TextView setSection = tv("SETTINGS", 11, INK3, Typeface.create("sans-serif", Typeface.BOLD));
        setSection.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams sslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sslp.topMargin = dp(22);
        sslp.bottomMargin = dp(4);
        setSection.setLayoutParams(sslp);
        root.addView(setSection);

        // 1.6.0: the settings rows live in ONE grouped card with
        // hairline dividers, not six separate floating boxes.
        LinearLayout settingsCard = new LinearLayout(this);
        settingsCard.setOrientation(LinearLayout.VERTICAL);
        settingsCard.setBackground(round(PANEL, 16, GARIS));
        LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sclp.topMargin = dp(8);
        settingsCard.setLayoutParams(sclp);
        root.addView(settingsCard);

        TextView[] d1 = new TextView[1];
        Button[] b1 = new Button[1];
        settingsCard.addView(settingRow("Freeze other profiles",
                "Freeze every other profile at once, as if a call was on. Their notifications pause until released.",
                d1, b1, "Freeze", v -> toggleFreeze(), null, null, null));
        freezeDesc = d1[0];
        freezeBtn = b1[0];

        TextView[] d2 = new TextView[1];
        Button[] b2 = new Button[1];
        Button[] b2b = new Button[1];
        settingsCard.addView(settingRow("Quiet hours",
                "Messages still arrive, but silently, inside the window.",
                d2, b2, "Off", v -> toggleQuiet(), b2b, "Set", v -> showQuietDialog()));
        quietDesc = d2[0];
        quietBtn = b2[0];
        quietSetBtn = b2b[0];

        TextView[] d3 = new TextView[1];
        Button[] b3 = new Button[1];
        settingsCard.addView(settingRow("Eco mode",
                "Background message scans run every 60 s. Easier on the battery.",
                d3, b3, "Off", v -> toggleEco(), null, null, null));
        ecoDesc = d3[0];
        ecoBtn = b3[0];

        TextView[] d3b = new TextView[1];
        Button[] b3b = new Button[1];
        settingsCard.addView(settingRow("Pengawas pesan",
                "Watches opened profiles for new messages. Off stops the watcher completely.",
                d3b, b3b, "On", v -> toggleWatch(), null, null, null));
        watchDesc = d3b[0];
        watchBtn = b3b[0];

        TextView[] d4 = new TextView[1];
        Button[] b4 = new Button[1];
        Button[] b4b = new Button[1];
        settingsCard.addView(settingRow("App lock",
                "A PIN, or your fingerprint, is required to open Osvyn.",
                d4, b4, "Off", v -> toggleLock(), b4b, "PIN", v -> showPinDialog()));
        lockDesc = d4[0];
        lockBtn = b4[0];
        lockPinBtn = b4b[0];

        TextView[] d5 = new TextView[1];
        Button[] b5 = new Button[1];
        Button[] b5b = new Button[1];
        settingsCard.addView(settingRow("Downloads",
                "Files downloaded through the app, reopenable from here.",
                d5, b5, "View", v -> showDownloads(), b5b, "Folder", v -> showDlFolderDialog()));
        dlDesc = d5[0];
        dlFolderBtn = b5b[0];

        TextView[] d6 = new TextView[1];
        Button[] b6 = new Button[1];
        Button[] b6b = new Button[1];
        settingsCard.addView(settingRow("Profiles backup",
                "Export the profile list to a file, or import it on another phone. Sign-ins never travel; each profile signs in again there.",
                d6, b6, "Export", v -> startExport(), b6b, "Import", v -> startImport()));

        for (int di = settingsCard.getChildCount() - 1; di >= 1; di--) {
            View div = new View(this);
            div.setBackgroundColor(GARIS);
            LinearLayout.LayoutParams dvlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
            dvlp.leftMargin = dp(16);
            div.setLayoutParams(dvlp);
            settingsCard.addView(div, di);
        }

        bangunSeksiJembatan(root);
        bangunKartuStatusPool(root);

        // The footer reads the version actually installed (PackageInfo),
        // never a hardcoded string: a typed label went stale at 1.7.2 and
        // shipped inside later builds (Master's report, 2 Dec 2026).
        String versiApp = "?";
        try {
            versiApp = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        TextView foot = tv(ProfileStore.MAX_PROFILES <= 0
                ? "Osvyn Mobile " + versiApp + " - unlimited profiles"
                : "Osvyn Mobile " + versiApp + " - max " + ProfileStore.MAX_PROFILES + " profiles", 11, INK3, null);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(18);
        foot.setLayoutParams(flp);
        root.addView(foot);

        // Hub entrance animation (hubMasuk)
        if (Ui.motionOk(this)) {
            root.setAlpha(0f);
            root.setTranslationY(dp(8));
            root.animate().alpha(1f).translationY(0f)
                    .setDuration(220)
                    .setInterpolator(Ui.EASE)
                    .start();
        }

        // 1.8.0: the page rides above the shared bottom navigation.
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        shell.addView(scroll);
        shell.addView(NavBar.buat(this, NavBar.PROFIL));
        setContentView(shell);

        if (getIntent() != null && getIntent().getBooleanExtra("open_add", false)) {
            getIntent().removeExtra("open_add");
            root.post(this::showAddDialog);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bahasa.pohon(this, getWindow().getDecorView());
        Pembaruan.periksaBerkala(this);
        // App lock gate (1.7.0): the Splash gate alone was bypassable
        // by re-entering from recents, so the Hub asks for the PIN
        // itself after a long backgrounding. While the gate is up the
        // foreground fact is deliberately not stamped (see LockGate).
        if (!LockGate.enforceIfNeeded(this)) {
            HubState.noteLockForeground(this);
        }
        // Theme re-read (perbaikan dari gejala Master 2026-12-09:
        // panel profil tidak ikut berganti tema). Akarnya:
        // applyTheme() hanya dipanggil di onCreate, jadi field
        // warna membeku di tema lama dan refresh() menggambar
        // ulang panel dari field beku itu; Pengaturan hanya
        // me-recreate dirinya sendiri, dan hubSignature() tidak
        // memuat tema. BaseProfileActivity sudah punya penjaga
        // onResume sejak paket tema 1.8.2, kelas ini terlewat.
        // Kelas ini tidak memegang WebView, jadi recreate()
        // murah dan total (pola yang sama dengan Pengaturan).
        int temaKini = Ui.tema(this);
        if (temaTerpasang != -1 && temaKini != temaTerpasang) {
            temaTerpasang = temaKini;
            recreate();
            return;
        }
        finishPendingWipes();
        refresh();
        maybeCheckUpdate();
        lastHubSignature = hubSignature();
        hubHandler.removeCallbacks(hubTick);
        hubHandler.postDelayed(hubTick, 3000);
    }

    @Override
    protected void onPause() {
        hubHandler.removeCallbacks(hubTick);
        HubState.noteLockBackground(this);
        super.onPause();
    }

    private void finishPendingWipes() {
        List<ProfileStore.Profile> all = ProfileStore.load(this);
        boolean changed = false;
        List<ProfileStore.Profile> keep = new ArrayList<>();
        for (ProfileStore.Profile p : all) {
            File marker = ProfileStore.wipeMarker(this, p.slot);
            if (marker.exists()) {
                marker.delete();
                if (p.id.startsWith("deleting:")) {
                    changed = true;
                    continue;
                }
            }
            keep.add(p);
        }
        if (changed) ProfileStore.save(this, keep);
    }

    private String relative(long ms) {
        long diff = System.currentTimeMillis() - ms;
        if (diff < 60_000) return "just now";
        if (diff < 3_600_000) return (diff / 60_000) + " min ago";
        if (diff < 86_400_000) return (diff / 3_600_000) + " h ago";
        return (diff / 86_400_000) + " d ago";
    }

    /** One stat block in the Hub stats strip (1.6.0). */
    private void addStat(LinearLayout parent, String value, String label,
                         boolean dividerBefore, boolean accent) {
        if (dividerBefore) {
            View line = new View(this);
            line.setBackgroundColor(GARIS);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(1), dp(34));
            llp.rightMargin = dp(14);
            line.setLayoutParams(llp);
            parent.addView(line);
        }
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        block.addView(tv(value, 20, accent ? BLUE : INK, Fonts.semibold(this)));
        TextView l = tv(label, 10.5f, INK3, Typeface.create("sans-serif", Typeface.BOLD));
        l.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams llp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp2.topMargin = dp(2);
        l.setLayoutParams(llp2);
        block.addView(l);
        parent.addView(block);
    }

    private void refresh() {
        profiles = ProfileStore.load(this);
        // Satu definisi dengan sheet direktori (perbaikan
        // 2026-12-11): bangun = tidak tidur manual. Label
        // lama OPENED menghitung pernah dibuka, terbaca
        // bertabrakan dengan bangun 1 tidur 11 dari 12.
        int jumlahBangun = 0;
        for (ProfileStore.Profile p : profiles) {
            if (!HubState.isSleeping(this, p.slot)) jumlahBangun++;
        }
        int unreadTotal = HubState.totalUnread(this);
        statsRow.removeAllViews();
        addStat(statsRow, String.valueOf(profiles.size()), "PROFILES", false, false);
        addStat(statsRow, String.valueOf(jumlahBangun), "AWAKE", true, false);
        addStat(statsRow, String.valueOf(profiles.size() - jumlahBangun), "ASLEEP", true, false);
        addStat(statsRow, String.valueOf(unreadTotal), "UNREAD", true, unreadTotal > 0);
        refreshSettings();

        listBox.removeAllViews();
        if (profiles.isEmpty()) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackground(round(PANEL, 20, 0));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                box.setElevation(dp(2));
            }
            box.setPadding(dp(30), dp(32), dp(30), dp(32));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(12);
            box.setLayoutParams(blp);
            TextView t = tv("No profiles yet", 18, INK, Fonts.bold(this));
            t.setGravity(Gravity.CENTER);
            box.addView(t);
            TextView d = tv("Create your first profile, then sign in to Muse inside it. Each profile keeps its own separate login session.", 13.5f, INK2, null);
            d.setGravity(Gravity.CENTER);
            d.setLineSpacing(0, 1.4f);
            LinearLayout.LayoutParams dlp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp2.topMargin = dp(8);
            d.setLayoutParams(dlp2);
            box.addView(d);
            Button first = new Button(this);
            first.setText("Create your first profile");
            first.setTextSize(14);
            first.setTypeface(Fonts.semibold(this));
            first.setTextColor(Color.WHITE);
            first.setAllCaps(false);
            first.setBackground(Ui.press(BLUE, BLUE_DARK, dp(12), 0));
            first.setPadding(dp(20), dp(12), dp(20), dp(12));
            LinearLayout.LayoutParams flp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp2.topMargin = dp(16);
            first.setLayoutParams(flp2);
            first.setOnClickListener(v -> {
                Ui.haptic(v);
                showAddDialog();
            });
            box.addView(first);
            listBox.addView(box);
            allBox.removeAllViews();
            listBox.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        // 1.8.0 directory (Master's pattern, 3 Dec 2026): the whole
        // profile list lives here, in two clear sections. BANGUN on
        // top (pinned first, then most recently opened, the deck
        // order the Hub has always used), TIDUR below, each header
        // carrying its live count. The search field above filters
        // both sections at once. The old capped deck and its See all
        // panel are absorbed by this list: every profile is visible
        // and reachable from the home page itself.
        listBox.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        List<ProfileStore.Profile> bangun = new ArrayList<>();
        List<ProfileStore.Profile> tidur = new ArrayList<>();
        for (ProfileStore.Profile p : profiles) {
            if (!kunciCari.isEmpty()
                    && !p.name.toLowerCase().contains(kunciCari)) continue;
            if (HubState.isSleeping(this, p.slot)) tidur.add(p);
            else bangun.add(p);
        }
        bangun.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            if (a.opened != b.opened) return Long.compare(b.opened, a.opened);
            return 0;
        });
        tidur.sort((a, b) -> Long.compare(
                HubState.sleepRequestedAt(this, b.slot),
                HubState.sleepRequestedAt(this, a.slot)));
        // The currently open profile: the most recently opened one
        // that is awake; its row carries the accent edge marker.
        ProfileStore.Profile terbuka = null;
        for (ProfileStore.Profile p : bangun) {
            if (p.opened > 0) { terbuka = p; break; }
        }
        int idxAnim = 0;
        listBox.addView(dirKepalaSeksi("BANGUN", bangun.size()));
        if (bangun.isEmpty()) {
            listBox.addView(dirCatatan(kunciCari.isEmpty()
                    ? "Semua profil sedang tidur."
                    : "Tidak ada profil bangun yang cocok dengan pencarian."));
        }
        for (ProfileStore.Profile p : bangun) {
            View row = dirRow(p, false, p == terbuka);
            if (!hubAnimated && Ui.motionOk(this)) {
                row.setAlpha(0f);
                row.setTranslationY(dp(6));
                row.animate().alpha(1f).translationY(0f).setDuration(180)
                        .setInterpolator(Ui.EASE)
                        .setStartDelay(Math.min(idxAnim * 35L, 140L)).start();
            }
            idxAnim++;
            listBox.addView(row);
        }
        listBox.addView(dirKepalaSeksi("TIDUR", tidur.size()));
        if (tidur.isEmpty()) {
            listBox.addView(dirCatatan(kunciCari.isEmpty()
                    ? "Belum ada profil yang tidur."
                    : "Tidak ada profil tidur yang cocok dengan pencarian."));
        }
        for (ProfileStore.Profile p : tidur) {
            listBox.addView(dirRow(p, true, false));
        }
        // End-of-list line (VD board): how much of the directory
        // is on screen, in the mono accent.
        int tampil = bangun.size() + tidur.size();
        TextView kaki = tv(tampil + " dari " + profiles.size() + " profil · akhir daftar",
                10.5f, INK3, Fonts.mono(this));
        kaki.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams kflp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kflp.topMargin = dp(18);
        kaki.setLayoutParams(kflp);
        listBox.addView(kaki);
        hubAnimated = true;
        allBox.removeAllViews();
        if (allDialog != null && allDialog.isShowing()) fillAllList();
    }

    /** Full profile list panel behind the See all button: every
     *  profile as its usual card, in deck order, inside a fixed share
     *  of the screen with its own scroll. Opening a profile from here
     *  dismisses the panel (see openProfile). */
    private void showAllProfiles() {
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, 0));
        card.setPadding(dp(20), dp(18), dp(20), dp(16));

        TextView t = tv("All profiles (" + profiles.size() + ")", 18, INK, Fonts.bold(this));
        card.addView(t);

        ScrollView sc = new ScrollView(this);
        LinearLayout.LayoutParams sclp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.58f));
        sclp2.topMargin = dp(6);
        sc.setLayoutParams(sclp2);
        allListBox = new LinearLayout(this);
        allListBox.setOrientation(LinearLayout.VERTICAL);
        sc.addView(allListBox);
        card.addView(sc);

        Button close = smallButton("Close", PANEL, INK2, GARIS);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(14);
        close.setLayoutParams(clp);
        close.setOnClickListener(v -> dlg.dismiss());
        card.addView(close);

        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.94f);
            dlg.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.setOnDismissListener(d -> {
            if (allDialog == dlg) {
                allDialog = null;
                allListBox = null;
            }
        });
        allDialog = dlg;
        fillAllList();
        dlg.show();
    }

    private void fillAllList() {
        if (allListBox == null) return;
        allListBox.removeAllViews();
        List<ProfileStore.Profile> deck = new ArrayList<>(profiles);
        deck.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            if (a.opened != b.opened) return Long.compare(b.opened, a.opened);
            return 0;
        });
        for (ProfileStore.Profile p : deck) {
            allListBox.addView(profileRow(p));
        }
    }

    private void togglePin(ProfileStore.Profile p) {
        List<ProfileStore.Profile> all = ProfileStore.load(this);
        boolean now = !p.pinned;
        for (ProfileStore.Profile x : all) {
            if (x.slot == p.slot) x.pinned = now;
        }
        ProfileStore.save(this, all);
        p.pinned = now;
        Bahasa.toast(this, now ? p.name + " pinned to the main deck"
                : p.name + " unpinned", Toast.LENGTH_SHORT).show();
        refresh();
    }

    // ---------- 1.8.0 profile directory ----------

    private View dirKepalaSeksi(String nama, int jumlah) {
        TextView t = tv(nama + " · " + jumlah, 11, INK3, Fonts.mono(this));
        t.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        lp.bottomMargin = dp(2);
        t.setLayoutParams(lp);
        return t;
    }

    private View dirCatatan(String teks) {
        TextView t = tv(teks, 12.5f, INK3, null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        lp.leftMargin = dp(2);
        t.setLayoutParams(lp);
        return t;
    }

    /** Avatar for the directory and the edit sheet: the user's photo
     *  when one is set, otherwise the letter avatar in the profile's
     *  own colour (Profile.color, which creation sets to slot-1, so
     *  honouring it changes nothing for existing profiles). */
    private View avatarDir(ProfileStore.Profile p, int ukuranDp) {
        FrameLayout box = new FrameLayout(this);
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        android.graphics.Bitmap foto = null;
        if (!p.photo.isEmpty()) {
            java.io.File f = new java.io.File(
                    new java.io.File(getFilesDir(), "profile_photos"), p.photo);
            if (f.exists()) foto = android.graphics.BitmapFactory.decodeFile(f.getPath());
        }
        if (foto != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(foto);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14));
                }
            });
            iv.setClipToOutline(true);
            box.addView(iv, new FrameLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        } else {
            // Paket poles: soft-tint rounded tile, the letter in the
            // profile's full colour (VD modern language, no solid
            // aura block).
            int warna = ProfileStore.AURA[Math.abs(p.color) % ProfileStore.AURA.length];
            TextView av = new TextView(this);
            av.setText(p.name.trim().isEmpty() ? "?" : p.name.trim().substring(0, 1).toUpperCase());
            av.setTextColor(warna);
            av.setTextSize(ukuranDp * 0.36f);
            av.setTypeface(Fonts.bodySemibold(this));
            av.setGravity(Gravity.CENTER);
            GradientDrawable ac = new GradientDrawable();
            ac.setColor((warna & 0x00FFFFFF) | 0x24000000);
            ac.setCornerRadius(dp(14));
            av.setBackground(ac);
            box.addView(av, new FrameLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        }
        int unread = HubState.unread(this, p.slot);
        if (unread > 0) {
            TextView badge = new TextView(this);
            badge.setText(String.valueOf(unread));
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(10.5f);
            badge.setTypeface(Fonts.bold(this));
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bd = new GradientDrawable();
            bd.setShape(GradientDrawable.OVAL);
            bd.setColor(BLUE);
            bd.setStroke(dp(2), PANEL);
            badge.setBackground(bd);
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(19), dp(19));
            blp.gravity = Gravity.TOP | Gravity.RIGHT;
            box.addView(badge, blp);
        }
        return box;
    }

    private View dirRow(ProfileStore.Profile p, boolean tidur, boolean terbuka) {
        boolean deleting = p.id.startsWith("deleting:");
        boolean inCall = p.id.equals(CallMode.freshOwner(this));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        // Paket poles: no hairline border; one uniform soft shadow
        // on every card, radius 20, 68px touch target (VD board).
        row.setBackground(Ui.press(PANEL, TEKAN, dp(20), 0));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            row.setElevation(dp(2));
        }
        row.setMinimumHeight(dp(68));
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(8);
        row.setLayoutParams(rlp);

        View av = avatarDir(p, 48);
        if (terbuka) {
            // The open profile carries the accent check badge
            // (VD board), replacing the old left edge bar.
            FrameLayout kotak = (FrameLayout) av;
            FrameLayout ckb = Ui.lencanaCentang(this, 20, 12, PANEL, 2);
            FrameLayout.LayoutParams cklp = new FrameLayout.LayoutParams(dp(20), dp(20));
            cklp.gravity = Gravity.BOTTOM | Gravity.RIGHT;
            ckb.setLayoutParams(cklp);
            kotak.addView(ckb);
        }
        LinearLayout.LayoutParams avlp = (LinearLayout.LayoutParams) av.getLayoutParams();
        avlp.leftMargin = dp(2);
        av.setLayoutParams(avlp);
        av.setOnClickListener(v -> {
            Ui.haptic(v);
            showEditSheet(p);
        });
        row.addView(av);

        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        ident.setPadding(dp(12), 0, dp(6), 0);
        ident.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nama = tv(p.name, 15, INK, Fonts.bodySemibold(this));
        nama.setMaxLines(1);
        nama.setEllipsize(TextUtils.TruncateAt.END);
        ident.addView(nama);
        String status;
        if (deleting) status = "Menghapus... buka sekali lagi untuk menyelesaikan";
        else if (inCall) status = "Sedang menelepon";
        else if (tidur) {
            long req = HubState.sleepRequestedAt(this, p.slot);
            status = req > 0 ? "Tidur sejak " + relative(req) : "Sedang tidur";
        } else if (p.opened > 0) status = "Terakhir aktif " + relative(p.opened);
        else status = "Belum masuk";
        if (p.pinned && !deleting) status += " · Ditandai";
        TextView st = tv(status, 12.5f, inCall ? GREEN : INK3,
                inCall ? Fonts.bodySemibold(this) : Fonts.body(this));
        st.setMaxLines(1);
        st.setEllipsize(TextUtils.TruncateAt.END);
        // Status dot chip language (VD board): cyan awake, grey asleep.
        GradientDrawable titik = new GradientDrawable();
        titik.setShape(GradientDrawable.OVAL);
        titik.setColor(tidur ? Ui.ABU_TIDUR : CYAN);
        titik.setBounds(0, 0, dp(7), dp(7));
        st.setCompoundDrawables(titik, null, null, null);
        st.setCompoundDrawablePadding(dp(6));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = dp(3);
        st.setLayoutParams(stlp);
        ident.addView(st);
        row.addView(ident);

        if (!deleting && tidur) {
            // Wake = the family power icon in a soft circle (VD
            // board), same openProfile behaviour as the old label.
            FrameLayout bangun = new FrameLayout(this);
            bangun.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
            GradientDrawable bc = new GradientDrawable();
            bc.setShape(GradientDrawable.OVAL);
            bc.setColor(GRAY_BG);
            bangun.setBackground(bc);
            ImageView bi = new ImageView(this);
            bi.setImageResource(R.drawable.ic_paket_daya);
            bi.setColorFilter(NavBar.AKSEN);
            bi.setPadding(dp(10), dp(10), dp(10), dp(10));
            bangun.addView(bi, new FrameLayout.LayoutParams(dp(38), dp(38)));
            bangun.setOnClickListener(v -> {
                Ui.haptic(v);
                openProfile(p);
            });
            row.addView(bangun);
        } else if (!deleting) {
            // x = sleep this profile now (Master's semantics, same as
            // the Hub): it moves to the TIDUR section, stays listed,
            // and can be woken again. It is NOT delete.
            FrameLayout xb = new FrameLayout(this);
            xb.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
            GradientDrawable xc = new GradientDrawable();
            xc.setShape(GradientDrawable.OVAL);
            xc.setColor(GRAY_BG);
            xb.setBackground(xc);
            ImageView xi = new ImageView(this);
            xi.setImageResource(R.drawable.ic_x);
            xi.setColorFilter(INK2);
            xi.setPadding(dp(9), dp(9), dp(9), dp(9));
            xb.addView(xi, new FrameLayout.LayoutParams(dp(34), dp(34)));
            xb.setOnClickListener(v -> {
                Ui.haptic(v);
                if (Ui.motionOk(this)) {
                    row.animate().alpha(0.25f).translationY(dp(8)).setDuration(250)
                            .setInterpolator(Ui.EASE).start();
                }
                hubHandler.postDelayed(() -> {
                    HubState.requestSleep(this, p.slot);
                    Bahasa.toast(this, p.name + " tidur", Toast.LENGTH_SHORT).show();
                    refresh();
                }, Ui.motionOk(this) ? 250 : 0);
            });
            row.addView(xb);
        }
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            openProfile(p);
        });
        row.setOnLongClickListener(v -> {
            Ui.haptic(v);
            showEditSheet(p);
            return true;
        });
        return row;
    }

    private TextView sheetAksi(String teks, int warna) {
        TextView t = tv(teks, 15, warna, Fonts.regular(this));
        t.setPadding(dp(4), dp(13), dp(4), dp(13));
        t.setBackground(Ui.press(Color.TRANSPARENT, TEKAN_LEMBUT, dp(8), 0));
        return t;
    }

    /** Free profile customisation (Master, 3 Dec 2026): change the
     *  photo, rename, pick the avatar colour, pin, sleep or wake, and
     *  delete. Every action the old profile card carried lives here,
     *  plus the photo and colour controls. */
    private void showEditSheet(ProfileStore.Profile p) {
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, 0));
        card.setPadding(dp(20), dp(16), dp(20), dp(14));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(avatarDir(p, 40));
        TextView nm = tv(p.name, 16, INK, Fonts.semibold(this));
        nm.setPadding(dp(12), 0, 0, 0);
        nm.setMaxLines(1);
        nm.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(nm);
        card.addView(head);
        View garis = new View(this);
        garis.setBackgroundColor(GARIS);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        glp.topMargin = dp(12);
        glp.bottomMargin = dp(4);
        garis.setLayoutParams(glp);
        card.addView(garis);

        TextView buka = sheetAksi("Buka profil", INK);
        buka.setOnClickListener(v -> { dlg.dismiss(); openProfile(p); });
        card.addView(buka);
        TextView foto = sheetAksi("Ganti foto profil", INK);
        foto.setOnClickListener(v -> {
            dlg.dismiss();
            fotoUntukId = p.id;
            try {
                Intent pick = new Intent(Intent.ACTION_PICK);
                pick.setType("image/*");
                startActivityForResult(pick, REQ_PHOTO);
            } catch (Exception e) {
                Bahasa.toast(this, "Pemilih foto tidak tersedia", Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(foto);
        if (!p.photo.isEmpty()) {
            TextView hapusFoto = sheetAksi("Hapus foto (kembali ke huruf)", INK);
            hapusFoto.setOnClickListener(v -> {
                dlg.dismiss();
                simpanProfil(p, x -> x.photo = "");
                refresh();
            });
            card.addView(hapusFoto);
        }
        TextView rename = sheetAksi("Rename", INK);
        rename.setOnClickListener(v -> { dlg.dismiss(); showRenameDialog(p); });
        card.addView(rename);

        TextView lblWarna = tv("Warna avatar", 12, INK3,
                Typeface.create("sans-serif", Typeface.BOLD));
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(10);
        wlp.bottomMargin = dp(6);
        lblWarna.setLayoutParams(wlp);
        card.addView(lblWarna);
        LinearLayout barisWarna = new LinearLayout(this);
        barisWarna.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < ProfileStore.AURA.length; i++) {
            final int idxW = i;
            View chip = new View(this);
            GradientDrawable cd = new GradientDrawable();
            cd.setShape(GradientDrawable.OVAL);
            cd.setColor(ProfileStore.AURA[i]);
            if (Math.abs(p.color) % ProfileStore.AURA.length == i) {
                cd.setStroke(dp(2), INK);
            }
            chip.setBackground(cd);
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(dp(30), dp(30));
            chlp.rightMargin = dp(8);
            chip.setLayoutParams(chlp);
            chip.setOnClickListener(v -> {
                dlg.dismiss();
                simpanProfil(p, x -> x.color = idxW);
                refresh();
            });
            barisWarna.addView(chip);
        }
        card.addView(barisWarna);

        TextView pin = sheetAksi(p.pinned ? "Lepas tanda (unpin)" : "Tandai (pin)", INK);
        pin.setOnClickListener(v -> { dlg.dismiss(); togglePin(p); });
        card.addView(pin);
        boolean tidur = HubState.isSleeping(this, p.slot);
        if (!p.id.startsWith("deleting:")) {
            TextView sw = sheetAksi(tidur ? "Bangunkan" : "Tidurkan", INK);
            sw.setOnClickListener(v -> {
                dlg.dismiss();
                if (tidur) openProfile(p);
                else {
                    HubState.requestSleep(this, p.slot);
                    Bahasa.toast(this, p.name + " tidur", Toast.LENGTH_SHORT).show();
                    refresh();
                }
            });
            card.addView(sw);
        }
        TextView keluar = sheetAksi("Keluar dan log in kembali", INK);
        keluar.setOnClickListener(v -> {
            dlg.dismiss();
            panelDialog("Keluar dan log in kembali",
                    "Sesi profil ini dibersihkan lalu halaman log in dibuka. Profil lain tidak disentuh.",
                    null, "Keluar", false, () -> {
                        HubState.clearSleep(this, p.slot);
                        Intent i = new Intent(this, ProfileStore.activityClassForSlot(p.slot));
                        i.putExtra(BaseProfileActivity.EXTRA_PROFILE_ID, p.id);
                        i.putExtra(BaseProfileActivity.EXTRA_PROFILE_NAME, p.name);
                        i.putExtra(BaseProfileActivity.EXTRA_SLOT, p.slot);
                        i.putExtra(BaseProfileActivity.EXTRA_KELUAR_LOGIN, true);
                        startActivity(i);
                    }).show();
        });
        card.addView(keluar);
        TextView del = sheetAksi("Hapus profil", RED);
        del.setOnClickListener(v -> { dlg.dismiss(); confirmDelete(p); });
        card.addView(del);

        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            dlg.getWindow().setGravity(Gravity.BOTTOM);
        }
        if (Ui.motionOk(this)) {
            card.setTranslationY(dp(24));
            card.setAlpha(0f);
            card.animate().translationY(0f).alpha(1f).setDuration(280)
                    .setInterpolator(Ui.EASE).start();
        }
        dlg.show();
    }

    private interface UbahProfil {
        void ubah(ProfileStore.Profile p);
    }

    private void simpanProfil(ProfileStore.Profile target, UbahProfil u) {
        List<ProfileStore.Profile> all = ProfileStore.load(this);
        for (ProfileStore.Profile x : all) {
            if (x.id.equals(target.id)) u.ubah(x);
        }
        // Keep the caller's object in step for the immediate refresh.
        u.ubah(target);
        ProfileStore.save(this, all);
    }

    private View profileRow(ProfileStore.Profile p) {
        boolean deleting = p.id.startsWith("deleting:");
        boolean opened = p.opened > 0;
        boolean inCall = p.id.equals(CallMode.freshOwner(this));
        int unread = HubState.unread(this, p.slot);

        // 1.6.0 card: identity block on top, hairline, text actions in
        // a footer row. The old stacked Open/Delete pill column read
        // like a stock admin table; the unread count now rides the
        // avatar as a badge instead of a second chip row.
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, GARIS));
        card.setPadding(dp(16), dp(14), dp(16), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);

        FrameLayout avatarBox = new FrameLayout(this);
        avatarBox.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView avatar = new TextView(this);
        avatar.setText(p.name.trim().isEmpty() ? "?" : p.name.trim().substring(0, 1).toUpperCase());
        avatar.setTextColor(Color.WHITE);
        avatar.setTextSize(16);
        avatar.setTypeface(Fonts.semibold(this));
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable ac = new GradientDrawable();
        ac.setShape(GradientDrawable.OVAL);
        ac.setColor(ProfileStore.AURA[(p.slot - 1) % ProfileStore.AURA.length]);
        avatar.setBackground(ac);
        avatarBox.addView(avatar, new FrameLayout.LayoutParams(dp(46), dp(46)));
        View pdot = new View(this);
        GradientDrawable pd = new GradientDrawable();
        pd.setShape(GradientDrawable.OVAL);
        pd.setColor(opened ? GREEN : 0xFFC9CCD4);
        pd.setStroke(dp(2), PANEL);
        pdot.setBackground(pd);
        FrameLayout.LayoutParams pdlp = new FrameLayout.LayoutParams(dp(12), dp(12));
        pdlp.gravity = Gravity.BOTTOM | Gravity.RIGHT;
        avatarBox.addView(pdot, pdlp);
        if (unread > 0) {
            TextView badge = new TextView(this);
            badge.setText(String.valueOf(unread));
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(10.5f);
            badge.setTypeface(Fonts.bold(this));
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bd = new GradientDrawable();
            bd.setShape(GradientDrawable.OVAL);
            bd.setColor(BLUE);
            bd.setStroke(dp(2), PANEL);
            badge.setBackground(bd);
            FrameLayout.LayoutParams blp2 = new FrameLayout.LayoutParams(dp(19), dp(19));
            blp2.gravity = Gravity.TOP | Gravity.RIGHT;
            avatarBox.addView(badge, blp2);
        }
        top.addView(avatarBox);

        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        ident.setPadding(dp(13), 0, dp(4), 0);
        ident.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView name = tv(p.name, 15, INK, Fonts.semibold(this));
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        ident.addView(name);
        String meta = deleting ? "Deleting... reopen it once to finish the wipe"
                : inCall ? "In a call now"
                : HubState.isSleeping(this, p.slot) ? "Asleep \u00b7 resting until reopened"
                : opened ? "Asleep \u00b7 last opened " + relative(p.opened)
                : "Not signed in yet";
        if (p.pinned && !deleting) meta = meta + " \u00b7 Pinned";
        TextView metaTv = tv(meta, 12.5f, inCall ? GREEN : INK3,
                inCall ? Fonts.semibold(this) : null);
        metaTv.setMaxLines(1);
        metaTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(3);
        metaTv.setLayoutParams(mlp);
        ident.addView(metaTv);
        top.addView(ident);

        View line = new View(this);
        line.setBackgroundColor(GARIS);
        LinearLayout.LayoutParams linelp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        linelp.topMargin = dp(12);
        line.setLayoutParams(linelp);
        card.addView(line);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView open = tv("Open", 13f, BLUE_DARK, Fonts.semibold(this));
        open.setBackground(Ui.press(Color.TRANSPARENT, TEKAN_LEMBUT, dp(8), 0));
        open.setPadding(dp(8), dp(9), dp(10), dp(9));
        open.setOnClickListener(v -> {
            Ui.haptic(v);
            openProfile(p);
        });
        actions.addView(open);
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        actions.addView(spacer);
        if (!deleting) {
            TextView pin = tv(p.pinned ? "Unpin" : "Pin", 13f, INK2, Fonts.semibold(this));
            pin.setBackground(Ui.press(Color.TRANSPARENT, TEKAN_LEMBUT, dp(8), 0));
            pin.setPadding(dp(8), dp(9), dp(8), dp(9));
            pin.setOnClickListener(v -> {
                Ui.haptic(v);
                togglePin(p);
            });
            actions.addView(pin);
        }
        if (!deleting) {
            TextView rename = tv("Rename", 13f, INK2, Fonts.semibold(this));
            rename.setBackground(Ui.press(Color.TRANSPARENT, TEKAN_LEMBUT, dp(8), 0));
            rename.setPadding(dp(8), dp(9), dp(8), dp(9));
            rename.setOnClickListener(v -> {
                Ui.haptic(v);
                showRenameDialog(p);
            });
            actions.addView(rename);
        }
        if (!deleting && opened && !inCall && !HubState.isSleeping(this, p.slot)) {
            TextView sleep = tv("Sleep", 13f, INK2, Fonts.semibold(this));
            sleep.setBackground(Ui.press(Color.TRANSPARENT, TEKAN_LEMBUT, dp(8), 0));
            sleep.setPadding(dp(8), dp(9), dp(8), dp(9));
            sleep.setOnClickListener(v -> {
                Ui.haptic(v);
                HubState.requestSleep(this, p.slot);
                Bahasa.toast(this, p.name + " is going to sleep", Toast.LENGTH_SHORT).show();
                refresh();
            });
            actions.addView(sleep);
        }
        TextView del = tv("Delete", 13f, RED, Fonts.semibold(this));
        del.setBackground(Ui.press(Color.TRANSPARENT, RED_BG, dp(8), 0));
        del.setPadding(dp(10), dp(9), dp(8), dp(9));
        del.setOnClickListener(v -> {
            Ui.haptic(v);
            confirmDelete(p);
        });
        actions.addView(del);
        card.addView(actions);

        // The whole card opens the profile, and it answers the touch
        // with a small press scale so it never feels dead.
        card.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(90).setInterpolator(Ui.EASE).start();
            } else if (ev.getAction() == android.view.MotionEvent.ACTION_UP
                    || ev.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140).setInterpolator(Ui.EASE).start();
            }
            return false;
        });
        card.setOnClickListener(v -> {
            Ui.haptic(v);
            openProfile(p);
        });
        return card;
    }

    private Button smallButton(String text, int bg, int fg, int stroke) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setTypeface(Fonts.semibold(this));
        b.setTextColor(fg);
        int pressedBg = bg == BLUE ? BLUE_DARK : bg == RED_BG ? 0xFFF9DAD6 : 0xFFEDEDF1;
        b.setBackground(Ui.press(bg, pressedBg, dp(9), stroke));
        b.setPadding(dp(14), dp(10), dp(14), dp(10));
        b.setAllCaps(false);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    private void openProfile(ProfileStore.Profile p) {
        if (allDialog != null && allDialog.isShowing()) allDialog.dismiss();
        // Opening a profile wakes it: any manual Sleep state clears.
        HubState.clearSleep(this, p.slot);
        // Stamp last opened, like the desktop Hub "terakhir" record.
        List<ProfileStore.Profile> all = ProfileStore.load(this);
        for (ProfileStore.Profile x : all) {
            if (x.slot == p.slot) x.opened = System.currentTimeMillis();
        }
        ProfileStore.save(this, all);
        p.opened = System.currentTimeMillis();

        Intent i = new Intent(this, ProfileStore.activityClassForSlot(p.slot));
        i.putExtra(BaseProfileActivity.EXTRA_PROFILE_ID, p.id);
        i.putExtra(BaseProfileActivity.EXTRA_PROFILE_NAME, p.name);
        i.putExtra(BaseProfileActivity.EXTRA_SLOT, p.slot);
        startActivity(i);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    /**
     * Custom panel in the Hub design language (white card, 16dp radius,
     * Poppins title, rounded input, blue primary button). Replaces the
     * stock Android AlertDialog, which Riki flagged as still looking
     * "classic" next to the redesigned screens.
     */
    private android.app.Dialog panelDialog(String title, String message, EditText input,
                                             String positiveText, boolean positiveDanger,
                                             Runnable onPositive) {
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, 0));
        card.setPadding(dp(24), dp(22), dp(24), dp(20));

        TextView t = tv(title, 18, INK, Fonts.bold(this));
        card.addView(t);

        if (message != null) {
            TextView m = tv(message, 13.5f, INK2, null);
            m.setLineSpacing(0, 1.4f);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = dp(8);
            m.setLayoutParams(mlp);
            card.addView(m);
        }

        if (input != null) {
            input.setTextColor(INK);
            input.setHintTextColor(INK3);
            input.setTextSize(15);
            input.setSingleLine(true);
            input.setBackground(round(PANEL, 9, GARIS));
            input.setOnFocusChangeListener((v, hasFocus) ->
                    input.setBackground(round(PANEL, 9, hasFocus ? BLUE : GARIS)));
            input.setPadding(dp(14), dp(11), dp(14), dp(11));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = dp(14);
            input.setLayoutParams(ilp);
            card.addView(input);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(20);
        row.setLayoutParams(rlp);

        Button cancel = smallButton("Cancel", PANEL, INK2, GARIS);
        cancel.setOnClickListener(v -> dlg.dismiss());
        row.addView(cancel);

        Button ok = positiveDanger
                ? smallButton(positiveText, RED_BG, RED, 0xFFEFC4C0)
                : smallButton(positiveText, BLUE, Color.WHITE, 0);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.leftMargin = dp(9);
        ok.setLayoutParams(olp);
        ok.setOnClickListener(v -> {
            dlg.dismiss();
            onPositive.run();
        });
        row.addView(ok);
        card.addView(row);

        dlg.setOnShowListener(d -> {
            if (Ui.motionOk(this)) {
                card.setAlpha(0f);
                card.setScaleX(0.96f);
                card.setScaleY(0.96f);
                card.setTranslationY(dp(8));
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                        .setDuration(220).setInterpolator(Ui.EASE).start();
            }
        });
        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            dlg.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dlg;
    }

    private void showAddDialog() {
        if (!ProfileStore.canAdd(profiles)) {
            Bahasa.toast(this, "Profile limit reached (" + ProfileStore.MAX_PROFILES + ")", Toast.LENGTH_LONG).show();
            return;
        }
        EditText input = new EditText(this);
        input.setHint("New profile name");
        android.app.Dialog dlg = panelDialog("New profile", null, input, "Create", false, () -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) name = "Profile " + (profiles.size() + 1);
            int slot = ProfileStore.freeSlot(profiles);
            if (slot < 0) {
                Bahasa.toast(this, "No free profile slot", Toast.LENGTH_LONG).show();
                return;
            }
            ProfileStore.Profile p = new ProfileStore.Profile(
                    "profil-" + System.currentTimeMillis(), name, slot, slot - 1);
            profiles.add(p);
            ProfileStore.save(this, profiles);
            refresh();
            showShiftSplash(p);
        });
        dlg.show();
        input.requestFocus();
    }

    /**
     * Port of the desktop splash_shift.html: white screen, smaller wordmark,
     * "Preparing new profile" with animated dots and a cyan progress line
     * filling to 82%, then the new profile opens.
     */
    private void showShiftSplash(ProfileStore.Profile p) {
        if (shiftShowing) return;
        shiftShowing = true;
        ViewGroup content = findViewById(android.R.id.content);
        FrameLayout overlay = new FrameLayout(this);
        // 1.8.2: the shift splash follows the theme like the
        // opening Splash (it was hard white in every theme).
        overlay.setBackgroundColor(BG);

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.gravity = Gravity.CENTER;
        overlay.addView(wrap, wlp);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.BOTTOM);
        brand.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // center the brand row inside wrap
        ((LinearLayout.LayoutParams) brand.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;
        // Official wordmark image (1.7.1), not typeset text.
        brand.addView(Ui.wordmark(this, 46));
        wrap.addView(brand);

        TextView teks = tv("Preparing new profile", 15, INK,
                Typeface.create("sans-serif", Typeface.BOLD));
        teks.setLetterSpacing(0.02f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(20);
        teks.setLayoutParams(tlp);
        wrap.addView(teks);

        // Progress line: 150dp x 3dp, track #E8E8EE, fill cyan to 82%
        FrameLayout track = new FrameLayout(this);
        track.setBackground(round(GARIS, 99, 0));
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(dp(150), dp(3));
        trlp.topMargin = dp(20);
        track.setLayoutParams(trlp);
        View fill = new View(this);
        fill.setBackground(round(CYAN, 99, 0));
        track.addView(fill, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        wrap.addView(track);

        wrap.setAlpha(0f);
        wrap.setScaleX(0.96f);
        wrap.setScaleY(0.96f);
        wrap.setTranslationY(dp(8));
        wrap.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setStartDelay(60).setDuration(320)
                .setInterpolator(Ui.EASE).start();

        fill.setPivotX(0f);
        if (Ui.motionOk(this)) {
            fill.setScaleX(0f);
            fill.animate().scaleX(0.82f).setStartDelay(180).setDuration(900)
                    .setInterpolator(Ui.EASE).start();
        } else {
            fill.setScaleX(0.82f);
        }

        Handler h = new Handler(Looper.getMainLooper());
        String base = "Preparing new profile";
        Runnable[] tick = new Runnable[1];
        int[] step = {0};
        tick[0] = () -> {
            String[] dots = {"", ".", "..", "..."};
            teks.setText(base + dots[step[0] % 4]);
            step[0]++;
            if (shiftShowing) h.postDelayed(tick[0], 300);
        };
        h.postDelayed(tick[0], 300);

        Runnable finishShift = () -> {
            if (!shiftShowing) return;
            shiftShowing = false;
            h.removeCallbacks(tick[0]);
            overlay.animate().alpha(0f).setDuration(200).setInterpolator(Ui.EASE).withEndAction(() -> {
                content.removeView(overlay);
                openProfile(p);
            }).start();
        };
        overlay.setOnClickListener(v -> finishShift.run());
        h.postDelayed(finishShift, 1400);

        content.addView(overlay, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ---------- Settings (1.5.0) ----------

    private LinearLayout settingRow(String title, String descText, TextView[] descHolder,
                                    Button[] btnHolder, String btnText, View.OnClickListener onBtn,
                                    Button[] btn2Holder, String btn2Text, View.OnClickListener onBtn2) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row.setLayoutParams(lp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(tv(title, 14, INK, Typeface.create("sans-serif", Typeface.BOLD)));
        TextView desc = tv(descText, 12, INK3, null);
        desc.setLineSpacing(0, 1.3f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(2);
        desc.setLayoutParams(dlp);
        texts.addView(desc);
        if (descHolder != null) descHolder[0] = desc;
        row.addView(texts);

        Button b = smallButton(btnText, GRAY_BG, INK2, GARIS);
        b.setOnClickListener(v -> {
            Ui.haptic(v);
            onBtn.onClick(v);
        });
        if (btnHolder != null) btnHolder[0] = b;
        row.addView(b);

        if (btn2Holder != null && onBtn2 != null) {
            Button b2 = smallButton(btn2Text, GRAY_BG, INK2, GARIS);
            LinearLayout.LayoutParams b2lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            b2lp.leftMargin = dp(7);
            b2.setLayoutParams(b2lp);
            b2.setOnClickListener(v -> {
                Ui.haptic(v);
                onBtn2.onClick(v);
            });
            btn2Holder[0] = b2;
            row.addView(b2);
        }
        return row;
    }

    private void styleToggle(Button b, boolean on, boolean danger) {
        if (b == null) return;
        if (!on) {
            b.setTextColor(INK2);
            b.setBackground(Ui.press(GRAY_BG, 0xFFEDEDF1, dp(9), GARIS));
        } else if (danger) {
            b.setTextColor(RED);
            b.setBackground(Ui.press(RED_BG, darkTheme ? 0xFF4A2422 : 0xFFF9DAD6, dp(9),
                    darkTheme ? 0xFF6E3532 : 0xFFEFC4C0));
        } else {
            b.setTextColor(BLUE);
            b.setBackground(Ui.press(darkTheme ? 0xFF182848 : 0xFFEAF1FE,
                    darkTheme ? 0xFF1E3A66 : 0xFFD7E5FD, dp(9),
                    darkTheme ? 0xFF2A4A7F : 0xFFB8CFFA));
        }
    }

    private void refreshSettings() {
        if (freezeBtn != null) {
            boolean on = HubState.manualFreeze(this);
            freezeBtn.setText(on ? "Release" : "Freeze");
            styleToggle(freezeBtn, on, true);
            freezeDesc.setText(on
                    ? "Other profiles are frozen right now. Tap Release to wake them."
                    : "Freeze every other profile at once, as if a call was on. Their notifications pause until released.");
        }
        if (quietBtn != null) {
            boolean on = HubState.quietEnabled(this);
            quietBtn.setText(on ? "On" : "Off");
            styleToggle(quietBtn, on, false);
            quietDesc.setText(on
                    ? "On, " + HubState.fmtMin(HubState.quietStartMin(this)) + " to "
                            + HubState.fmtMin(HubState.quietEndMin(this))
                            + ". Messages still arrive, but silently, inside the window."
                    : "Off. Messages ring at all hours.");
        }
        if (ecoBtn != null) {
            boolean on = HubState.eco(this);
            ecoBtn.setText(on ? "On" : "Off");
            styleToggle(ecoBtn, on, false);
            ecoDesc.setText(on
                    ? "On. Background scans run every 60 s; a notification can lag a little."
                    : "Off. Background scans run every 60 s.");
        }
        if (watchBtn != null) {
            boolean on = HubState.watchEnabled(this);
            watchBtn.setText(on ? "On" : "Off");
            styleToggle(watchBtn, on, false);
            watchDesc.setText(on
                    ? "On. Opened profiles are watched for new messages."
                    : "Off. The watcher service is stopped and no profile is watched, until this is turned on again.");
        }
        if (lockBtn != null) {
            boolean has = HubState.hasPin(this);
            boolean on = HubState.lockEnabled(this);
            lockBtn.setText(on ? "On" : "Off");
            styleToggle(lockBtn, on, false);
            lockPinBtn.setText(has ? "PIN" : "Set PIN");
            lockDesc.setText(!has
                    ? "No PIN set yet. Set one to protect every signed-in account in here."
                    : on ? "On. A PIN, or your fingerprint, is required to open Osvyn."
                    : "A PIN is set, but the lock is off.");
        }
        if (dlDesc != null) {
            dlDesc.setText("Files downloaded through the app land in "
                    + HubState.dlFolderLabel(this) + ", reopenable from here.");
        }
        if (updateBanner != null) {
            String latest = HubState.latestVersion(this);
            boolean newer = !latest.isEmpty()
                    && HubState.compareVersions(latest, installedVersion()) > 0;
            updateBanner.setVisibility(newer ? View.VISIBLE : View.GONE);
            if (newer) {
                updateBanner.setText(Bahasa.t(this, "Pembaruan tersedia: Osvyn Mobile ")
                        + latest + Bahasa.t(this, " - ketuk untuk unduh dan pasang"));
            }
        }
    }

    private String installedVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    private void toggleFreeze() {
        boolean next = !HubState.manualFreeze(this);
        HubState.setBool(this, "freeze.manual", next);
        CallMode.setActive(this, "hub-manual", next);
        refresh();
    }

    private void toggleQuiet() {
        HubState.setBool(this, "quiet.enabled", !HubState.quietEnabled(this));
        refresh();
    }

    private void showQuietDialog() {
        EditText input = new EditText(this);
        input.setText(HubState.fmtMin(HubState.quietStartMin(this)) + "-"
                + HubState.fmtMin(HubState.quietEndMin(this)));
        input.setHint("22:00-07:00");
        panelDialog("Quiet hours", "Write the window as start-end, for example 22:00-07:00.",
                input, "Save", false, () -> {
                    String[] parts = input.getText().toString().trim().split("-");
                    Integer start = parts.length == 2 ? parseHm(parts[0]) : null;
                    Integer end = parts.length == 2 ? parseHm(parts[1]) : null;
                    if (start == null || end == null) {
                        Bahasa.toast(this, "Time format not recognized", Toast.LENGTH_LONG).show();
                        return;
                    }
                    HubState.setQuietWindow(this, start, end);
                    HubState.setBool(this, "quiet.enabled", true);
                    refresh();
                }).show();
    }

    private Integer parseHm(String s) {
        try {
            String[] hm = s.trim().split(":");
            int h = Integer.parseInt(hm[0].trim());
            int m = hm.length > 1 ? Integer.parseInt(hm[1].trim()) : 0;
            if (h < 0 || h > 23 || m < 0 || m > 59) return null;
            return h * 60 + m;
        } catch (Exception e) {
            return null;
        }
    }

    private void toggleEco() {
        HubState.setBool(this, "eco.enabled", !HubState.eco(this));
        refresh();
    }

    /** Master watcher switch (1.7.7): off is a real stop, not a
     *  display state. The service is stopped now, WatchService.start
     *  refuses to run while off, profile pages never inject the
     *  watcher script, and a watcher already running in an open page
     *  is suspended on its next lifecycle pass. The flag lives in
     *  the shared HubState file, so it survives app restarts. */
    private void toggleWatch() {
        boolean next = !HubState.watchEnabled(this);
        HubState.setWatchEnabled(this, next);
        if (next) {
            WatchService.start(this);
        } else {
            stopService(new Intent(this, WatchService.class));
        }
        refresh();
    }

    private void toggleLock() {
        if (!HubState.hasPin(this)) {
            Bahasa.toast(this, "Set a PIN first", Toast.LENGTH_LONG).show();
            showPinDialog();
            return;
        }
        HubState.setBool(this, "lock.enabled", !HubState.lockEnabled(this));
        refresh();
    }

    private void showPinDialog() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("4 to 6 digits");
        panelDialog("App lock PIN", "This PIN opens Osvyn. Your fingerprint works too, when the phone has one enrolled.",
                input, "Save", false, () -> {
                    String pin = input.getText().toString().trim();
                    if (!pin.matches("\\d{4,6}")) {
                        Bahasa.toast(this, "PIN must be 4 to 6 digits", Toast.LENGTH_LONG).show();
                        return;
                    }
                    HubState.setPin(this, pin);
                    Bahasa.toast(this, "PIN saved, lock on", Toast.LENGTH_SHORT).show();
                    refresh();
                }).show();
    }

    // ---------- Rename profile (1.7.0) ----------

    private void showRenameDialog(ProfileStore.Profile p) {
        EditText input = new EditText(this);
        input.setText(p.name);
        input.setSelection(p.name.length());
        input.setHint("Profile name");
        panelDialog("Rename profile", "The new name shows in the Hub and in the profile's tab bar the next time it opens.",
                input, "Save", false, () -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Bahasa.toast(this, "Name cannot be empty", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (name.length() > 30) name = name.substring(0, 30);
                    List<ProfileStore.Profile> all = new ArrayList<>();
                    for (ProfileStore.Profile x : profiles) {
                        if (x.slot == p.slot) {
                            all.add(new ProfileStore.Profile(
                                    x.id, name, x.slot, x.color, x.opened));
                        } else {
                            all.add(x);
                        }
                    }
                    ProfileStore.save(this, all);
                    Bahasa.toast(this, "Renamed to " + name, Toast.LENGTH_SHORT).show();
                    refresh();
                }).show();
    }

    // ---------- Download folder (1.7.0) ----------

    private void showDlFolderDialog() {
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, 0));
        card.setPadding(dp(24), dp(22), dp(24), dp(20));
        card.addView(tv("Download folder", 18, INK, Fonts.bold(this)));
        TextView sub = tv("New downloads land in the folder you pick here. Files already downloaded stay where they are.", 12.5f, INK3, null);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(6);
        sub.setLayoutParams(slp);
        card.addView(sub);

        String current = HubState.dlFolder(this);
        for (int i = 0; i < HubState.DL_FOLDER_VALUES.length; i++) {
            final String value = HubState.DL_FOLDER_VALUES[i];
            boolean active = value.equals(current);
            TextView row = tv((active ? "●  " : "○  ") + HubState.DL_FOLDER_LABELS[i],
                    14.5f, active ? BLUE_DARK : INK, Fonts.semibold(this));
            row.setPadding(dp(6), dp(13), dp(6), dp(13));
            row.setBackground(Ui.press(Color.TRANSPARENT, TEKAN_LEMBUT, dp(8), 0));
            row.setOnClickListener(v -> {
                HubState.setDlFolder(this, value);
                dlg.dismiss();
                Bahasa.toast(this, "Downloads now land in " + HubState.dlFolderLabel(this),
                        Toast.LENGTH_SHORT).show();
                refresh();
            });
            card.addView(row);
            View dv = new View(this);
            dv.setBackgroundColor(GARIS);
            card.addView(dv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        }

        Button close = smallButton("Close", PANEL, INK2, GARIS);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(16);
        clp.gravity = Gravity.RIGHT;
        close.setLayoutParams(clp);
        close.setOnClickListener(v -> dlg.dismiss());
        card.addView(close);

        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            dlg.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    // ---------- Downloads history (1.5.0) ----------

    private void showDownloads() {
        org.json.JSONArray arr = HubState.loadDownloads(this);
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, 0));
        card.setPadding(dp(24), dp(22), dp(24), dp(20));
        card.addView(tv("Downloads", 18, INK, Fonts.bold(this)));

        if (arr.length() == 0) {
            TextView m = tv("Nothing has been downloaded through the app yet.", 13.5f, INK2, null);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = dp(8);
            m.setLayoutParams(mlp);
            card.addView(m);
        } else {
            ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            sv.addView(list);
            LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(320));
            svlp.topMargin = dp(10);
            sv.setLayoutParams(svlp);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "file");
                long size = o.optLong("size", 0);
                long at = o.optLong("at", 0);
                String prof = o.optString("profile", "");
                LinearLayout r = new LinearLayout(this);
                r.setOrientation(LinearLayout.VERTICAL);
                r.setPadding(0, dp(8), 0, dp(8));
                TextView n = tv(name, 13.5f, INK, Typeface.create("sans-serif", Typeface.BOLD));
                n.setMaxLines(1);
                r.addView(n);
                String meta = (size >= 1024 ? (size / 1024) + " KB" : size + " B")
                        + (at > 0 ? " - " + relative(at) : "")
                        + (prof.isEmpty() ? "" : " - " + prof);
                r.addView(tv(meta, 11.5f, INK3, null));
                r.setOnClickListener(v -> {
                    dlg.dismiss();
                    openDownload(name);
                });
                list.addView(r);
                View dv = new View(this);
                dv.setBackgroundColor(GARIS);
                list.addView(dv, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            }
            list.post(() -> {
                int h = list.getHeight();
                if (h > 0 && h < dp(320)) {
                    svlp.height = h;
                    sv.setLayoutParams(svlp);
                }
            });
            card.addView(sv);
        }

        Button close = smallButton("Close", PANEL, INK2, GARIS);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(16);
        clp.gravity = Gravity.RIGHT;
        close.setLayoutParams(clp);
        close.setOnClickListener(v -> dlg.dismiss());
        card.addView(close);

        dlg.setOnShowListener(d -> {
            if (Ui.motionOk(this)) {
                card.setAlpha(0f);
                card.setScaleX(0.96f);
                card.setScaleY(0.96f);
                card.setTranslationY(dp(8));
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                        .setDuration(220).setInterpolator(Ui.EASE).start();
            }
        });
        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            dlg.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void openDownload(String name) {
        try {
            Uri uri = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try (Cursor c = getContentResolver().query(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        new String[]{MediaStore.Downloads._ID},
                        MediaStore.Downloads.DISPLAY_NAME + "=?",
                        new String[]{name}, null)) {
                    if (c != null && c.moveToFirst()) {
                        uri = ContentUris.withAppendedId(
                                MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0));
                    }
                }
            }
            if (uri == null) {
                File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                File f = dir == null ? null : new File(dir, name);
                if (f != null && f.exists()) uri = Uri.fromFile(f);
            }
            if (uri == null) {
                Bahasa.toast(this, "File not found in Downloads", Toast.LENGTH_LONG).show();
                return;
            }
            String ext = "";
            int dot = name.lastIndexOf('.');
            if (dot >= 0) ext = name.substring(dot + 1).toLowerCase();
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, mime == null ? "*/*" : mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Bahasa.toast(this, "Could not open the file", Toast.LENGTH_LONG).show();
        }
    }

    // ---------- Profiles backup (1.5.0) ----------

    private void startExport() {
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "osvyn-profiles.json");
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            Bahasa.toast(this, "Export is not available on this phone", Toast.LENGTH_LONG).show();
        }
    }

    private void startImport() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            Bahasa.toast(this, "Import is not available on this phone", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_PHOTO) {
            // 1.8.0 profile photo: copy the picked image into the
            // app's own profile_photos folder (downscaled to 512 px),
            // so it survives the picker grant and other apps.
            try {
                android.graphics.Bitmap bmp;
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    bmp = android.graphics.BitmapFactory.decodeStream(in);
                }
                if (bmp == null) throw new Exception("gambar tidak terbaca");
                int maks = Math.max(bmp.getWidth(), bmp.getHeight());
                if (maks > 512) {
                    float skala = 512f / maks;
                    bmp = android.graphics.Bitmap.createScaledBitmap(bmp,
                            Math.max(1, (int) (bmp.getWidth() * skala)),
                            Math.max(1, (int) (bmp.getHeight() * skala)), true);
                }
                java.io.File dir = new java.io.File(getFilesDir(), "profile_photos");
                if (!dir.exists()) dir.mkdirs();
                String nama = "foto-" + Math.abs(fotoUntukId.hashCode()) + ".jpg";
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(
                        new java.io.File(dir, nama))) {
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out);
                }
                final String nm = nama;
                for (ProfileStore.Profile p : profiles) {
                    if (p.id.equals(fotoUntukId)) simpanProfil(p, x -> x.photo = nm);
                }
                Bahasa.toast(this, "Foto profil diganti", Toast.LENGTH_SHORT).show();
                refresh();
            } catch (Exception e) {
                Bahasa.toast(this, "Foto gagal dipasang", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (requestCode == REQ_EXPORT) {
            try {
                org.json.JSONArray arr = new org.json.JSONArray();
                for (ProfileStore.Profile p : profiles) {
                    org.json.JSONObject o = new org.json.JSONObject();
                    o.put("name", p.name);
                    o.put("color", p.color);
                    arr.put(o);
                }
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                    out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
                }
                Bahasa.toast(this, "Exported " + profiles.size() + " profiles", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Bahasa.toast(this, "Export failed", Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQ_IMPORT) {
            try {
                String text;
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] chunk = new byte[4096];
                    int n;
                    while ((n = in.read(chunk)) != -1) bos.write(chunk, 0, n);
                    text = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                }
                org.json.JSONArray arr = new org.json.JSONArray(text);
                List<ProfileStore.Profile> all = ProfileStore.load(this);
                java.util.Set<String> names = new java.util.HashSet<>();
                for (ProfileStore.Profile p : all) names.add(p.name);
                int added = 0;
                for (int i = 0; i < arr.length(); i++) {
                    if (!ProfileStore.canAdd(all)) break;
                    org.json.JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String name = o.optString("name", "").trim();
                    if (name.isEmpty() || names.contains(name)) continue;
                    int slot = ProfileStore.freeSlot(all);
                    if (slot < 0) break;
                    all.add(new ProfileStore.Profile(
                            "profil-" + System.currentTimeMillis() + "-" + slot,
                            name, slot, o.optInt("color", slot - 1)));
                    names.add(name);
                    added++;
                }
                if (added > 0) ProfileStore.save(this, all);
                refresh();
                Bahasa.toast(this, added > 0
                        ? "Imported " + added + " profiles. Sign in inside each one."
                        : "Nothing new to import", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Bahasa.toast(this, "Import failed: not a profiles file", Toast.LENGTH_LONG).show();
            }
        }
    }

    // ---------- Update check (1.5.0) ----------

    /** At most once per 6 hours, read the public repo README (it
     *  carries the current version) and remember the newest version
     *  seen. The banner in refreshSettings() does the comparing. */
    private void maybeCheckUpdate() {
        if (System.currentTimeMillis() - HubState.updateCheckedAt(this) < 6 * 3600_000L) return;
        new Thread(() -> {
            try {
                java.net.URL u = new java.net.URL(
                        "https://raw.githubusercontent.com/Whydiriki700/osvyn-mobile/main/README.md");
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) u.openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                Notify.hapusJenis(this, 9101);
                StringBuilder sb = new StringBuilder();
                try (java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null && sb.length() < 20000) {
                        sb.append(line).append('\n');
                    }
                }
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("Version (\\d+\\.\\d+\\.\\d+)").matcher(sb.toString());
                if (m.find()) {
                    HubState.setLatestVersion(this, m.group(1), System.currentTimeMillis());
                    runOnUiThread(this::refreshSettings);
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    private void confirmDelete(ProfileStore.Profile p) {
        panelDialog("Delete profile",
                "Delete \"" + p.name + "\"? Its sign-in data will be removed too.",
                null, "Delete", true, () -> {
                    List<ProfileStore.Profile> all = new ArrayList<>();
                    for (ProfileStore.Profile x : profiles) {
                        if (x.slot == p.slot) {
                            ProfileStore.Profile flagged = new ProfileStore.Profile(
                                    "deleting:" + x.id, x.name, x.slot, x.color, x.opened);
                            all.add(flagged);
                        } else {
                            all.add(x);
                        }
                    }
                    ProfileStore.save(this, all);
                    Intent i = new Intent(this, ProfileStore.activityClassForSlot(p.slot));
                    i.putExtra(BaseProfileActivity.EXTRA_PROFILE_ID, p.id);
                    i.putExtra(BaseProfileActivity.EXTRA_PROFILE_NAME, p.name);
                    i.putExtra(BaseProfileActivity.EXTRA_SLOT, p.slot);
                    i.putExtra(BaseProfileActivity.EXTRA_WIPE, true);
                    startActivity(i);
                    Bahasa.toast(this, "Wiping profile data...", Toast.LENGTH_SHORT).show();
                }).show();
    }
}
