package id.riki.osvyn.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The 1.8.0 bottom navigation: five fixed destinations (Profil,
 * Chat, Aktivitas, Konektor, Lainnya), each with its own glyph from
 * the one production icon system, label always visible, the active
 * destination in the accent colour. Built identically by every tab
 * activity so the bar never changes shape while moving around.
 * Motion follows the VD inventory: press scale 0.97 in 120 ms,
 * indicator change 200 ms, transform and opacity only.
 */
public final class NavBar {

    public static final int PROFIL = 0;
    public static final int CHAT = 1;
    public static final int AKTIVITAS = 2;
    public static final int KONEKTOR = 3;
    public static final int LAINNYA = 4;

    private static final int[] IKON = {
            R.drawable.ic_nav_profil, R.drawable.ic_nav_chat,
            R.drawable.ic_nav_aktivitas, R.drawable.ic_nav_konektor,
            R.drawable.ic_nav_lainnya};
    private static final String[] LABEL = {
            "Profil", "Chat", "Aktivitas", "Konektor", "Lainnya"};
    private static final Class<?>[] TUJUAN = {
            MainActivity.class, BridgeChatActivity.class,
            AktivitasActivity.class, KonektorActivity.class,
            LainnyaActivity.class};

    /** The primary action blue; the same value as Ui.AKSEN_UTAMA,
     *  kept under this name because half the app references it. */
    public static final int AKSEN = Ui.AKSEN_UTAMA;

    private NavBar() {
    }

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static View buat(Activity act, int aktif) {
        // 1.8.2: the bar follows the resolver like every surface:
        // PANEL ground with the GARIS hairline on top (VD lock for
        // the bottom bar in all three themes).
        Ui.Palet p = Ui.palet(act);
        int latar = p.panel;
        int tintaRedup = p.navRedup;
        int garis = p.garis;

        LinearLayout bar = new LinearLayout(act);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(latar);
        View hair = new View(act);
        hair.setBackgroundColor(garis);
        hair.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(act, 0.7f))));
        bar.addView(hair);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 60)));
        bar.addView(row);

        for (int i = 0; i < TUJUAN.length; i++) {
            final int idx = i;
            boolean nyala = i == aktif;
            int warna = nyala ? AKSEN : tintaRedup;
            LinearLayout item = new LinearLayout(act);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            item.setClickable(true);
            ImageView iv = new ImageView(act);
            iv.setImageResource(IKON[i]);
            iv.setColorFilter(warna);
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));
            item.addView(iv);
            TextView lb = new TextView(act);
            lb.setText(Bahasa.t(act, LABEL[i]));
            lb.setTextSize(12f);
            lb.setTextColor(warna);
            lb.setTypeface(nyala ? Fonts.semibold(act) : Fonts.regular(act));
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = dp(act, 3);
            lb.setLayoutParams(llp);
            item.addView(lb);
            item.setOnClickListener(v -> {
                Ui.haptic(v);
                if (Ui.motionOk(act)) {
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(120)
                            .setInterpolator(Ui.EASE)
                            .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(120).setInterpolator(Ui.EASE).start())
                            .start();
                }
                if (idx == aktif) return;
                Intent in = new Intent(act, TUJUAN[idx]);
                in.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                act.startActivity(in);
                act.overridePendingTransition(R.anim.tab_masuk, R.anim.tab_keluar);
                if (act.getClass() != MainActivity.class) act.finish();
            });
            row.addView(item);
        }
        return bar;
    }
}
