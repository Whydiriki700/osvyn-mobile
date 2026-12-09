package id.riki.osvyn.mobile;

import android.app.Activity;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.InputStream;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * Shared touch feedback: pressed-state backgrounds and light haptics,
 * so every tap in the app answers instantly (Riki's responsiveness
 * pass, 2026-11-03). A control that visibly reacts the moment it is
 * touched feels fast even while the next screen is still loading.
 *
 * 1.8.2: this class is also the ONE theme resolver of the app
 * (Master's theme package). The three named themes HITAM, PUTIH,
 * KRIM live here as immutable Palet values; every surface reads its
 * colours from Ui.palet() and no applier keeps theme literals of
 * its own. The palette values are the VD-locked tokens
 * (ARAH-PALET-TEMA-MOBILE-VD.md): HITAM and PUTIH are the live
 * tokens verbatim, KRIM is the measured cream set.
 */
public final class Ui {

    private Ui() {
    }

    /**
     * The locked motion token for the whole app (Master's standing
     * rule): ease-out cubic-bezier(0.22, 1, 0.36, 1), durations in the
     * 120-320 ms band, no overshoot. Every animation added or changed
     * in 1.6.0 uses this curve.
     */
    public static final Interpolator EASE = new PathInterpolator(0.22f, 1f, 0.36f, 1f);

    /** True when the system animator duration scale allows motion. */
    public static boolean motionOk(Context ctx) {
        try {
            return Settings.Global.getFloat(ctx.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Exception e) {
            return true;
        }
    }

    public static GradientDrawable round(int color, int radiusPx, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        if (strokeColor != 0) g.setStroke(2, strokeColor);
        return g;
    }

    public static StateListDrawable press(int normal, int pressed, int radiusPx, int strokeColor) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, round(pressed, radiusPx, strokeColor));
        s.addState(new int[]{}, round(normal, radiusPx, strokeColor));
        return s;
    }

    public static void haptic(View v) {
        try {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        } catch (Exception ignored) {
            // Haptics are garnish; never let them break a tap.
        }
    }

    // ---------- Theme engine (1.8.2) ----------

    public static final int TEMA_HITAM = 1;
    public static final int TEMA_PUTIH = 2;
    public static final int TEMA_KRIM = 3;

    /** Brand cyan, the accent FILL in every theme (logo dot,
     *  presence dots, progress fills): never changes per theme. */
    public static final int AKSEN_ISI = 0xFF15B3DA;
    /** Primary action blue (send circle, own bubbles, primary
     *  buttons, check badges): a separate accent from the cyan,
     *  constant across themes; no VD value redefines it. */
    public static final int AKSEN_UTAMA = 0xFF2B6FF2;
    public static final int AKSEN_UTAMA_TEKAN = 0xFF1E56C8;
    /** Sleeping-status grey, identical in every theme by design. */
    public static final int ABU_TIDUR = 0xFF8A8798;

    private static boolean sistemGelap(Context ctx) {
        int night = ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * One-time migration of the 1.8.0 theme value space
     * (0 = follow phone, 1 = Gelap, 2 = Terang) into the 1.8.2
     * space (1 = HITAM, 2 = PUTIH, 3 = KRIM), guarded by the
     * tema.versi = 2 marker and written together with the new
     * value in one synchronous commit, so the two number spaces
     * can never be read across each other. Idempotent: once the
     * marker is stored this is a no-op. Value 0 resolves ONCE
     * from the phone's current night mode, so nobody's look
     * changes on upgrade day. (Known behaviour, not a promise:
     * some OEM UiMode masks lag the real appearance.)
     */
    private static synchronized void migrasiTema(Context ctx) {
        if (HubState.getInt(ctx, "tema.versi", 1) >= 2) return;
        int lama = BridgeState.temaPilihan(ctx);
        int baru;
        if (lama == 1) baru = TEMA_HITAM;
        else if (lama == 2) baru = TEMA_PUTIH;
        else baru = sistemGelap(ctx) ? TEMA_HITAM : TEMA_PUTIH;
        HubState.setBanyak(ctx,
                "tema.pilihan", String.valueOf(baru),
                "tema.versi", "2");
    }

    /**
     * The effective theme (HITAM/PUTIH/KRIM). Every theme read in
     * the app funnels through here, so the migration above always
     * runs before the first read on any surface, Splash and the
     * lock gate included.
     */
    public static int tema(Context ctx) {
        migrasiTema(ctx);
        int v = BridgeState.temaPilihan(ctx);
        if (v == TEMA_HITAM || v == TEMA_PUTIH || v == TEMA_KRIM) return v;
        // Corrupt or future value: fall back to the system look.
        return sistemGelap(ctx) ? TEMA_HITAM : TEMA_PUTIH;
    }

    /**
     * Derived binary decision (theme == HITAM), kept for the
     * decisions that are genuinely binary: status-bar icon
     * lightness and the wordmark file choice. Call sites were
     * audited for decisions that are really three-way; those read
     * Ui.palet() instead.
     */
    public static boolean darkAktif(Context ctx) {
        return tema(ctx) == TEMA_HITAM;
    }

    /**
     * One immutable palette per theme. Field meanings follow the
     * app's long-standing token names; values are the VD-locked
     * tokens. aksenGores is the cyan in its text/stroke/small-icon
     * role: full cyan in HITAM and PUTIH, the measured AKSEN_KRIM
     * in KRIM (the fill role stays AKSEN_ISI everywhere).
     */
    public static final class Palet {
        public final int tema;
        public final boolean gelap;
        public final int bg, bgAtas, bgBawah, panel, ink, ink2, ink3, garis;
        public final int grayBg, kartu, kartuLembut, tekan, tekanLembut, rangka;
        public final int green, greenBg, yellow, yellowBg, red, redBg;
        public final int sheetBg, sheetIsi, sheetUbin;
        public final int aksenGores, navRedup;
        // Profile chrome (BaseProfileActivity bar, pills, sheet kin):
        public final int pillNormal, pillNormalTeks, pillNormalStroke;
        public final int pillTekan, pillTekanStroke;
        public final int pillAktif, pillAktifTeks, pillAktifStroke, pillAktifTekan;
        public final int inkBar, inkBar2, inkBar3, tautanBar;

        private Palet(int tema, boolean gelap,
                      int bg, int bgAtas, int bgBawah, int panel,
                      int ink, int ink2, int ink3, int garis,
                      int grayBg, int kartu, int kartuLembut,
                      int tekan, int tekanLembut, int rangka,
                      int green, int greenBg, int yellow, int yellowBg,
                      int red, int redBg,
                      int sheetBg, int sheetIsi, int sheetUbin,
                      int aksenGores, int navRedup,
                      int pillNormal, int pillNormalTeks, int pillNormalStroke,
                      int pillTekan, int pillTekanStroke,
                      int pillAktif, int pillAktifTeks, int pillAktifStroke,
                      int pillAktifTekan,
                      int inkBar, int inkBar2, int inkBar3, int tautanBar) {
            this.tema = tema;
            this.gelap = gelap;
            this.bg = bg; this.bgAtas = bgAtas; this.bgBawah = bgBawah;
            this.panel = panel;
            this.ink = ink; this.ink2 = ink2; this.ink3 = ink3; this.garis = garis;
            this.grayBg = grayBg; this.kartu = kartu; this.kartuLembut = kartuLembut;
            this.tekan = tekan; this.tekanLembut = tekanLembut; this.rangka = rangka;
            this.green = green; this.greenBg = greenBg;
            this.yellow = yellow; this.yellowBg = yellowBg;
            this.red = red; this.redBg = redBg;
            this.sheetBg = sheetBg; this.sheetIsi = sheetIsi; this.sheetUbin = sheetUbin;
            this.aksenGores = aksenGores; this.navRedup = navRedup;
            this.pillNormal = pillNormal; this.pillNormalTeks = pillNormalTeks;
            this.pillNormalStroke = pillNormalStroke;
            this.pillTekan = pillTekan; this.pillTekanStroke = pillTekanStroke;
            this.pillAktif = pillAktif; this.pillAktifTeks = pillAktifTeks;
            this.pillAktifStroke = pillAktifStroke; this.pillAktifTekan = pillAktifTekan;
            this.inkBar = inkBar; this.inkBar2 = inkBar2; this.inkBar3 = inkBar3;
            this.tautanBar = tautanBar;
        }
    }

    private static final Palet PALET_HITAM = new Palet(
            TEMA_HITAM, true,
            0xFF0F1013, 0xFF0F1013, 0xFF0F1013, 0xFF1A1C20,
            0xFFF4F4F6, 0xFFC9CCD4, 0xFF83878F, 0xFF26262E,
            0xFF1E1E24, 0xFF1E1E24, 0xFF1E1E24,
            0xFF22242A, 0xFF22222A, 0xFF26262E,
            0xFF3ECF7E, 0xFF14301F, 0xFFF2C14E, 0xFF33270F,
            0xFFF08A84, 0xFF3A1D1B,
            0xFF17181D, 0xFF22242A, 0xFF2E3138,
            0xFF15B3DA, 0xFF83878F,
            0xFF1B1B21, 0xFFB9B6C4, 0xFF26262E,
            0xFF2C2C36, 0xFF33333D,
            0xFFE8E6DF, 0xFF141419, 0xFFE8E6DF, 0xFFD8D5CC,
            0xFFE8E6DF, 0xFFB9B6C4, 0xFF8A8798, 0xFF7FB0FF);

    private static final Palet PALET_PUTIH = new Palet(
            TEMA_PUTIH, false,
            0xFFEEF0F3, 0xFFEEF0F3, 0xFFEEF0F3, 0xFFFFFFFF,
            0xFF101014, 0xFF3C3F47, 0xFF83878F, 0xFFE2E2E8,
            0xFFF1F1F4, 0xFFFFFFFF, 0xFFF7F7F9,
            0xFFF4F4F7, 0xFFF1F1F4, 0xFFE4E4EA,
            0xFF1D9E57, 0xFFE5F6EC, 0xFF8A5C00, 0xFFFDF3E0,
            0xFFB3372F, 0xFFFDECEA,
            0xFFF3F5F8, 0xFFFFFFFF, 0xFFF1F1F4,
            0xFF15B3DA, 0xFF8A8F98,
            0xFFFFFFFF, 0xFF3C3F47, 0xFFE2E2E8,
            0xFFF4F4F7, 0xFFE2E2E8,
            0xFF101014, 0xFFFFFFFF, 0xFF101014, 0xFF3C3F47,
            0xFF101014, 0xFF3C3F47, 0xFF8A8F98, 0xFF2B6FF2);

    private static final Palet PALET_KRIM = new Palet(
            TEMA_KRIM, false,
            0xFFF3EDE1, 0xFFF8F3E7, 0xFFEFE5CF, 0xFFFFFDF7,
            0xFF231E14, 0xFF5D5645, 0xFF7D7561, 0xFFE2D9C4,
            0xFFEAE1CC, 0xFFFFFDF7, 0xFFF3EDE1,
            0xFFECE2CB, 0xFFECE2CB, 0xFFE2D9C4,
            0xFF176B34, 0xFFE0EEDB, 0xFF855A00, 0xFFF6E8BF,
            0xFFBE2E39, 0xFFF8E2DC,
            0xFFF6F0E2, 0xFFFFFDF7, 0xFFEAE1CC,
            0xFF0A7296, 0xFF7D7561,
            0xFFFFFDF7, 0xFF5D5645, 0xFFE2D9C4,
            0xFFECE2CB, 0xFFE2D9C4,
            0xFF231E14, 0xFFFFFDF7, 0xFF231E14, 0xFF5D5645,
            0xFF231E14, 0xFF5D5645, 0xFF7D7561, 0xFF0A7296);

    /** The palette of an explicit theme (picker swatches describe
     *  their own theme, never the active one). */
    public static Palet palet(int tema) {
        if (tema == TEMA_HITAM) return PALET_HITAM;
        if (tema == TEMA_KRIM) return PALET_KRIM;
        return PALET_PUTIH;
    }

    /** The palette of the effective theme on this surface. */
    public static Palet palet(Context ctx) {
        return palet(tema(ctx));
    }

    /**
     * The ground drawable of a surface: solid in HITAM and PUTIH;
     * in KRIM the VD signature vertical gradient (#F8F3E7 to
     * #EFE5CF) under a 5-percent-ink grid texture.
     */
    public static Drawable latar(Context ctx) {
        Palet p = palet(ctx);
        if (p.tema != TEMA_KRIM) return new ColorDrawable(p.bg);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{p.bgAtas, p.bgBawah});
        float d = ctx.getResources().getDisplayMetrics().density;
        Drawable[] lapis = {g, new KisiDrawable(p.ink, (int) (28 * d + 0.5f))};
        return new LayerDrawable(lapis);
    }

    /** Thin grid lines in a translucent ink, the KRIM ground texture. */
    private static final class KisiDrawable extends Drawable {
        private final Paint cat = new Paint();
        private final int langkah;

        KisiDrawable(int ink, int langkahPx) {
            cat.setColor((ink & 0x00FFFFFF) | 0x0D000000); // ink at 5 percent
            cat.setStrokeWidth(1f);
            this.langkah = Math.max(8, langkahPx);
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            for (int x = b.left; x <= b.right; x += langkah) {
                canvas.drawLine(x, b.top, x, b.bottom, cat);
            }
            for (int y = b.top; y <= b.bottom; y += langkah) {
                canvas.drawLine(b.left, y, b.right, y, cat);
            }
        }

        @Override public void setAlpha(int alpha) {
            cat.setAlpha(alpha);
        }

        @Override public void setColorFilter(ColorFilter filter) {
            cat.setColorFilter(filter);
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * The per-theme window style (window background, system-bar
     * colours, default text colours), applied before setContentView
     * so even the system's first frame of the activity window
     * matches the theme instead of flashing the opposite one.
     */
    public static int gayaTema(Context ctx) {
        switch (tema(ctx)) {
            case TEMA_HITAM: return R.style.AppThemeHitam;
            case TEMA_KRIM: return R.style.AppThemeKrim;
            default: return R.style.AppThemePutih;
        }
    }

    public static void terapkanGaya(Activity act) {
        act.setTheme(gayaTema(act));
    }

    /** System-bar icon visibility for the effective theme: dark
     *  icons on the light themes (PUTIH and KRIM), light icons on
     *  HITAM. The ground decides, not the theme name. */
    public static int visibilitasBilah(Context ctx) {
        return darkAktif(ctx) ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
    }

    /**
     * The family check badge (VD): a gradient oval in the brand
     * cyan-to-blue family with the white package check centred.
     * Shared by the directory rows, the profile sheet, and the
     * theme picker, so a selection reads the same everywhere.
     */
    public static FrameLayout lencanaCentang(Context ctx, int ukuranDp, int ikonDp,
                                             int strokeWarna, int strokeDp) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int px = (int) (ukuranDp * d + 0.5f);
        int ipx = (int) (ikonDp * d + 0.5f);
        FrameLayout kotak = new FrameLayout(ctx);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{AKSEN_ISI, AKSEN_UTAMA});
        g.setShape(GradientDrawable.OVAL);
        if (strokeWarna != 0) g.setStroke((int) (strokeDp * d + 0.5f), strokeWarna);
        kotak.setBackground(g);
        kotak.setLayoutParams(new ViewGroup.LayoutParams(px, px));
        ImageView ck = new ImageView(ctx);
        ck.setImageResource(R.drawable.ic_paket_centang);
        ck.setColorFilter(0xFFFFFFFF);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ipx, ipx);
        lp.gravity = android.view.Gravity.CENTER;
        ck.setLayoutParams(lp);
        kotak.addView(ck);
        return kotak;
    }

    /**
     * The official Osvyn wordmark as an image (1.7.1). Before this the
     * logo was typeset in Poppins, which is the UI font, not the logo;
     * Master ordered the real logo. The asset is produced from the
     * official brand artwork (white on black) with its letterforms
     * untouched: alpha from the artwork, ink for the letters, and the
     * dot keeps its original cyan. Asset aspect ratio: 3.174.
     * 1.8.0 (Master's final logo rule, 3 Dec 2026): the wordmark is
     * transparent with NO black plaque on any surface; its ink follows
     * the theme automatically, white on dark, black on light, the cyan
     * dot unchanged. wordmark_dark.png carries black ink (light
     * surfaces), wordmark_light.png white ink (dark surfaces); both
     * derive from the same official artwork.
     * 1.8.2: the choice now reads the three-value theme through
     * darkAktif (HITAM takes the light file; PUTIH and KRIM the
     * dark file), exactly per the VD palette lock.
     */
    public static ImageView wordmark(Context ctx, int heightDp) {
        ImageView iv = new ImageView(ctx);
        String aset = darkAktif(ctx) ? "wordmark_light.png" : "wordmark_dark.png";
        try (InputStream in = ctx.getAssets().open(aset)) {
            iv.setImageBitmap(BitmapFactory.decodeStream(in));
        } catch (Exception ignored) {
            // A missing logo asset must never break a screen.
        }
        float d = ctx.getResources().getDisplayMetrics().density;
        int h = (int) (heightDp * d + 0.5f);
        int w = (int) (h * 3.174f + 0.5f);
        iv.setLayoutParams(new ViewGroup.LayoutParams(w, h));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }
}
