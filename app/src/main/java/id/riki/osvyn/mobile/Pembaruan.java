package id.riki.osvyn.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;

/** Update otomatis Lucky Flow 1.9.7, manifest resmi bertanda tangan.
 *  Edisi Master dulu. Verifikasi sha256, signer, versionCode sebelum
 *  pasang. Pasang lewat pemasang sistem, data utuh. */
final class Pembaruan {
    private Pembaruan() {}

    private static final String MANIFEST = "https://osvyn.vercel.app/mobile-manifest.json";
    private static final String KUNCI_PUBLIK =
            "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAin9SQBDNAH+uJirPIyxWCmkbvtqLjMYdLPyDJJG3P1m/dSyieZjWXnhqUm/nvQY9/blNwnSuWWsZosWPsEzVIU33LL+B7bRI3eo/XjRacKs6Rf75uZzviu1GAwpYGYnILjMizlzMg/dJZVSNYNo69P5uTTKG7C7hpV18p2dFE0O7Kmq7PE8HqTkveAyVLxfnxqT5vNMmoODuNqgMFqJwdHwlhkduhb6vw4C+uBK2xsjYXAOn6ye/5Nha9jZ53bQsfdk1TKDRt+FqsG9WV9fxREd4Dbi6UUftEgtYE4p68lx77EAfDSR7wevyycSnylskasPYsycZU/cieQ/0A1cqEwIDAQAB";
    private static final String SIGNER = "8f902c542d23860078e8b9f34219faef58c0d34e6276da8a4e7da03e96d53f73";

