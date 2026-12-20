package id.riki.osvyn.mobile;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Konektor tab (1.8.0): the connector directory as real entries
 * with a clear status, per the parity rule that nothing from the
 * Hub may silently go missing on Mobile. Every service carries
 * its own status; management lives in the Hub in this wave and
 * the full connector surface arrives on Mobile with the
 * connector wave. The Google Workspace family is listed one
 * service per entry, the same twenty the Hub shows (GW_LAYANAN).
 *
 * Revision (preview package, Master's ACC 9 Dec 2026; VD
 * direction + FE audit): every row carries its service's
 * official logo as-is on a constant white plate, rows are
 * grouped under foldable provider headers (LAYANAN by provider
 * in first-appearance order, then the Workspace block), fold
 * state is remembered per provider, and rows stay inert: the
 * headers are the only tappable elements on this page.
 */
public class KonektorActivity extends TabDasar {

    private static final String[][] LAYANAN = {
            {"Gmail", "Google", "gmail"},
            {"Google Calendar", "Google", "calendar"},
            {"Google Kontak", "Google", "contacts"},
            {"Google Docs", "Google", "docs"},
            {"Google Drive", "Google", "drive"},
            {"Google Sheets", "Google", "sheets"},
            {"Facebook", "Meta", "facebook"},
            {"Instagram DM", "Meta", "instagram"},
            {"Threads DM", "Meta", "threads"},
            {"GitHub", "Dev", "github"},
            {"Gumroad", "Jualan", "gumroad"},
            {"Vercel", "Dev", "vercel"},
    };

