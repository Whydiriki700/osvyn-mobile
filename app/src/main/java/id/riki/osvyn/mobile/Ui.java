package id.riki.osvyn.mobile;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import java.io.InputStream;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * Shared touch feedback: pressed-state backgrounds and light haptics,
 * so every tap in the app answers instantly (Riki's responsiveness
 * pass, 2026-11-03). A control that visibly reacts the moment it is
 * touched feels fast even while the next screen is still loading.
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

    /**
     * Effective dark theme (1.8.0): the Settings theme choice wins
     * (BridgeState.temaPilihan: 1 = Gelap, 2 = Terang); 0 follows the
     * phone's night mode, which is the app's pre-1.8.0 behaviour.
     */
    public static boolean darkAktif(Context ctx) {
        int pilihan = BridgeState.temaPilihan(ctx);
        if (pilihan == 1) return true;
        if (pilihan == 2) return false;
        int night = ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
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