    private static String edisi() {
        if (JembatanKlien.edisiMaster()) return "master";
        return ProfileStore.BRIDGE_SUITE ? "berbayar" : "gratis";
    }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    private static byte[] bacaSemua(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    /** Manifest sah atau null. Tanda tangan atas gabungan medan inti. */
    private static JSONObject ambilManifest() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(
                    MANIFEST + "?t=" + System.currentTimeMillis()).openConnection();
            c.setRequestProperty("Cache-Control", "no-cache");
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            if (c.getResponseCode() != 200) return null;
            JSONObject root = new JSONObject(new String(bacaSemua(c.getInputStream()), StandardCharsets.UTF_8));
            JSONObject kanal = root.optJSONObject(edisi());
            if (kanal == null) return null;
            String inti = edisi() + "|" + kanal.optString("versionName") + "|"
                    + kanal.optInt("versionCode") + "|" + kanal.optString("url") + "|"
                    + kanal.optString("sha256") + "|" + kanal.optLong("ukuran");
            PublicKey kunci = KeyFactory.getInstance("RSA").generatePublic(
                    new X509EncodedKeySpec(Base64.decode(KUNCI_PUBLIK, Base64.DEFAULT)));
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(kunci);
            sig.update(inti.getBytes(StandardCharsets.UTF_8));
            if (!sig.verify(Base64.decode(kanal.optString("tandaTangan"), Base64.DEFAULT))) return null;
            return kanal;
        } catch (Exception e) {
            return null;
        }
    }

    private static long versionCodeTerpasang(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private static String versionNameTerpasang(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    /** Pemeriksaan ringan paling sering 10 menit. Akar update tidak
     *  tampil 2026-12-20: jeda 24 jam menahan pemeriksaan dan banner
     *  tidak disegarkan sesudah hasil async masuk. */
    static void periksaBerkala(Activity act) {
        long kini = System.currentTimeMillis();
        if (kini - HubState.updateCheckedAt(act) < 10L * 60 * 1000) return;
        new Thread(() -> {
            JSONObject kanal = ambilManifest();
            if (kanal != null && kanal.optInt("versionCode") > versionCodeTerpasang(act)) {
                HubState.setLatestVersion(act, kanal.optString("versionName"), kini);
                act.runOnUiThread(() -> {
                    if (!act.isFinishing() && !act.isDestroyed()) act.recreate();
                });
            } else if (kanal != null) {
                HubState.setLatestVersion(act, kanal.optString("versionName"), kini);
            }
        }).start();
    }

    /** Kartu penjelasan Lucky Flow, sama Desktop News. */
    static void buka(Activity act) {
        Bahasa.toast(act, "Memeriksa pembaruan", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            JSONObject kanal = ambilManifest();
            act.runOnUiThread(() -> {
                if (act.isFinishing()) return;
                if (kanal == null) {
                    Bahasa.toast(act, "Pembaruan belum tersedia untuk edisi ini", Toast.LENGTH_LONG).show();
                    return;
                }
                tampilKartu(act, kanal);
            });
        }).start();
    }

    private static void tampilKartu(Activity act, JSONObject kanal) {
        Ui.Palet p = Ui.palet(act);
        String versiBaru = kanal.optString("versionName");
        boolean lebihBaru = kanal.optInt("versionCode") > versionCodeTerpasang(act);
        String catatan = kanal.optJSONObject("catatan") == null ? ""
                : kanal.optJSONObject("catatan").optString(Bahasa.pilihan(act),
                        kanal.optJSONObject("catatan").optString("id"));
        Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(act, 20), dp(act, 18), dp(act, 20), dp(act, 16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.panel);
        bg.setCornerRadius(dp(act, 16));
        card.setBackground(bg);

        TextView judul = new TextView(act);
        judul.setText(Bahasa.t(act, "Pembaruan Osvyn Mobile"));
        judul.setTextSize(17);
        judul.setTextColor(p.ink);
        judul.setTypeface(Fonts.semibold(act));
        card.addView(judul);

        TextView versi = new TextView(act);
        versi.setText(versionNameTerpasang(act) + "  ->  " + versiBaru);
        versi.setTextSize(13);
        versi.setTextColor(p.ink2);
        versi.setPadding(0, dp(act, 6), 0, dp(act, 10));
        card.addView(versi);

        ScrollView gulir = new ScrollView(act);
        TextView isi = new TextView(act);
        StringBuilder teks = new StringBuilder();
        if (!catatan.isEmpty()) teks.append(catatan).append("\n\n");
        teks.append(Bahasa.t(act, "Ukuran unduhan")).append(": ")
                .append(Math.max(1, kanal.optLong("ukuran") / 1024)).append(" KB\n");
        teks.append(Bahasa.t(act, "Penanda tangan sama, data profil utuh, update di tempat tanpa uninstall."));
        isi.setText(teks.toString());
        isi.setTextSize(13.5f);
        isi.setTextColor(p.ink);
        isi.setLineSpacing(0, 1.25f);
        gulir.addView(isi);
        card.addView(gulir, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 300)));

        TextView tombol = new TextView(act);
        tombol.setText(Bahasa.t(act, lebihBaru ? "Unduh dan pasang" : "Sudah versi terbaru"));
        tombol.setGravity(Gravity.CENTER);
        tombol.setTextSize(14);
        tombol.setTypeface(Fonts.semibold(act));
        tombol.setTextColor(lebihBaru ? Color.WHITE : p.ink2);
        tombol.setPadding(dp(act, 16), dp(act, 13), dp(act, 16), dp(act, 13));
        GradientDrawable tbg = new GradientDrawable();
        tbg.setColor(lebihBaru ? NavBar.AKSEN : p.kartuLembut);
        tbg.setCornerRadius(dp(act, 12));
        tombol.setBackground(tbg);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(act, 14);
        tombol.setLayoutParams(tlp);
        tombol.setMinimumHeight(dp(act, 52));
        if (lebihBaru) {
            tombol.setOnClickListener(v -> {
                Ui.haptic(v);
                tombol.setEnabled(false);
                tombol.setText(Bahasa.t(act, "Mengunduh pembaruan"));
                unduhDanPasang(act, kanal, dlg);
            });
        }
        card.addView(tombol);

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
        if (android.provider.Settings.Global.getFloat(act.getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f) {
            card.setTranslationY(dp(act, 48));
            card.setAlpha(0f);
            card.animate().translationY(0f).alpha(1f).setDuration(240)
                    .setInterpolator(new android.view.animation.PathInterpolator(0.22f, 1f, 0.36f, 1f))
                    .start();
        }
    }

    private static void unduhDanPasang(Activity act, JSONObject kanal, Dialog dlg) {
        new Thread(() -> {
            try {
                // Akar gagal 1.9.10 ke 1.9.11: Drive menjawab 303 ke
                // host lain, HttpURLConnection Android tidak mengikuti
                // pengalihan lintas host. Ikuti manual sampai 5 kali.
                String alamat = kanal.optString("url");
                HttpURLConnection c = null;
                for (int lompat = 0; lompat < 6; lompat++) {
                    c = (HttpURLConnection) new URL(alamat).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(60000);
                    c.setInstanceFollowRedirects(false);
                    c.setRequestProperty("User-Agent", "OsvynMobile");
                    int kode = c.getResponseCode();
                    if (kode == 200) break;
                    String tujuan = c.getHeaderField("Location");
                    if ((kode == 301 || kode == 302 || kode == 303
                            || kode == 307 || kode == 308) && tujuan != null) {
                        alamat = new URL(new URL(alamat), tujuan).toString();
                        c.disconnect();
                        c = null;
                        continue;
                    }
                    throw new Exception("http " + kode);
                }
                if (c == null) throw new Exception("http pengalihan");
                File berkas = new File(act.getCacheDir(), "osvyn-mobile-update.apk");
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(berkas)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                try (InputStream in = new FileInputStream(berkas)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
                }
                if (!hex(md.digest()).equalsIgnoreCase(kanal.optString("sha256"))) {
                    berkas.delete();
                    throw new Exception("sha256");
                }
                PackageManager pm = act.getPackageManager();
                PackageInfo arsip = pm.getPackageArchiveInfo(berkas.getAbsolutePath(),
                        PackageManager.GET_SIGNING_CERTIFICATES);
                if (arsip == null || !act.getPackageName().equals(arsip.packageName)
                        || arsip.getLongVersionCode() <= versionCodeTerpasang(act)) {
                    berkas.delete();
                    throw new Exception("paket");
                }
                String signer = hex(MessageDigest.getInstance("SHA-256").digest(
                        arsip.signingInfo.getApkContentsSigners()[0].toByteArray()));
                if (!SIGNER.equals(signer)) {
                    berkas.delete();
                    throw new Exception("signer");
                }
                Uri uri = Uri.parse("content://" + act.getPackageName()
                        + ".berkas/osvyn-mobile-update.apk");
                Intent pasang = new Intent(Intent.ACTION_VIEW);
                pasang.setDataAndType(uri, "application/vnd.android.package-archive");
                pasang.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    dlg.dismiss();
                    act.startActivity(pasang);
                });
            } catch (Exception e) {
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    dlg.dismiss();
                    Bahasa.toast(act, Bahasa.t(act,
                            "Pembaruan gagal diverifikasi, aplikasi lama tetap jalan")
                            + " (" + e.getMessage() + ")", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }
}
