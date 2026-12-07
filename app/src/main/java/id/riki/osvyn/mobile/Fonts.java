package id.riki.osvyn.mobile;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Inter, the single type family of the Hub parity design (Master's
 * font decision, 2 Dec 2026: the Hub and the Mobile migration use
 * Inter only; Poppins stays only inside the official wordmark
 * artwork, which is an image, not typeset text). Weights loaded from
 * the bundled official Inter TTFs.
 */
public final class Fonts {
    private static Typeface regular;
    private static Typeface bold;
    private static Typeface semibold;

    private static Typeface load(Context ctx, String asset, int style) {
        try {
            return Typeface.createFromAsset(ctx.getAssets(), asset);
        } catch (Exception e) {
            return Typeface.create("sans-serif", style);
        }
    }

    public static Typeface regular(Context ctx) {
        if (regular == null) regular = load(ctx, "fonts/inter-regular.ttf", Typeface.NORMAL);
        return regular;
    }

    public static Typeface bold(Context ctx) {
        if (bold == null) bold = load(ctx, "fonts/inter-bold.ttf", Typeface.BOLD);
        return bold;
    }

    public static Typeface semibold(Context ctx) {
        if (semibold == null) semibold = load(ctx, "fonts/inter-semibold.ttf", Typeface.BOLD);
        return semibold;
    }

    // Paket poles Mobile (Master, 8 Dec 2026): the official Osvyn
    // fonts on the package surfaces (profile selector sheet, chat
    // attach, All Profiles page). Display = Poppins, body =
    // Archivo, technical accents = Space Mono. The Inter accessors
    // above stay for the surfaces outside this package.
    private static Typeface display;
    private static Typeface body;
    private static Typeface bodySemibold;
    private static Typeface mono;

    public static Typeface display(Context ctx) {
        if (display == null) display = load(ctx, "fonts/poppins-semibold.ttf", Typeface.BOLD);
        return display;
    }

    public static Typeface body(Context ctx) {
        if (body == null) body = load(ctx, "fonts/archivo-regular.ttf", Typeface.NORMAL);
        return body;
    }

    public static Typeface bodySemibold(Context ctx) {
        if (bodySemibold == null) bodySemibold = load(ctx, "fonts/archivo-semibold.ttf", Typeface.BOLD);
        return bodySemibold;
    }

    public static Typeface mono(Context ctx) {
        if (mono == null) mono = load(ctx, "fonts/space-mono-regular.ttf", Typeface.NORMAL);
        return mono;
    }
}
