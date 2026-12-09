package id.riki.osvyn.mobile;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Jembatan HP (0.7.24): klien sisi HP untuk konektor Mobile
 * edisi Master. Berbicara ke Osvyn Bridge API di PC Master
 * lewat Tailscale dengan dua lapis token: token Bridge
 * (Bearer) + token perangkat sekali pasang dari kode pasangan
 * Hub. Semua fungsi di kelas ini tidak melakukan apa pun pada
 * edisi User: gerbangnya ProfileStore.MAX_PROFILES <= 0, pola
 * yang sama dengan penanda edisi Master yang sudah ada.
 */
public class JembatanKlien {

    public static final String ALAMAT_BAWAAN = "http://100.124.140.51:8791";

    public static boolean edisiMaster() {
        return ProfileStore.MAX_PROFILES <= 0;
    }

    public static SharedPreferences pref(Context ctx) {
        return ctx.getSharedPreferences("jembatan", Context.MODE_PRIVATE);
    }

    public static String alamat(Context ctx) {
        String a = pref(ctx).getString("alamat", ALAMAT_BAWAAN);
        if (a == null || a.trim().isEmpty()) return ALAMAT_BAWAAN;
        a = a.trim();
        while (a.endsWith("/")) a = a.substring(0, a.length() - 1);
        return a;
    }

    public static String tokenAlat(Context ctx) {
        return pref(ctx).getString("token_alat", "");
    }

    public static boolean terpasang(Context ctx) {
        return !tokenAlat(ctx).isEmpty();
    }

