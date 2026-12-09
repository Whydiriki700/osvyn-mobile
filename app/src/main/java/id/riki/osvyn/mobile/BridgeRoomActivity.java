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
import android.widget.FrameLayout;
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
            if (profilLokal != null) {
                boolean t = HubState.isSleeping(BridgeRoomActivity.this, profilLokal.slot);
                if (t != cerminTidur) cerminkanTidur(t);
            }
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

    // Paket poles 1.3 tahap 3-4: header identitas + sheet kontrol
    // profil (keputusan Master opsi C, jodoh nama).
    private TextView namaTv;
    private TextView statusTv;
    private FrameLayout ubinKepala;
    private View titikStatus;
    private String lawanStatus = "";
    private ProfileStore.Profile profilLokal;
    private LinearLayout komposer;
    private LinearLayout bilahTidur;
    private boolean cerminTidur = false;
    private boolean garisTidurSudah = false;
    private android.app.Dialog sheetDlg;
    private LinearLayout sheetIsi;
    private boolean kameraUntukProfil = false;
    private android.net.Uri kameraProfilUri;

    // Paket poles: attach files (Master, 8 Dec 2026). The tray of
    // picked files above the composer, the Lampirkan panel, and
    // the record of what the last sent message carried so its
    // bubble can render the mini file cards.
    private LinearLayout trayBox;
    private LinearLayout panelLampiran;
    private final java.util.List<Lampiran> lampiran = new java.util.ArrayList<>();
    private java.util.List<String> lampiranTerkirim = new java.util.ArrayList<>();
    private int indeksLampiran = -1;
    private android.net.Uri kameraUri;

    private static final class Lampiran {
        android.net.Uri uri;
        String nama;
        String mime;
        long ukuran;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        convId = getIntent().getIntExtra("conv", 0);
        nama = getIntent().getStringExtra("nama");
        lawan = getIntent().getStringExtra("lawan");
        grup = getIntent().getBooleanExtra("grup", false);
        if (nama == null) nama = "Chat";
        if (lawan == null) lawan = "";

        petakanLokal();
        Ui.terapkanGaya(this);
        terapkanTema();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(Ui.visibilitasBilah(this));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);

        // Header: back, name, mute.
        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        kepala.setBackgroundColor(PANEL);
        kepala.setPadding(dp(4), dp(6), dp(12), dp(6));
        ImageView kembali = new ImageView(this);
        kembali.setImageResource(R.drawable.ic_paket_kembali);
        kembali.setColorFilter(INK);
        kembali.setPadding(dp(13), dp(13), dp(13), dp(13));
        kembali.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        kembali.setOnClickListener(v -> finish());
        kepala.addView(kembali);
        if (grup) {
            TextView nm = tv(nama + " · Grup", 16, INK, Fonts.semibold(this));
            nm.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            nm.setMaxLines(1);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            kepala.addView(nm);
        } else {
            // Ruang grup nol perubahan; blok identitas hanya 1:1.
            kepala.addView(bangunBlokIdentitas());
        }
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
        gulir.setBackground(Ui.latar(this));
        gulir.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        kolom = new LinearLayout(this);
        kolom.setOrientation(LinearLayout.VERTICAL);
        kolom.setPadding(dp(14), dp(12), dp(14), dp(12));
        gulir.addView(kolom);
        shell.addView(gulir);

        // Paket poles: file tray + Lampirkan panel sit directly
        // above the composer; both start hidden.
        trayBox = new LinearLayout(this);
        trayBox.setOrientation(LinearLayout.VERTICAL);
        trayBox.setBackgroundColor(PANEL);
        trayBox.setPadding(dp(12), dp(8), dp(12), dp(2));
        trayBox.setVisibility(View.GONE);
        android.animation.LayoutTransition lt = new android.animation.LayoutTransition();
        lt.setDuration(260);
        lt.setInterpolator(android.animation.LayoutTransition.CHANGE_APPEARING, Ui.EASE);
        lt.setInterpolator(android.animation.LayoutTransition.CHANGE_DISAPPEARING, Ui.EASE);
        trayBox.setLayoutTransition(lt);
        shell.addView(trayBox);
        panelLampiran = bangunPanelLampiran();
        panelLampiran.setVisibility(View.GONE);
        shell.addView(panelLampiran);

        // Composer: attach button + writing column + the
        // Muse-pattern send button, vertically centred.
        komposer = new LinearLayout(this);
        komposer.setOrientation(LinearLayout.HORIZONTAL);
        komposer.setGravity(Gravity.CENTER_VERTICAL);
        komposer.setBackgroundColor(PANEL);
        komposer.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout tombolKlip = new LinearLayout(this);
        tombolKlip.setGravity(Gravity.CENTER);
        tombolKlip.setBackground(round(GRAY_BG, 999, 0));
        LinearLayout.LayoutParams aklp = new LinearLayout.LayoutParams(dp(40), dp(40));
        aklp.rightMargin = dp(8);
        tombolKlip.setLayoutParams(aklp);
        ImageView klip = new ImageView(this);
        klip.setImageResource(R.drawable.ic_paket_klip);
        klip.setColorFilter(INK2);
        klip.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(20)));
        tombolKlip.addView(klip);
        tombolKlip.setOnClickListener(v -> {
            Ui.haptic(v);
            alihPanelLampiran();
        });
        komposer.addView(tombolKlip);
        tulis = new EditText(this);
        tulis.setHint(grup ? "Tulis pengumuman ke grup..." : "Tulis pesan...");
        tulis.setHintTextColor(INK3);
        tulis.setTextColor(INK);
        tulis.setTextSize(14f);
        tulis.setTypeface(Fonts.regular(this));
        tulis.setBackground(round(GRAY_BG, 22, 0));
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
        if (!grup) {
            bilahTidur = bangunBilahTidur();
            bilahTidur.setVisibility(View.GONE);
            shell.addView(bilahTidur);
        }
        setContentView(shell);
        segarBisu();
        if (convId == 0) {
            kolom.addView(catatan("Tulis pesan pertama untuk " + nama + "."));
        }
    }


    // ================= Tahap 3: header identitas =================

    /** Jodoh nama opsi C: tepat satu profil lokal bernama sama. */
    private void petakanLokal() {
        profilLokal = null;
        if (grup) return;
        try {
            ProfileStore.Profile ketemu = null;
            int jumlah = 0;
            for (ProfileStore.Profile p : ProfileStore.load(this)) {
                if (p.name != null && p.name.equals(nama)) { ketemu = p; jumlah++; }
            }
            if (jumlah == 1) profilLokal = ketemu;
        } catch (Exception ignored) {}
    }

    private View bangunBlokIdentitas() {
        LinearLayout blok = new LinearLayout(this);
        blok.setOrientation(LinearLayout.HORIZONTAL);
        blok.setGravity(Gravity.CENTER_VERTICAL);
        blok.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ubinKepala = new FrameLayout(this);
        ubinKepala.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        blok.addView(ubinKepala);
        LinearLayout teks = new LinearLayout(this);
        teks.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(10);
        teks.setLayoutParams(tlp);
        namaTv = tv(nama, 15.5f, INK, Fonts.semibold(this));
        namaTv.setMaxLines(1);
        namaTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        teks.addView(namaTv);
        statusTv = tv("", 12, INK2, Fonts.regular(this));
        statusTv.setMaxLines(1);
        statusTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        teks.addView(statusTv);
        blok.addView(teks);
        if (profilLokal != null) {
            ImageView cev = new ImageView(this);
            cev.setImageResource(R.drawable.ic_paket_chevron);
            cev.setColorFilter(INK3);
            cev.setRotation(90);
            cev.setLayoutParams(new LinearLayout.LayoutParams(dp(12), dp(12)));
            blok.addView(cev);
            blok.setOnClickListener(v -> { Ui.haptic(v); bukaSheet(); });
        }
        segarKepala();
        return blok;
    }

    /** Ubin identitas: foto muatan Bridge; tanpa foto Bridge, foto
     *  profil lokal tertaut (profile_photos); selain itu ubin
     *  inisial tinta lembut warna AURA nama (bahasa avatarDir). */
    private void isiUbin(FrameLayout wadah, int ukuranDp, int radiusDp) {
        wadah.removeAllViews();
        android.graphics.Bitmap foto = fotoMap.get(lawan);
        if (foto == null && profilLokal != null && !profilLokal.photo.isEmpty()) {
            java.io.File f = new java.io.File(
                    new java.io.File(getFilesDir(), "profile_photos"), profilLokal.photo);
            if (f.exists()) foto = android.graphics.BitmapFactory.decodeFile(f.getPath());
        }
        if (foto != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(foto);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            final int r = radiusDp;
            iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(r));
                }
            });
            iv.setClipToOutline(true);
            wadah.addView(iv, new FrameLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        } else {
            int warna = ProfileStore.AURA[Math.abs(nama.hashCode()) % ProfileStore.AURA.length];
            TextView av = new TextView(this);
            av.setText(nama.trim().isEmpty() ? "?" : nama.trim().substring(0, 1).toUpperCase());
            av.setTextColor(warna);
            av.setTextSize(ukuranDp * 0.36f);
            av.setTypeface(Fonts.bodySemibold(this));
            av.setGravity(Gravity.CENTER);
            GradientDrawable latar = new GradientDrawable();
            latar.setColor(Color.argb(28, Color.red(warna), Color.green(warna), Color.blue(warna)));
            latar.setCornerRadius(dp(radiusDp));
            av.setBackground(latar);
            wadah.addView(av, new FrameLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        }
    }

    private String teksStatusKepala() {
        if (cerminTidur) return "Tidur";
        if ("aktif".equals(lawanStatus) || "dibuka".equals(lawanStatus)) return "Aktif";
        if ("tidur".equals(lawanStatus)) return "Tidur";
        if ("belum".equals(lawanStatus)) return "Belum dibuka";
        return "";
    }

    private void segarKepala() {
        if (grup || ubinKepala == null) return;
        isiUbin(ubinKepala, 40, 12);
        if (titikStatus != null && titikStatus.getParent() != null) {
            ((ViewGroup) titikStatus.getParent()).removeView(titikStatus);
        }
        titikStatus = new View(this);
        GradientDrawable titik = new GradientDrawable();
        titik.setShape(GradientDrawable.OVAL);
        boolean bangun = !cerminTidur
                && ("aktif".equals(lawanStatus) || "dibuka".equals(lawanStatus));
        titik.setColor(bangun ? palet.green : INK3);
        titik.setStroke(dp(2), PANEL);
        titikStatus.setBackground(titik);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(10), dp(10));
        dlp.gravity = Gravity.BOTTOM | Gravity.RIGHT;
        titikStatus.setLayoutParams(dlp);
        ubinKepala.addView(titikStatus);
        if (namaTv != null) namaTv.setText(nama);
        if (statusTv != null) statusTv.setText(teksStatusKepala());
    }

    private LinearLayout bangunBilahTidur() {
        LinearLayout bilah = new LinearLayout(this);
        bilah.setOrientation(LinearLayout.HORIZONTAL);
        bilah.setGravity(Gravity.CENTER);
        bilah.setBackgroundColor(PANEL);
        bilah.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout pil = new LinearLayout(this);
        pil.setOrientation(LinearLayout.HORIZONTAL);
        pil.setGravity(Gravity.CENTER);
        pil.setBackground(round(GRAY_BG, 999, 0));
        pil.setPadding(dp(16), dp(12), dp(16), dp(12));
        pil.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ImageView daya = new ImageView(this);
        daya.setImageResource(R.drawable.ic_paket_daya);
        daya.setColorFilter(INK2);
        daya.setLayoutParams(new LinearLayout.LayoutParams(dp(18), dp(18)));
        pil.addView(daya);
        TextView t = tv("  Profil ini sedang tidur", 13, INK2, Fonts.regular(this));
        pil.addView(t);
        bilah.addView(pil);
        return bilah;
    }

    /** Cermin tidur lokal tertaut (butir 5 arah VD): ruang tidak
     *  ditutup paksa; komposer menjadi bilah tidur, garis sistem
     *  ditambahkan sekali, dan ruang pulih sendiri saat profil
     *  dibangunkan dari tempat lain. */
    private void cerminkanTidur(boolean tidur) {
        cerminTidur = tidur;
        if (komposer != null) komposer.setVisibility(tidur ? View.GONE : View.VISIBLE);
        if (bilahTidur != null) bilahTidur.setVisibility(tidur ? View.VISIBLE : View.GONE);
        if (panelLampiran != null && tidur) panelLampiran.setVisibility(View.GONE);
        if (tidur && !garisTidurSudah && kolom != null) {
            garisTidurSudah = true;
            String jam = new java.text.SimpleDateFormat("HH:mm",
                    java.util.Locale.getDefault()).format(new java.util.Date());
            TextView garis = tv(nama + " ditidurkan · " + jam, 12, INK3, Fonts.regular(this));
            garis.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.topMargin = dp(8);
            glp.bottomMargin = dp(8);
            garis.setLayoutParams(glp);
            kolom.addView(garis);
            if (gulir != null) gulir.post(() -> gulir.fullScroll(View.FOCUS_DOWN));
        }
        segarKepala();
    }

    // ================= Tahap 4: sheet kontrol =================

    private interface UbahProfilLokal { void ubah(ProfileStore.Profile p); }

    /** Replika setia MainActivity.simpanProfil (tahap 4 mengizinkan
     *  replika dengan risiko divergensi dicatat): pola yang sama,
     *  muat semua, ubah yang id-nya sama, simpan. */
    private void simpanProfilLokal(ProfileStore.Profile target, UbahProfilLokal u) {
        java.util.List<ProfileStore.Profile> all = ProfileStore.load(this);
        for (ProfileStore.Profile x : all) {
            if (x.id.equals(target.id)) u.ubah(x);
        }
        u.ubah(target);
        ProfileStore.save(this, all);
    }

    private void bukaSheet() {
        if (profilLokal == null) return;
        sheetDlg = new android.app.Dialog(this);
        LinearLayout kartu = new LinearLayout(this);
        kartu.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable latar = new GradientDrawable();
        latar.setColor(palet.sheetBg);
        latar.setCornerRadii(new float[]{dp(32), dp(32), dp(32), dp(32), 0, 0, 0, 0});
        kartu.setBackground(latar);
        kartu.setPadding(dp(20), dp(10), dp(20), dp(24));
        LinearLayout pegangan = new LinearLayout(this);
        pegangan.setGravity(Gravity.CENTER);
        View peg = new View(this);
        GradientDrawable pegLatar = new GradientDrawable();
        pegLatar.setColor(INK3);
        pegLatar.setCornerRadius(dp(3));
        peg.setBackground(pegLatar);
        peg.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(5)));
        pegangan.addView(peg);
        pegangan.setPadding(0, dp(2), 0, dp(12));
        kartu.addView(pegangan);
        sheetIsi = new LinearLayout(this);
        sheetIsi.setOrientation(LinearLayout.VERTICAL);
        kartu.addView(sheetIsi);
        sheetDlg.setContentView(kartu);
        if (sheetDlg.getWindow() != null) {
            sheetDlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            sheetDlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sheetDlg.getWindow().setGravity(Gravity.BOTTOM);
            sheetDlg.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        sheetKeUtama();
        sheetDlg.show();
    }

    private void sheetGantiIsi(LinearLayout isiBaru) {
        sheetIsi.removeAllViews();
        sheetIsi.addView(isiBaru);
        if (Ui.motionOk(this)) {
            sheetIsi.setAlpha(0.4f);
            sheetIsi.animate().alpha(1f).setDuration(160).setInterpolator(Ui.EASE).start();
        }
    }

    private LinearLayout kepalaSheet(int ukuranUbin) {
        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout ubin = new FrameLayout(this);
        ubin.setLayoutParams(new LinearLayout.LayoutParams(dp(ukuranUbin), dp(ukuranUbin)));
        kepala.addView(ubin);
        isiUbin(ubin, ukuranUbin, 16);
        LinearLayout teks = new LinearLayout(this);
        teks.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        teks.setLayoutParams(tlp);
        TextView nm = tv(nama, 16, INK, Fonts.semibold(this));
        nm.setMaxLines(1);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        teks.addView(nm);
        TextView st = tv(teksStatusKepala(), 12, INK2, Fonts.regular(this));
        teks.addView(st);
        kepala.addView(teks);
        boolean tidurLokal = profilLokal != null
                && HubState.isSleeping(this, profilLokal.slot);
        TextView chip = tv(tidurLokal ? "Tidur" : "Aktif", 11,
                tidurLokal ? INK3 : palet.green, Fonts.semibold(this));
        GradientDrawable chipLatar = new GradientDrawable();
        chipLatar.setColor(tidurLokal ? GRAY_BG : palet.greenBg);
        chipLatar.setCornerRadius(dp(999));
        chip.setBackground(chipLatar);
        chip.setPadding(dp(10), dp(4), dp(10), dp(4));
        kepala.addView(chip);
        return kepala;
    }

    private View barisAksiSheet(int ikon, String label, boolean merah, boolean pasif,
                                 View.OnClickListener aksi) {
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        baris.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
        blp.topMargin = dp(8);
        baris.setLayoutParams(blp);
        FrameLayout ubin = new FrameLayout(this);
        ubin.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        GradientDrawable ubinLatar = new GradientDrawable();
        ubinLatar.setColor(merah ? palet.redBg : palet.sheetUbin);
        ubinLatar.setCornerRadius(dp(12));
        ubin.setBackground(ubinLatar);
        ImageView iv = new ImageView(this);
        iv.setImageResource(ikon);
        iv.setColorFilter(merah ? palet.red : INK2);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(20), dp(20));
        ilp.gravity = Gravity.CENTER;
        iv.setLayoutParams(ilp);
        ubin.addView(iv);
        baris.addView(ubin);
        TextView lb = tv(label, 14.5f, merah ? palet.red : INK, Fonts.bodySemibold(this));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.leftMargin = dp(12);
        lb.setLayoutParams(llp);
        baris.addView(lb);
        if (!pasif) {
            ImageView cev = new ImageView(this);
            cev.setImageResource(R.drawable.ic_paket_chevron);
            cev.setColorFilter(INK3);
            cev.setLayoutParams(new LinearLayout.LayoutParams(dp(14), dp(14)));
            baris.addView(cev);
            baris.setOnClickListener(aksi);
        }
        return baris;
    }

    private void sheetKeUtama() {
        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.addView(kepalaSheet(56));
        isi.addView(barisAksiSheet(R.drawable.ic_nav_profil, "Ganti nama", false, false,
                v -> sheetKeGantiNama()));
        isi.addView(barisAksiSheet(R.drawable.ic_paket_kamera, "Ganti foto", false, false,
                v -> sheetKeGantiFoto()));
        boolean tidurLokal = HubState.isSleeping(this, profilLokal.slot);
        if (tidurLokal) {
            isi.addView(barisAksiSheet(R.drawable.ic_paket_daya, "Sedang tidur", false, true, null));
        } else {
            isi.addView(barisAksiSheet(R.drawable.ic_paket_daya, "Tidurkan profil", true, false,
                    v -> sheetKeKonfirmasiTidur()));
        }
        sheetGantiIsi(isi);
    }

    private TextView tombolSheet(String label, boolean isiAksen, boolean merahIsi) {
        TextView b = tv(label, 14, Color.WHITE, Fonts.semibold(this));
        b.setGravity(Gravity.CENTER);
        int warna = merahIsi ? palet.red : NavBar.AKSEN;
        b.setBackground(Ui.press(warna, warna, dp(12), 0));
        b.setPadding(dp(18), dp(12), dp(18), dp(12));
        return b;
    }

    private TextView tombolGhostSheet(String label) {
        TextView b = tv(label, 14, INK2, Fonts.semibold(this));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(18), dp(12), dp(18), dp(12));
        return b;
    }

    private void sheetKeGantiNama() {
        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.addView(kepalaSheet(40));
        final EditText kolomNama = new EditText(this);
        kolomNama.setText(nama);
        kolomNama.setSelection(nama.length());
        kolomNama.setSingleLine(true);
        kolomNama.setTextColor(INK);
        kolomNama.setTextSize(15);
        kolomNama.setTypeface(Fonts.regular(this));
        kolomNama.setBackground(round(GRAY_BG, 14, 0));
        kolomNama.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.topMargin = dp(16);
        kolomNama.setLayoutParams(klp);
        isi.addView(kolomNama);
        final TextView galat = tv("", 12, palet.red, null);
        galat.setVisibility(View.GONE);
        isi.addView(galat);
        LinearLayout tombol = new LinearLayout(this);
        tombol.setOrientation(LinearLayout.HORIZONTAL);
        tombol.setGravity(Gravity.RIGHT);
        LinearLayout.LayoutParams tblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tblp.topMargin = dp(14);
        tombol.setLayoutParams(tblp);
        TextView batal = tombolGhostSheet("Batal");
        batal.setOnClickListener(v -> sheetKeUtama());
        tombol.addView(batal);
        final TextView simpan = tombolSheet("Simpan", true, false);
        tombol.addView(simpan);
        isi.addView(tombol);
        final Runnable segarSimpan = () -> {
            String baru = kolomNama.getText().toString().trim();
            boolean aktif = !baru.isEmpty() && !baru.equals(nama);
            simpan.setEnabled(aktif);
            simpan.setAlpha(aktif ? 1f : 0.45f);
        };
        kolomNama.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { segarSimpan.run(); }
            public void afterTextChanged(android.text.Editable s) {}
        });
        segarSimpan.run();
        simpan.setOnClickListener(v -> {
            String baru = kolomNama.getText().toString().trim();
            if (baru.isEmpty() || baru.equals(nama)) return;
            try {
                simpanProfilLokal(profilLokal, x -> x.name = baru);
                nama = baru;
                if (namaTv != null) namaTv.setText(baru);
                sheetKeUtama();
            } catch (Exception e) {
                galat.setText("Gagal menyimpan nama: " + e.getClass().getSimpleName());
                galat.setVisibility(View.VISIBLE);
            }
        });
        sheetGantiIsi(isi);
        kolomNama.requestFocus();
    }

    private void sheetKeGantiFoto() {
        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.addView(kepalaSheet(40));
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(16);
        baris.setLayoutParams(blp);
        View galeri = ubinSumber(R.drawable.ic_paket_galeri, "Galeri", v -> {
            android.content.Intent it = new android.content.Intent(
                    android.content.Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            it.setType("image/*");
            try { startActivityForResult(it, 8103); }
            catch (Exception e) {
                android.widget.Toast.makeText(this, "Pemilih berkas tidak tersedia",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        baris.addView(galeri);
        View kamera = ubinSumber(R.drawable.ic_paket_kamera, "Kamera", v -> {
            kameraUntukProfil = true;
            bukaKamera();
        });
        baris.addView(kamera);
        isi.addView(baris);
        if (profilLokal != null && !profilLokal.photo.isEmpty()) {
            TextView hapus = tv("Hapus foto", 13, INK2, Fonts.semibold(this));
            hapus.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hlp.topMargin = dp(14);
            hapus.setLayoutParams(hlp);
            hapus.setOnClickListener(v -> {
                try {
                    simpanProfilLokal(profilLokal, x -> x.photo = "");
                    segarKepala();
                    sheetKeUtama();
                } catch (Exception ignored) {}
            });
            isi.addView(hapus);
        }
        TextView batal = tombolGhostSheet("Batal");
        batal.setGravity(Gravity.CENTER);
        batal.setOnClickListener(v -> sheetKeUtama());
        isi.addView(batal);
        sheetGantiIsi(isi);
    }

    private void sheetKeKonfirmasiTidur() {
        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout ubin = new FrameLayout(this);
        ubin.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        GradientDrawable ubinLatar = new GradientDrawable();
        ubinLatar.setColor(palet.redBg);
        ubinLatar.setCornerRadius(dp(16));
        ubin.setBackground(ubinLatar);
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_paket_daya);
        iv.setColorFilter(palet.red);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(26), dp(26));
        ilp.gravity = Gravity.CENTER;
        iv.setLayoutParams(ilp);
        ubin.addView(iv);
        isi.addView(ubin);
        TextView judul = tv("Tidurkan " + nama + "?", 15.5f, INK, Fonts.semibold(this));
        judul.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams jlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        jlp.topMargin = dp(14);
        judul.setLayoutParams(jlp);
        isi.addView(judul);
        TextView penjelasan = tv("Profil " + nama + " di HP ini akan tidur. Ruang ini "
                + "mengikuti keadaan profil itu dan tidak bisa dipakai berkirim pesan "
                + "sampai " + nama + " dibangunkan dari daftar profil atau Hub.",
                12.5f, INK2, Fonts.regular(this));
        penjelasan.setGravity(Gravity.CENTER);
        penjelasan.setLineSpacing(0, 1.35f);
        LinearLayout.LayoutParams plp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp2.topMargin = dp(8);
        penjelasan.setLayoutParams(plp2);
        isi.addView(penjelasan);
        LinearLayout tombol = new LinearLayout(this);
        tombol.setOrientation(LinearLayout.HORIZONTAL);
        tombol.setGravity(Gravity.RIGHT);
        LinearLayout.LayoutParams tblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tblp.topMargin = dp(16);
        tombol.setLayoutParams(tblp);
        TextView batal = tombolGhostSheet("Batal");
        batal.setOnClickListener(v -> sheetKeUtama());
        tombol.addView(batal);
        TextView tidurkan = tombolSheet("Tidurkan", false, true);
        tidurkan.setOnClickListener(v -> {
            HubState.requestSleep(this, profilLokal.slot);
            sheetKeBerhasil();
        });
        tombol.addView(tidurkan);
        isi.addView(tombol);
        sheetGantiIsi(isi);
    }

    private void sheetKeBerhasil() {
        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.setGravity(Gravity.CENTER_HORIZONTAL);
        isi.setPadding(0, dp(18), 0, dp(18));
        FrameLayout medali = new FrameLayout(this);
        medali.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        GradientDrawable medaliLatar = new GradientDrawable();
        medaliLatar.setShape(GradientDrawable.OVAL);
        medaliLatar.setColor(palet.greenBg);
        medali.setBackground(medaliLatar);
        ImageView centang = new ImageView(this);
        centang.setImageResource(R.drawable.ic_paket_centang);
        centang.setColorFilter(palet.green);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(28), dp(28));
        clp.gravity = Gravity.CENTER;
        centang.setLayoutParams(clp);
        medali.addView(centang);
        isi.addView(medali);
        TextView t = tv(nama + " tidur", 15, INK, Fonts.semibold(this));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(12);
        t.setLayoutParams(tlp);
        isi.addView(t);
        sheetGantiIsi(isi);
        handler.postDelayed(() -> {
            if (sheetDlg != null && sheetDlg.isShowing()) sheetDlg.dismiss();
            cerminkanTidur(true);
        }, 900);
    }

    /** Pipa foto profil 512px yang sama dengan MainActivity:
     *  perskalaan, simpan ke profile_photos, catat lewat
     *  simpanProfilLokal. */
    private void simpanFotoProfil(android.graphics.Bitmap bmp) throws Exception {
        int maks = Math.max(bmp.getWidth(), bmp.getHeight());
        if (maks > 512) {
            float skala = 512f / maks;
            bmp = android.graphics.Bitmap.createScaledBitmap(bmp,
                    Math.max(1, (int) (bmp.getWidth() * skala)),
                    Math.max(1, (int) (bmp.getHeight() * skala)), true);
        }
        java.io.File dir = new java.io.File(getFilesDir(), "profile_photos");
        if (!dir.exists()) dir.mkdirs();
        String namaBerkas = "foto-" + Math.abs(profilLokal.id.hashCode()) + ".jpg";
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(
                new java.io.File(dir, namaBerkas))) {
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out);
        }
        final String nm = namaBerkas;
        simpanProfilLokal(profilLokal, x -> x.photo = nm);
        segarKepala();
        if (sheetDlg != null && sheetDlg.isShowing()) sheetKeUtama();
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
            if (pr != null) {
                fotoMap = petaFoto(pr.optJSONArray("profil"));
                JSONArray pa = pr.optJSONArray("profil");
                if (pa != null) {
                    for (int i = 0; i < pa.length(); i++) {
                        JSONObject p = pa.optJSONObject(i);
                        if (p != null && lawan.equals(p.optString("id"))) {
                            lawanStatus = p.optString("status", "");
                        }
                    }
                }
            }
            handler.post(() -> segarKepala());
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
                if (e != null) kolom.addView(gelembung(e, i >= Math.max(sebelum, 0), i));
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
        gelembungTitik.setBackground(round(KARTU, 16, GARIS));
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

    private View gelembung(JSONObject e, boolean animasiMasuk, int indeks) {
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
        // Paket poles: the message this session sent with files
        // carries their mini cards inside its bubble, above the
        // text (the files themselves went to the Hub through
        // /v1/hp/berkas at send time).
        boolean adaKartu = dariMaster && indeks == indeksLampiran
                && !lampiranTerkirim.isEmpty();
        if (adaKartu) {
            LinearLayout balon = new LinearLayout(this);
            balon.setOrientation(LinearLayout.VERTICAL);
            balon.setBackground(round(NavBar.AKSEN, 16, 0));
            balon.setPadding(dp(10), dp(8), dp(10), dp(9));
            LinearLayout.LayoutParams glp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp2.topMargin = dp(2);
            balon.setLayoutParams(glp2);
            for (String namaF : lampiranTerkirim) {
                balon.addView(kartuMiniBerkas(namaF));
            }
            TextView b2 = tv(teks, 14f, Color.WHITE, Fonts.body(this));
            b2.setLineSpacing(0, 1.35f);
            LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp2.topMargin = dp(6);
            b2.setLayoutParams(tlp2);
            balon.addView(b2);
            bungkus.addView(balon);
            if (animasiMasuk && Ui.motionOk(this)) {
                bungkus.setAlpha(0f);
                bungkus.setTranslationY(dp(10));
                bungkus.animate().alpha(1f).translationY(0f).setDuration(300)
                        .setInterpolator(Ui.EASE).start();
            }
            return bungkus;
        }
        TextView b = tv(teks, 14f, dariMaster ? Color.WHITE : INK, Fonts.regular(this));
        b.setLineSpacing(0, 1.35f);
        b.setBackground(round(dariMaster ? NavBar.AKSEN
                : (KARTU), 16,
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

    // ---------- Paket poles: attach files ----------

    private View kartuMiniBerkas(String namaF) {
        LinearLayout mini = new LinearLayout(this);
        mini.setOrientation(LinearLayout.HORIZONTAL);
        mini.setGravity(Gravity.CENTER_VERTICAL);
        mini.setBackground(round(0x33FFFFFF, 10, 0));
        mini.setPadding(dp(8), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(4);
        mini.setLayoutParams(mlp);
        ImageView ic = new ImageView(this);
        ic.setImageResource(ikonUntukNama(namaF));
        ic.setColorFilter(Color.WHITE);
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(15), dp(15)));
        mini.addView(ic);
        TextView nm = tv(namaF, 12f, Color.WHITE, Fonts.body(this));
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = dp(7);
        nm.setLayoutParams(nlp);
        mini.addView(nm);
        return mini;
    }

    private int ikonUntukNama(String namaF) {
        String n = namaF.toLowerCase();
        if (n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg")
                || n.endsWith(".webp") || n.endsWith(".gif")) return R.drawable.ic_paket_galeri;
        if (n.endsWith(".mp4") || n.endsWith(".mov") || n.endsWith(".webm")
                || n.endsWith(".mkv")) return R.drawable.ic_paket_video;
        return R.drawable.ic_paket_berkas;
    }

    private int ikonUntukMime(String mime) {
        if (mime == null) return R.drawable.ic_paket_berkas;
        if (mime.startsWith("image/")) return R.drawable.ic_paket_galeri;
        if (mime.startsWith("video/")) return R.drawable.ic_paket_video;
        return R.drawable.ic_paket_berkas;
    }

    private int warnaUntukMime(String mime) {
        if (mime != null && mime.startsWith("image/")) return 0xFF3E9B6B;
        if (mime != null && mime.startsWith("video/")) return 0xFF7A6FD0;
        if (mime != null && (mime.contains("pdf") || mime.contains("word")
                || mime.contains("document"))) return 0xFFC4553B;
        return Ui.AKSEN_ISI;
    }

    private LinearLayout bangunPanelLampiran() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(PANEL);
        panel.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView judul = tv("Lampirkan", 15f, INK, Fonts.display(this));
        panel.addView(judul);
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(10);
        baris.setLayoutParams(blp);
        baris.addView(ubinSumber(R.drawable.ic_paket_galeri, "Galeri", v -> pilihBerkas("image/*")));
        baris.addView(ubinSumber(R.drawable.ic_paket_berkas, "Berkas", v -> pilihBerkas("*/*")));
        baris.addView(ubinSumber(R.drawable.ic_paket_kamera, "Kamera", v -> bukaKamera()));
        panel.addView(baris);
        return panel;
    }

    private View ubinSumber(int ikon, String label, View.OnClickListener aksi) {
        LinearLayout ubin = new LinearLayout(this);
        ubin.setOrientation(LinearLayout.VERTICAL);
        ubin.setGravity(Gravity.CENTER);
        ubin.setBackground(round(GRAY_BG, 24, 0));
        ubin.setPadding(dp(10), dp(12), dp(10), dp(10));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ulp.leftMargin = dp(4);
        ulp.rightMargin = dp(4);
        ubin.setLayoutParams(ulp);
        ImageView ic = new ImageView(this);
        ic.setImageResource(ikon);
        ic.setColorFilter(INK);
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
        ubin.addView(ic);
        TextView lb = tv(label, 12f, INK2, Fonts.bodySemibold(this));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(6);
        lb.setLayoutParams(llp);
        ubin.addView(lb);
        ubin.setOnClickListener(v -> {
            Ui.haptic(v);
            tutupPanelLampiran();
            aksi.onClick(v);
        });
        return ubin;
    }

    private void alihPanelLampiran() {
        if (panelLampiran.getVisibility() == View.VISIBLE) {
            tutupPanelLampiran();
            return;
        }
        panelLampiran.setVisibility(View.VISIBLE);
        if (Ui.motionOk(this)) {
            panelLampiran.setAlpha(0f);
            panelLampiran.setTranslationY(dp(12));
            panelLampiran.animate().alpha(1f).translationY(0f)
                    .setDuration(280).setInterpolator(Ui.EASE).start();
        }
    }

    private void tutupPanelLampiran() {
        if (panelLampiran.getVisibility() != View.VISIBLE) return;
        if (Ui.motionOk(this)) {
            panelLampiran.animate().alpha(0f).translationY(dp(12))
                    .setDuration(220).setInterpolator(Ui.EASE)
                    .withEndAction(() -> {
                        panelLampiran.setVisibility(View.GONE);
                        panelLampiran.setAlpha(1f);
                        panelLampiran.setTranslationY(0f);
                    }).start();
        } else {
            panelLampiran.setVisibility(View.GONE);
        }
    }

    private void pilihBerkas(String tipe) {
        android.content.Intent it = new android.content.Intent(
                android.content.Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        it.setType(tipe);
        it.putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(it, 8101);
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "Pemilih berkas tidak tersedia",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void bukaKamera() {
        android.content.Intent it = new android.content.Intent(
                android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
        kameraUri = null;
        // Perbaikan cacat kamera (paket poles 1.3 tahap 6): penangan
        // intent diperiksa SEBELUM membuka; kegagalan MediaStore
        // jatuh ke tangkapan thumbnail (jalur hasil 8102 tanpa uri);
        // pengecualian asli dicatat ke log, tidak ditelan.
        if (it.resolveActivity(getPackageManager()) == null) {
            android.util.Log.e("OsvynKamera",
                    "tidak ada penangan ACTION_IMAGE_CAPTURE di perangkat ini");
            android.widget.Toast.makeText(this, "Kamera tidak tersedia di perangkat ini",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            try {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,
                        "foto-" + System.currentTimeMillis() + ".jpg");
                cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                cv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_PICTURES + "/Osvyn");
                cv.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);
                kameraUri = getContentResolver().insert(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (kameraUri != null) {
                    it.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, kameraUri);
                } else {
                    android.util.Log.w("OsvynKamera",
                            "MediaStore insert mengembalikan null; jatuh ke thumbnail");
                }
            } catch (Exception e) {
                android.util.Log.w("OsvynKamera", "MediaStore gagal ("
                        + e.getClass().getName() + "): " + e.getMessage()
                        + "; jatuh ke thumbnail");
                kameraUri = null;
            }
        }
        try {
            startActivityForResult(it, 8102);
        } catch (Exception e) {
            android.util.Log.e("OsvynKamera", "buka kamera gagal ("
                    + e.getClass().getName() + "): " + e.getMessage());
            android.widget.Toast.makeText(this, "Kamera tidak tersedia",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) {
            if (requestCode == 8102 && kameraUri != null) {
                try { getContentResolver().delete(kameraUri, null, null); } catch (Exception ignored) {}
                kameraUri = null;
            }
            kameraUntukProfil = false;
            return;
        }
        if (requestCode == 8103 && data != null && data.getData() != null) {
            // Foto profil dari galeri (sheet tahap 4, kode 8103
            // terpisah dari 8101 galeri lampiran).
            try {
                android.graphics.Bitmap bmp;
                try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
                    bmp = android.graphics.BitmapFactory.decodeStream(in);
                }
                if (bmp == null) throw new Exception("gambar tidak terbaca");
                simpanFotoProfil(bmp);
            } catch (Exception e) {
                android.widget.Toast.makeText(this, "Foto gagal dipasang",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (requestCode == 8102 && kameraUntukProfil) {
            // Jalur kamera yang sama dengan panel Lampirkan
            // (bukaKamera), dialihkan ke foto profil oleh sheet.
            kameraUntukProfil = false;
            if (kameraUri != null) {
                try {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(kameraUri, cv, null, null);
                    android.graphics.Bitmap bmp;
                    try (java.io.InputStream in = getContentResolver().openInputStream(kameraUri)) {
                        bmp = android.graphics.BitmapFactory.decodeStream(in);
                    }
                    kameraUri = null;
                    if (bmp == null) throw new Exception("gambar tidak terbaca");
                    simpanFotoProfil(bmp);
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Foto gagal dipasang",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            } else if (data != null && data.getExtras() != null
                    && data.getExtras().get("data") instanceof android.graphics.Bitmap) {
                try {
                    simpanFotoProfil((android.graphics.Bitmap) data.getExtras().get("data"));
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Foto gagal dipasang",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }
        if (requestCode == 8101 && data != null) {
            java.util.List<android.net.Uri> uris = new java.util.ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    uris.add(data.getClipData().getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            int awal = lampiran.size();
            for (android.net.Uri u : uris) {
                try {
                    getContentResolver().takePersistableUriPermission(u,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}
                lampiran.add(bacaMeta(u));
            }
            gambarTray(awal);
        } else if (requestCode == 8102) {
            if (kameraUri != null) {
                try {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(kameraUri, cv, null, null);
                } catch (Exception ignored) {}
                int awal = lampiran.size();
                lampiran.add(bacaMeta(kameraUri));
                kameraUri = null;
                gambarTray(awal);
            } else if (data != null && data.getExtras() != null
                    && data.getExtras().get("data") instanceof android.graphics.Bitmap) {
                android.graphics.Bitmap bmp = (android.graphics.Bitmap) data.getExtras().get("data");
                try {
                    java.io.File f = new java.io.File(getCacheDir(),
                            "foto-" + System.currentTimeMillis() + ".jpg");
                    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out);
                    out.close();
                    Lampiran l = new Lampiran();
                    l.uri = android.net.Uri.fromFile(f);
                    l.nama = f.getName();
                    l.mime = "image/jpeg";
                    l.ukuran = f.length();
                    int awal = lampiran.size();
                    lampiran.add(l);
                    gambarTray(awal);
                } catch (Exception ignored) {}
            }
        }
    }

    private Lampiran bacaMeta(android.net.Uri u) {
        Lampiran l = new Lampiran();
        l.uri = u;
        l.nama = "berkas";
        l.mime = getContentResolver().getType(u);
        l.ukuran = -1;
        android.database.Cursor c = null;
        try {
            c = getContentResolver().query(u, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int ni = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                int si = c.getColumnIndex(android.provider.OpenableColumns.SIZE);
                if (ni >= 0 && !c.isNull(ni)) l.nama = c.getString(ni);
                if (si >= 0 && !c.isNull(si)) l.ukuran = c.getLong(si);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return l;
    }

    private void gambarTray(int indeksMasukDari) {
        trayBox.removeAllViews();
        if (lampiran.isEmpty()) {
            trayBox.setVisibility(View.GONE);
            return;
        }
        trayBox.setVisibility(View.VISIBLE);
        for (int i = 0; i < lampiran.size(); i += 2) {
            LinearLayout baris = new LinearLayout(this);
            baris.setOrientation(LinearLayout.HORIZONTAL);
            baris.addView(kartuBerkas(lampiran.get(i), i));
            if (i + 1 < lampiran.size()) {
                baris.addView(kartuBerkas(lampiran.get(i + 1), i + 1));
            } else {
                View kosong = new View(this);
                kosong.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                baris.addView(kosong);
            }
            trayBox.addView(baris);
        }
        if (Ui.motionOk(this)) {
            int urutan = 0;
            for (int i = 0; i < trayBox.getChildCount(); i++) {
                LinearLayout baris = (LinearLayout) trayBox.getChildAt(i);
                for (int j = 0; j < baris.getChildCount(); j++) {
                    View kartu = baris.getChildAt(j);
                    int indeksGlobal = i * 2 + j;
                    if (indeksGlobal >= indeksMasukDari && kartu instanceof LinearLayout) {
                        kartu.setAlpha(0f);
                        kartu.setTranslationY(dp(8));
                        kartu.animate().alpha(1f).translationY(0f)
                                .setDuration(240).setInterpolator(Ui.EASE)
                                .setStartDelay(Math.min(urutan * 250L, 1000L)).start();
                        urutan++;
                    }
                }
            }
        }
    }

    private View kartuBerkas(Lampiran l, int indeks) {
        LinearLayout kartu = new LinearLayout(this);
        kartu.setOrientation(LinearLayout.HORIZONTAL);
        kartu.setGravity(Gravity.CENTER_VERTICAL);
        kartu.setBackground(round(KARTU_LEMBUT, 16, 0));
        kartu.setPadding(dp(8), dp(8), dp(4), dp(8));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        klp.leftMargin = dp(3);
        klp.rightMargin = dp(3);
        klp.topMargin = dp(3);
        klp.bottomMargin = dp(3);
        kartu.setLayoutParams(klp);
        int warna = warnaUntukMime(l.mime);
        FrameLayout ubin = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable ug = new android.graphics.drawable.GradientDrawable();
        ug.setColor((warna & 0x00FFFFFF) | 0x24000000);
        ug.setCornerRadius(dp(11));
        ubin.setBackground(ug);
        ubin.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        ImageView ic = new ImageView(this);
        ic.setImageResource(ikonUntukMime(l.mime));
        ic.setColorFilter(warna);
        FrameLayout.LayoutParams iclp = new FrameLayout.LayoutParams(dp(19), dp(19));
        iclp.gravity = Gravity.CENTER;
        ic.setLayoutParams(iclp);
        ubin.addView(ic);
        kartu.addView(ubin);
        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ilp.leftMargin = dp(9);
        ident.setLayoutParams(ilp);
        TextView nm = tv(l.nama, 12.5f, INK, Fonts.bodySemibold(this));
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ident.addView(nm);
        String meta = (l.mime == null ? "berkas" : l.mime);
        if (l.ukuran >= 0) meta += " · " + formatUkuran(l.ukuran);
        TextView mt = tv(meta, 10.5f, INK3, Fonts.mono(this));
        mt.setSingleLine(true);
        mt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ident.addView(mt);
        kartu.addView(ident);
        ImageView x = new ImageView(this);
        x.setImageResource(R.drawable.ic_x);
        x.setColorFilter(INK3);
        x.setPadding(dp(7), dp(7), dp(7), dp(7));
        x.setLayoutParams(new LinearLayout.LayoutParams(dp(30), dp(30)));
        x.setOnClickListener(v -> {
            Ui.haptic(v);
            cabutBerkas(indeks);
        });
        kartu.addView(x);
        return kartu;
    }

    private String formatUkuran(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(java.util.Locale.US, "%.0f KB", b / 1024.0);
        return String.format(java.util.Locale.US, "%.1f MB", b / (1024.0 * 1024.0));
    }

    private void cabutBerkas(int indeks) {
        if (indeks < 0 || indeks >= lampiran.size()) return;
        lampiran.remove(indeks);
        // Full re-render: the tray's LayoutTransition animates the
        // surviving cards into their new places (VD: removal shifts
        // the rest to fill, nothing pops).
        gambarTray(Integer.MAX_VALUE);
    }

    private byte[] bacaBerkas(Lampiran l) {
        try {
            java.io.InputStream in = getContentResolver().openInputStream(l.uri);
            if (in == null) return null;
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > 8 * 1024 * 1024) { in.close(); return null; }
            }
            in.close();
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private void kirimPesan() {
        String teks = tulis.getText().toString().trim();
        if ((teks.isEmpty() && lampiran.isEmpty()) || lawan.isEmpty()) return;
        final String teksAsli = teks;
        if (teks.isEmpty()) teks = "[Berkas terlampir]";
        final String teksKirim = teks;
        final java.util.List<Lampiran> berkasKirim = new java.util.ArrayList<>(lampiran);
        final int indeksBaru = jumlahTerakhir < 0 ? 0 : jumlahTerakhir;
        tulis.setText("");
        lampiran.clear();
        if (Ui.motionOk(this) && trayBox.getVisibility() == View.VISIBLE) {
            trayBox.animate().alpha(0f).setDuration(260).setInterpolator(Ui.EASE)
                    .withEndAction(() -> {
                        trayBox.setAlpha(1f);
                        gambarTray(0);
                    }).start();
        } else {
            gambarTray(0);
        }
        new Thread(() -> {
            // Files first: they land in the Hub's hp_berkas through
            // the proven phone-file route, then the message posts.
            java.util.List<String> namaTerkirim = new java.util.ArrayList<>();
            for (Lampiran l : berkasKirim) {
                byte[] data = bacaBerkas(l);
                if (data == null) continue;
                JembatanKlien.kirimBerkas(this, l.nama,
                        android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP));
                namaTerkirim.add(l.nama);
            }
            JSONObject badan = new JSONObject();
            try {
                badan.put("from", "master");
                badan.put("to", lawan);
                badan.put("text", teksKirim);
            } catch (Exception ignored) {
            }
            JSONObject r = JembatanKlien.post(this, "/v1/messages", badan);
            handler.post(() -> {
                if (r == null || r.has("error")) {
                    tulis.setText(teksAsli);
                    lampiran.addAll(berkasKirim);
                    gambarTray(0);
                    android.widget.Toast.makeText(this,
                            r == null ? "Bridge tidak terjangkau"
                                    : r.optString("error", "Gagal mengirim"),
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!namaTerkirim.isEmpty()) {
                    lampiranTerkirim = namaTerkirim;
                    indeksLampiran = indeksBaru;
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
