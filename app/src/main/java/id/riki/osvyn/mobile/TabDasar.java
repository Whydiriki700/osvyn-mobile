package id.riki.osvyn.mobile;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Shared frame for the 1.8.0 tab screens (Chat, Aktivitas, Konektor,
 * Lainnya, Pengaturan): the official transparent wordmark in the
 * header, a scrolling content column, and the shared bottom
 * navigation. Since 1.8.2 every colour on these surfaces comes
 * from the ONE resolver in Ui (Ui.palet: HITAM, PUTIH, KRIM, the
 * VD-locked tokens); this class only consumes the palette and
 * holds no theme colour literal of its own.
 */
public abstract class TabDasar extends Activity {

    protected Ui.Palet palet;
    protected int INK;
    protected int INK2;
    protected int INK3;
    protected int GARIS;
    protected int BG;
    protected int PANEL;
    protected int GRAY_BG;
    protected int KARTU;
    protected int KARTU_LEMBUT;
    protected int TEKAN;
    protected int TEKAN_LEMBUT;
    protected int BLUE = Ui.AKSEN_ISI;
    protected boolean darkTheme = false;

    protected LinearLayout isi;

    protected int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    protected GradientDrawable round(int color, int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    protected TextView tv(String text, float sp, int color, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(Bahasa.t(this, text));
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(tf != null ? tf : Fonts.regular(this));
        return t;
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bahasa.pohon(this, getWindow().getDecorView());
    }

    protected void terapkanTema() {
        palet = Ui.palet(this);
        darkTheme = palet.gelap;
        INK = palet.ink;
        INK2 = palet.ink2;
        INK3 = palet.ink3;
        GARIS = palet.garis;
        BG = palet.bg;
        PANEL = palet.panel;
        GRAY_BG = palet.grayBg;
        KARTU = palet.kartu;
        KARTU_LEMBUT = palet.kartuLembut;
        TEKAN = palet.tekan;
        TEKAN_LEMBUT = palet.tekanLembut;
    }

    /** Builds the frame and returns the content column to fill. */
    protected LinearLayout bingkai(int navAktif, String judul) {
        Ui.terapkanGaya(this);
        terapkanTema();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(Ui.visibilitasBilah(this));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.latar(this));
        scroll.setFillViewport(true);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.setPadding(dp(16), dp(18), dp(16), dp(28));
        scroll.addView(isi);
        shell.addView(scroll);
        shell.addView(NavBar.buat(this, navAktif));
        setContentView(shell);

        isi.addView(Ui.wordmark(this, 22));
        if (judul != null) {
            TextView h = tv(judul, 20, INK, Fonts.semibold(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(18);
            h.setLayoutParams(lp);
            isi.addView(h);
        }
        return isi;
    }

    /** One settings/menu row: title, optional right-hand value, tap. */
    protected View barisMenu(String judul, String kanan, View.OnClickListener aksi) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(16), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        TextView t = tv(judul, 14, INK, Fonts.regular(this));
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t);
        if (kanan != null) {
            TextView k = tv(kanan, 12, INK3, Fonts.regular(this));
            k.setSingleLine(true);
            k.setEllipsize(android.text.TextUtils.TruncateAt.END);
            k.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.45f));
            row.addView(k);
        }
        TextView panah = tv("›", 16, INK3, Fonts.regular(this));
        panah.setPadding(dp(8), 0, 0, 0);
        row.addView(panah);
        if (aksi != null) row.setOnClickListener(v -> {
            Ui.haptic(v);
            aksi.onClick(v);
        });
        return row;
    }

    protected TextView kepalaGrup(String nama) {
        TextView t = tv(nama, 12, INK3, Fonts.semibold(this));
        t.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22);
        lp.bottomMargin = dp(2);
        t.setLayoutParams(lp);
        return t;
    }

    // ---------- Shared pieces from the VD verdict (3 Dec 2026) ----------

    protected int warnaRedup() {
        return GRAY_BG;
    }

    /**
     * First-load skeleton: surface-muted rows pulsing in opacity.
     * Used only where a real asynchronous load exists (Chat list,
     * Aktivitas); spinners stay reserved for calls and activation.
     */
    protected LinearLayout rangkaDaftar(int jumlah) {
        LinearLayout kolom = new LinearLayout(this);
        kolom.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < jumlah; i++) {
            LinearLayout baris = new LinearLayout(this);
            baris.setOrientation(LinearLayout.HORIZONTAL);
            baris.setGravity(android.view.Gravity.CENTER_VERTICAL);
            baris.setBackground(round(warnaRedup(), 14, 0));
            baris.setPadding(dp(12), dp(12), dp(12), dp(12));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(8);
            baris.setLayoutParams(blp);
            View lingkaran = new View(this);
            GradientDrawable lg = new GradientDrawable();
            lg.setShape(GradientDrawable.OVAL);
            lg.setColor(palet.rangka);
            lingkaran.setBackground(lg);
            lingkaran.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            baris.addView(lingkaran);
            LinearLayout teks = new LinearLayout(this);
            teks.setOrientation(LinearLayout.VERTICAL);
            teks.setPadding(dp(12), 0, 0, 0);
            teks.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            View b1 = new View(this);
            b1.setBackground(round(palet.rangka, 4, 0));
            b1.setLayoutParams(new LinearLayout.LayoutParams(dp(140), dp(12)));
            teks.addView(b1);
            View b2 = new View(this);
            b2.setBackground(round(palet.rangka, 4, 0));
            LinearLayout.LayoutParams b2lp = new LinearLayout.LayoutParams(dp(90), dp(10));
            b2lp.topMargin = dp(7);
            b2.setLayoutParams(b2lp);
            teks.addView(b2);
            baris.addView(teks);
            kolom.addView(baris);
        }
        if (Ui.motionOk(this)) {
            android.animation.ObjectAnimator denyut = android.animation.ObjectAnimator
                    .ofFloat(kolom, "alpha", 0.55f, 1f);
            denyut.setDuration(900);
            denyut.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            denyut.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            denyut.setInterpolator(Ui.EASE);
            denyut.start();
        }
        return kolom;
    }

    /** Thin offline ribbon with a retry action; content stays put. */
    protected LinearLayout pitaLuring(Runnable cobaLagi) {
        LinearLayout pita = new LinearLayout(this);
        pita.setOrientation(LinearLayout.HORIZONTAL);
        pita.setGravity(android.view.Gravity.CENTER_VERTICAL);
        pita.setBackground(round(warnaRedup(), 10, 0));
        pita.setPadding(dp(12), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        pita.setLayoutParams(lp);
        TextView t = tv("Bridge tidak terjangkau", 12, INK2, Fonts.regular(this));
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pita.addView(t);
        TextView lagi = tv("Coba lagi", 12, NavBar.AKSEN, Fonts.semibold(this));
        lagi.setPadding(dp(10), dp(6), dp(10), dp(6));
        lagi.setOnClickListener(v -> {
            Ui.haptic(v);
            cobaLagi.run();
        });
        pita.addView(lagi);
        pita.setVisibility(View.GONE);
        return pita;
    }

    /**
     * Profile photos from the Bridge API: the profiles payload
     * carries each profile's avatar as a data:image URI (or empty).
     * Returns id to circular-cropped bitmap; callers fall back to
     * the letter avatar when an id is absent.
     */
    protected java.util.Map<String, android.graphics.Bitmap> petaFoto(org.json.JSONArray profil) {
        java.util.Map<String, android.graphics.Bitmap> peta =
                new java.util.HashMap<>();
        if (profil == null) return peta;
        for (int i = 0; i < profil.length(); i++) {
            org.json.JSONObject p = profil.optJSONObject(i);
            if (p == null) continue;
            String av = p.optString("avatar", "");
            if (!av.startsWith("data:image")) continue;
            int koma = av.indexOf(',');
            if (koma < 0) continue;
            try {
                byte[] mentah = android.util.Base64.decode(
                        av.substring(koma + 1), android.util.Base64.DEFAULT);
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory
                        .decodeByteArray(mentah, 0, mentah.length);
                if (bmp != null) peta.put(p.optString("id"), fotoBulat(bmp, dp(44)));
            } catch (Exception ignored) {
                // A broken photo falls back to the letter avatar.
            }
        }
        return peta;
    }

    protected android.graphics.Bitmap fotoBulat(android.graphics.Bitmap src, int ukuran) {
        int sisi = Math.min(src.getWidth(), src.getHeight());
        android.graphics.Bitmap potong = android.graphics.Bitmap.createBitmap(
                src, (src.getWidth() - sisi) / 2, (src.getHeight() - sisi) / 2, sisi, sisi);
        android.graphics.Bitmap hasil = android.graphics.Bitmap.createBitmap(
                ukuran, ukuran, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas kanvas = new android.graphics.Canvas(hasil);
        android.graphics.Paint cat = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        cat.setShader(new android.graphics.BitmapShader(potong,
                android.graphics.Shader.TileMode.CLAMP,
                android.graphics.Shader.TileMode.CLAMP));
        float skala = (float) ukuran / sisi;
        kanvas.scale(skala, skala);
        kanvas.drawCircle(sisi / 2f, sisi / 2f, sisi / 2f, cat);
        return hasil;
    }

    /**
     * Menu row with the implemented logo slot on its left: a fixed
     * box that never collapses; entries without a logo carry the
     * neutral glyph in the same box.
     */
    protected View barisMenuSlot(String judul, String kanan, View.OnClickListener aksi) {
        return barisMenuSlot(judul, kanan, R.drawable.ic_slot_netral, aksi);
    }

    /** Same row with a per-entry glyph (Lainnya icon revision,
     *  preview package, Master's ACC 9 Dec 2026): only the glyph
     *  changes; the box, card, right text and chevron stay. */
    protected View barisMenuSlot(String judul, String kanan, int ikonRes, View.OnClickListener aksi) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(12), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        LinearLayout kotak = new LinearLayout(this);
        kotak.setGravity(android.view.Gravity.CENTER);
        kotak.setBackground(round(warnaRedup(), 10, 0));
        kotak.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
        android.widget.ImageView glif = new android.widget.ImageView(this);
        glif.setImageResource(ikonRes);
        glif.setColorFilter(INK2);
        glif.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        kotak.addView(glif);
        row.addView(kotak);
        TextView t = tv(judul, 14, INK, Fonts.regular(this));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        t.setLayoutParams(tlp);
        row.addView(t);
        if (kanan != null) {
            TextView k = tv(kanan, 12, INK3, Fonts.regular(this));
            k.setSingleLine(true);
            k.setEllipsize(android.text.TextUtils.TruncateAt.END);
            k.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.45f));
            row.addView(k);
        }
        TextView panah = tv("›", 16, INK3, Fonts.regular(this));
        panah.setPadding(dp(8), 0, 0, 0);
        row.addView(panah);
        if (aksi != null) row.setOnClickListener(v -> {
            Ui.haptic(v);
            aksi.onClick(v);
        });
        return row;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }
}