    public static String versiApp(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    /** POST JSON ke Bridge; mengembalikan objek balasan atau null. */
    public static JSONObject post(Context ctx, String jalur, JSONObject badan) {
        int[] status = new int[1];
        return postRinci(ctx, jalur, badan, status);
    }

    /** Sama seperti post(), tetapi status HTTP terakhir ditulis ke
     *  statusOut[0] (0 bila permintaan tidak pernah sampai: alamat
     *  tidak terjangkau, Tailscale mati, atau Hub tidak berjalan). */
    public static JSONObject postRinci(Context ctx, String jalur, JSONObject badan, int[] statusOut) {
        HttpURLConnection conn = null;
        statusOut[0] = 0;
        try {
            URL url = new URL(alamat(ctx) + jalur);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            String tb = pref(ctx).getString("token_bridge", "");
            if (!tb.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + tb);
            String ta = tokenAlat(ctx);
            if (!ta.isEmpty() && !badan.has("device_token")) {
                badan.put("device_token", ta);
            }
            byte[] kirim = badan.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream os = conn.getOutputStream();
            os.write(kirim);
            os.close();
            int kode = conn.getResponseCode();
            statusOut[0] = kode;
            InputStream is = kode >= 200 && kode < 300 ? conn.getInputStream() : conn.getErrorStream();
            if (is == null) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String baris;
            while ((baris = br.readLine()) != null) sb.append(baris);
            br.close();
            return new JSONObject(sb.toString());
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** GET JSON dari Bridge dengan token yang sama seperti post();
     *  dipakai permukaan Chat/Aktivitas 1.8.0 (daftar percakapan,
     *  daftar profil, info). Mengembalikan objek balasan atau null. */
    public static JSONObject get(Context ctx, String jalur) {
        return get(ctx, jalur, 10000, 20000);
    }

    /** get() dengan batas waktu tersurat. Permukaan daftar memakai
     *  batas pendek (4/8 detik) supaya kegagalan tampil dalam
     *  hitungan detik, bukan layar kosong belasan detik: pelajaran
     *  gerbang perangkat 1.8.0, 3 Des 2026, daftar Chat tampil
     *  kosong total tanpa satu pun pesan selama pengambilan
     *  pertama menggantung.
     *
     *  Hardening muat (tahap antrean Mobile, perintah Master
     *  2026-12-09): satu kegagalan sesaat (timeout, reset, jalur
     *  Tailscale tersendat) tidak lagi langsung menjadi keadaan
     *  galat di layar. GET bersifat idempoten, jadi dicoba sampai
     *  3 kali dengan jeda berjenjang 500/1200 ms di antara
     *  percobaan. Balasan HTTP galat (mis. 404 {"error":...})
     *  diperlakukan sebagai kegagalan (null), BUKAN sebagai objek
     *  hasil: sebelumnya payload galat lolos sebagai ruang valid
     *  dan merender ruang kosong. POST tidak disentuh: pengiriman
     *  tidak boleh diulang buta (risiko pesan ganda). */
    public static JSONObject get(Context ctx, String jalur,
                                 int sambungMs, int bacaMs) {
        long[] jeda = {500, 1200};
        for (int coba = 0; coba < 3; coba++) {
            JSONObject r = getSekali(ctx, jalur, sambungMs, bacaMs);
            if (r != null) return r;
            if (coba < jeda.length) {
                try {
                    Thread.sleep(jeda[coba]);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
        }
        return null;
    }

    /** Satu percobaan GET; null untuk semua bentuk kegagalan,
     *  termasuk status HTTP di luar 2xx. */
    private static JSONObject getSekali(Context ctx, String jalur,
                                        int sambungMs, int bacaMs) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(alamat(ctx) + jalur);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(sambungMs);
            conn.setReadTimeout(bacaMs);
            String tb = pref(ctx).getString("token_bridge", "");
            if (!tb.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + tb);
            int kode = conn.getResponseCode();
            if (kode < 200 || kode >= 300) {
                // Payload galat bukan hasil: buang isinya supaya
                // koneksi bersih, lalu laporkan kegagalan.
                InputStream es = conn.getErrorStream();
                if (es != null) es.close();
                return null;
            }
            InputStream is = conn.getInputStream();
            if (is == null) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String baris;
            while ((baris = br.readLine()) != null) sb.append(baris);
            br.close();
            return new JSONObject(sb.toString());
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    // Hasil pemasangan terpisah sebab (1.7.7): UI menampilkan pesan
    // yang berbeda untuk tiap sebab, bukan satu pesan untuk semua.
    public static final int PASANG_OK = 0;
    public static final int PASANG_TOKEN_KOSONG = 1;
    public static final int PASANG_TOKEN_SALAH = 2;
    public static final int PASANG_KODE_SALAH = 3;
    public static final int PASANG_KODE_KEDALUWARSA = 4;
    public static final int PASANG_TAK_TERJANGKAU = 5;
    public static final int PASANG_GAGAL_LAIN = 6;

    /** Tukar kode pasangan Hub menjadi token perangkat, dengan
     *  sebab kegagalan yang bisa dibedakan pemanggil. */
    public static int pasangRinci(Context ctx, String kode, String namaAlat) {
        String tb = pref(ctx).getString("token_bridge", "");
        if (tb == null || tb.trim().isEmpty()) return PASANG_TOKEN_KOSONG;
        try {
            JSONObject b = new JSONObject();
            b.put("code", kode.trim());
            b.put("name", namaAlat);
            b.put("version", versiApp(ctx));
            int[] status = new int[1];
            JSONObject r = postRinci(ctx, "/v1/hp/pasang", b, status);
            if (r != null && r.optBoolean("ok") && r.has("device_token")) {
                pref(ctx).edit().putString("token_alat", r.getString("device_token")).apply();
                return PASANG_OK;
            }
            if (status[0] == 0) return PASANG_TAK_TERJANGKAU;
            if (status[0] == 401) return PASANG_TOKEN_SALAH;
            String galat = r == null ? "" : r.optString("error", "");
            if (galat.contains("kedaluwarsa")) return PASANG_KODE_KEDALUWARSA;
            if (status[0] == 403 && galat.contains("salah")) return PASANG_KODE_SALAH;
            return PASANG_GAGAL_LAIN;
        } catch (Exception ignored) {
            return PASANG_GAGAL_LAIN;
        }
    }

    /** Tukar kode pasangan Hub menjadi token perangkat. */
    public static boolean pasang(Context ctx, String kode, String namaAlat) {
        return pasangRinci(ctx, kode, namaAlat) == PASANG_OK;
    }

    public static JSONObject denyut(Context ctx, int baterai) {
        try {
            JSONObject b = new JSONObject();
            b.put("battery", baterai);
            b.put("version", versiApp(ctx));
            return post(ctx, "/v1/hp/denyut", b);
        } catch (Exception e) {
            return null;
        }
    }

    public static JSONArray ambilPerintah(Context ctx) {
        JSONObject r = post(ctx, "/v1/hp/ambil", new JSONObject());
        if (r == null) return null;
        return r.optJSONArray("perintah");
    }

    public static void hasil(Context ctx, long id, boolean sukses, String teks) {
        try {
            JSONObject b = new JSONObject();
            b.put("id", id);
            b.put("status", sukses ? "selesai" : "gagal");
            b.put("result", teks == null ? "" : teks);
            post(ctx, "/v1/hp/hasil", b);
        } catch (Exception ignored) {
        }
    }

    public static void kirimNotifikasi(Context ctx, JSONArray items) {
        try {
            JSONObject b = new JSONObject();
            b.put("items", items);
            post(ctx, "/v1/hp/notifikasi", b);
        } catch (Exception ignored) {
        }
    }

    public static void kirimSms(Context ctx, String dari, String teks, long waktu) {
        try {
            JSONObject b = new JSONObject();
            b.put("from", dari);
            b.put("text", teks);
            b.put("time", waktu);
            post(ctx, "/v1/hp/sms", b);
        } catch (Exception ignored) {
        }
    }

    public static void kirimBerkas(Context ctx, String nama, String dataB64) {
        try {
            JSONObject b = new JSONObject();
            b.put("name", nama);
            b.put("data", dataB64);
            post(ctx, "/v1/hp/berkas", b);
        } catch (Exception ignored) {
        }
    }

    public static void akuiPersetujuan(Context ctx, long id) {
        try {
            JSONObject b = new JSONObject();
            b.put("id", id);
            post(ctx, "/v1/hp/persetujuan_ack", b);
        } catch (Exception ignored) {
        }
    }
}