    private static final String[][] WORKSPACE = {
            {"Gmail", "gmail"}, {"Calendar", "calendar"}, {"Drive", "drive"},
            {"Docs", "docs"}, {"Sheets", "sheets"}, {"Slides", "slides"},
            {"Meet", "meet"}, {"Chat", "chat"}, {"Contacts", "contacts"},
            {"Tasks", "tasks"}, {"Keep", "keep"}, {"Forms", "forms"},
            {"Sites", "sites"}, {"Admin Console", "admin"},
            {"Gemini untuk Workspace", "gemini"}, {"Vault", "vault"},
            {"YouTube", "youtube"}, {"Photos", "photos"},
            {"Business Profile", "business"}, {"Maps", "maps"},
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.KONEKTOR, "Konektor");
        Map<String, List<String[]>> perPenyedia = new LinkedHashMap<>();
        for (String[] l : LAYANAN) {
            List<String[]> grup = perPenyedia.get(l[1]);
            if (grup == null) {
                grup = new ArrayList<>();
                perPenyedia.put(l[1], grup);
            }
            grup.add(l);
        }
        for (Map.Entry<String, List<String[]>> e : perPenyedia.entrySet()) {
            List<View> baris = new ArrayList<>();
            for (String[] l : e.getValue()) baris.add(barisKonektor(l[0], l[2]));
            tambahGrup(e.getKey(), e.getKey().toUpperCase(java.util.Locale.ROOT), baris);
        }
        List<View> barisWs = new ArrayList<>();
        for (String[] w : WORKSPACE) barisWs.add(barisKonektor("Google " + w[0], w[1]));
        tambahGrup("Workspace", "GOOGLE WORKSPACE", barisWs);
    }

    /** One connector row: official logo on a constant white
     *  plate (40dp, radius 12, GARIS frame, all themes), name,
     *  and the unchanged "Di Hub" right side. Inert by design. */
    private View barisKonektor(String nama, String kunciLogo) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(12), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        FrameLayout pelat = new FrameLayout(this);
        pelat.setBackground(round(Color.WHITE, dp(12), GARIS));
        pelat.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        int logoRes = getResources().getIdentifier(
                "logo_" + kunciLogo, "drawable", getPackageName());
        if (logoRes != 0) {
            ImageView logo = new ImageView(this);
            logo.setImageResource(logoRes);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(24), dp(24));
            llp.gravity = Gravity.CENTER;
            logo.setLayoutParams(llp);
            pelat.addView(logo);
        }
        row.addView(pelat);
        TextView t = tv(nama, 14, INK, Fonts.regular(this));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        t.setLayoutParams(tlp);
        row.addView(t);
        TextView k = tv("Di Hub", 12, INK3, Fonts.regular(this));
        row.addView(k);
        TextView panah = tv("›", 16, INK3, Fonts.regular(this));
        panah.setPadding(dp(8), 0, 0, 0);
        row.addView(panah);
        return row;
    }

    /** A foldable provider group: mono header with count and
     *  chevron (down when open, right when folded, 140ms), the
     *  rows in a container whose height animates 220ms on the
     *  house ease when motion is allowed. Fold state persists
     *  per provider; the first visit starts all open. */
    private void tambahGrup(String kunci, String namaTampil, List<View> baris) {
        final SharedPreferences pref = getSharedPreferences("konektor", MODE_PRIVATE);
        final boolean[] terlipat = { pref.getBoolean("lipat." + kunci, false) };
        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.topMargin = dp(22);
        klp.bottomMargin = dp(2);
        kepala.setLayoutParams(klp);
        kepala.setPadding(dp(2), dp(4), dp(2), dp(4));
        TextView nama = tv(namaTampil, 11, INK2, Fonts.mono(this));
        nama.setLetterSpacing(0.08f);
        kepala.addView(nama);
        TextView hitung = tv(" · " + baris.size() + " LAYANAN", 11, INK3, Fonts.mono(this));
        hitung.setLetterSpacing(0.08f);
        kepala.addView(hitung);
        View ruang = new View(this);
        ruang.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        kepala.addView(ruang);
        final ImageView chev = new ImageView(this);
        chev.setImageResource(R.drawable.ic_paket_chevron);
        chev.setColorFilter(INK3);
        chev.setLayoutParams(new LinearLayout.LayoutParams(dp(16), dp(16)));
        chev.setRotation(terlipat[0] ? -90f : 0f);
        kepala.addView(chev);
        isi.addView(kepala);
        final LinearLayout wadah = new LinearLayout(this);
        wadah.setOrientation(LinearLayout.VERTICAL);
        for (View b : baris) wadah.addView(b);
        if (terlipat[0]) wadah.setVisibility(View.GONE);
        isi.addView(wadah);
        kepala.setOnClickListener(v -> {
            Ui.haptic(v);
            terlipat[0] = !terlipat[0];
            pref.edit().putBoolean("lipat." + kunci, terlipat[0]).apply();
            float target = terlipat[0] ? -90f : 0f;
            if (!Ui.motionOk(this)) {
                chev.setRotation(target);
                wadah.setVisibility(terlipat[0] ? View.GONE : View.VISIBLE);
                return;
            }
            chev.animate().rotation(target).setDuration(140)
                    .setInterpolator(Ui.EASE).start();
            animasiTinggi(wadah, terlipat[0]);
        });
    }

    /** Height animation for a group container: opening measures
     *  the natural height and expands from 0; closing collapses
     *  to 0 and then hides. 220ms on the house ease. */
    private void animasiTinggi(final LinearLayout wadah, final boolean melipat) {
        final ViewGroup.LayoutParams lp = wadah.getLayoutParams();
        if (!melipat) {
            wadah.setVisibility(View.VISIBLE);
            wadah.measure(View.MeasureSpec.makeMeasureSpec(
                            ((View) wadah.getParent()).getWidth(), View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            final int target = wadah.getMeasuredHeight();
            lp.height = 0;
            wadah.setLayoutParams(lp);
            android.animation.ValueAnimator va =
                    android.animation.ValueAnimator.ofInt(0, target);
            va.setDuration(220);
            va.setInterpolator(Ui.EASE);
            va.addUpdateListener(a -> {
                lp.height = (int) a.getAnimatedValue();
                wadah.setLayoutParams(lp);
            });
            va.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator a) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    wadah.setLayoutParams(lp);
                }
            });
            va.start();
        } else {
            final int awal = wadah.getHeight();
            android.animation.ValueAnimator va =
                    android.animation.ValueAnimator.ofInt(awal, 0);
            va.setDuration(220);
            va.setInterpolator(Ui.EASE);
            va.addUpdateListener(a -> {
                lp.height = (int) a.getAnimatedValue();
                wadah.setLayoutParams(lp);
            });
            va.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator a) {
                    wadah.setVisibility(View.GONE);
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    wadah.setLayoutParams(lp);
                }
            });
            va.start();
        }
    }
}
