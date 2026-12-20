package id.riki.osvyn.mobile;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Listing config WireGuard yang masuk, bendera wajib kelihatan.
 *  Isi config disimpan di penyimpanan aplikasi, tidak ditampilkan. */
final class DaftarWireGuard {
    private DaftarWireGuard() {}

    static JSONArray daftar(Context ctx) {
        try {
            return new JSONArray(HubState.get(ctx, "wg.daftar", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** Bendera dari kode negara dua huruf di nama config. */
    static String bendera(String nama) {
        String atas = nama.toUpperCase(Locale.US);
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:^|[^A-Z])([A-Z]{2})(?:[^A-Z]|$)").matcher(atas);
        while (m.find()) {
            String kode = m.group(1);
            if (kode.equals("WG") || kode.equals("VPN") || kode.equals("FREE")) continue;
            StringBuilder sb = new StringBuilder();
            for (char c : kode.toCharArray()) {
                sb.appendCodePoint(0x1F1E6 + (c - 'A'));
            }
            return sb.toString();
        }
        return "\uD83C\uDF10";
    }

    private static String namaBersih(String nama) {
        String n = nama.replace('\\', '/');
        int garis = n.lastIndexOf('/');
        if (garis >= 0) n = n.substring(garis + 1);
        if (n.toLowerCase(Locale.US).endsWith(".conf")) n = n.substring(0, n.length() - 5);
        return n.trim();
    }

    private static boolean simpan(Context ctx, String nama, byte[] isi) {
        String bersih = namaBersih(nama);
        if (bersih.isEmpty() || isi.length == 0) return false;
        String teks = new String(isi, java.nio.charset.StandardCharsets.UTF_8);
        if (!teks.contains("[Interface]") || !teks.contains("[Peer]")) return false;
        try {
            File folder = new File(ctx.getFilesDir(), "wg");
            folder.mkdirs();
            File berkas = new File(folder, bersih.replaceAll("[^A-Za-z0-9._-]", "_") + ".conf");
            try (FileOutputStream out = new FileOutputStream(berkas)) {
                out.write(isi);
            }
            JSONArray daftar = daftar(ctx);
            for (int i = 0; i < daftar.length(); i++) {
                if (bersih.equals(daftar.optString(i))) return true;
            }
            daftar.put(bersih);
            HubState.set(ctx, "wg.daftar", daftar.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Impor satu .conf atau zip berisi banyak .conf. Balik jumlah masuk. */
    static int impor(Context ctx, Uri uri) {
        int masuk = 0;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) return 0;
            ByteArrayOutputStream semua = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                semua.write(buf, 0, n);
                if (semua.size() > 8 * 1024 * 1024) return 0;
            }
            byte[] data = semua.toByteArray();
            if (data.length > 2 && data[0] == 'P' && data[1] == 'K') {
                ZipInputStream zip = new ZipInputStream(new java.io.ByteArrayInputStream(data));
                ZipEntry entri;
                while ((entri = zip.getNextEntry()) != null) {
                    if (entri.isDirectory()
                            || !entri.getName().toLowerCase(Locale.US).endsWith(".conf")) continue;
                    ByteArrayOutputStream isi = new ByteArrayOutputStream();
                    while ((n = zip.read(buf)) > 0) {
                        isi.write(buf, 0, n);
                        if (isi.size() > 1024 * 1024) break;
                    }
                    if (simpan(ctx, entri.getName(), isi.toByteArray())) masuk++;
                }
            } else {
                String nama = "config";
                try (android.database.Cursor c = ctx.getContentResolver().query(
                        uri, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                        if (idx >= 0) nama = c.getString(idx);
                    }
                } catch (Exception ignored) { }
                if (simpan(ctx, nama, data)) masuk++;
            }
        } catch (Exception e) {
            return masuk;
        }
        return masuk;
    }
}
