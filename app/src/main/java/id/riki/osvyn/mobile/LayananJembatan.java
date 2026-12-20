package id.riki.osvyn.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Vibrator;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Layanan latar jembatan HP (0.7.24, butir 13): foreground
 * service dengan notifikasi menetap yang JUJUR terlihat di
 * bilah notifikasi Android selama jembatan hidup, sesuai
 * syarat daftar kerja. Paired device tahap 4: perintah Hub
 * tiba sebagai dorongan saluran WebSocket persisten
 * /v1/hp/ws (SaluranHp), bukan denyut/ambil berkala 15 detik.
 * Jalur HTTP lama hanya cadangan satu putaran bila saluran
 * gagal tersambung tiga kali berturut (Hub lama tanpa
 * endpoint saluran). Mengeksekusi lima teknologi pembeda
 * (notifikasi dua arah berjalan lewat PendengarNotifikasi,
 * mata agen lewat aktivitas foto/layar, makro urutan
 * perintah, papan klip + berkas, SMS daftar putih lewat
 * PenerimaSms), dan berhenti total saat saklar mati Hub
 * aktif. Hanya berjalan di edisi Master yang terpasang.
 */
public class LayananJembatan extends Service {

    private static final String SALURAN = "jembatan_hp";
    private static final int ID_NOTIF = 77;
    private volatile boolean jalan = false;
    private volatile int gagalSambung = 0;

    public static void mulai(Context ctx) {
        if (!JembatanKlien.suiteJembatan()) return;
        Intent i = new Intent(ctx, LayananJembatan.class);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    public static void berhenti(Context ctx) {
        ctx.stopService(new Intent(ctx, LayananJembatan.class));
    }

    public static boolean sedangJalan(Context ctx) {
        return JembatanKlien.pref(ctx).getBoolean("layanan_jalan", false);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel(SALURAN,
                    "Jembatan HP Osvyn", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Status koneksi jembatan HP ke Hub di PC Master");
            nm.createNotificationChannel(ch);
        }
    }

    private Notification notif(String teks) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, SALURAN)
                : new Notification.Builder(this);
        return b.setContentTitle("Jembatan HP Osvyn")
                .setContentText(teks)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!JembatanKlien.suiteJembatan() || !JembatanKlien.terpasang(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(ID_NOTIF, notif("Menyambung ke Hub lewat saluran persisten."));
        JembatanKlien.pref(this).edit().putBoolean("layanan_jalan", true).apply();
        if (!jalan) {
            jalan = true;
            SaluranHp.mulai(this, pendengarSaluran);
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        jalan = false;
        SaluranHp.berhenti();
        JembatanKlien.pref(this).edit().putBoolean("layanan_jalan", false).apply();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private int baterai() {
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent b = registerReceiver(null, f);
            if (b != null) {
                int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int skala = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && skala > 0) return Math.round(100f * level / skala);
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    // Pendengar saluran persisten (tahap 4): perintah dan
    // keadaan didorong Hub, bingkai bridge memicu semak
    // percakapan sekali. Tidak ada putaran berkala di sini.
    private final SaluranHp.Pendengar pendengarSaluran = new SaluranHp.Pendengar() {
        @Override
        public void perintah(JSONObject muatan) {
            jalankan(muatan);
        }

        @Override
        public void keadaan(JSONObject muatan) {
            try {
                JSONArray diputus = muatan.optJSONArray("persetujuan_diputus");
                if (diputus != null) {
                    for (int i = 0; i < diputus.length(); i++) {
                        JembatanKlien.akuiPersetujuan(LayananJembatan.this,
                                diputus.getJSONObject(i).optLong("id"));
                    }
                }
                if (muatan.optBoolean("mati", false)) {
                    NotificationManager nm = (NotificationManager)
                            getSystemService(NOTIFICATION_SERVICE);
                    if (nm != null) nm.notify(ID_NOTIF, notif(
                            "Dimatikan dari Hub (saklar mati total). Tidak ada perintah yang dijalankan."));
                }
            } catch (Exception ignored) {
            }
        }

        @Override
        public void bridge(JSONObject muatan) {
            // Identitas perubahan ruang saja; isi ditarik
            // semak sekali ini, bukan polling berkala.
            BridgePoller.semakSekarang(LayananJembatan.this);
        }

        @Override
        public void tersambung() {
            gagalSambung = 0;
            NotificationManager nm = (NotificationManager)
                    getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(ID_NOTIF, notif(
                    "Terhubung ke Hub lewat saluran persisten. Perintah diterima seketika."));
            // Benih + kejar ketinggalan percakapan sekali.
            BridgePoller.semakSekarang(LayananJembatan.this);
        }

        @Override
        public void terputus(boolean ditolak) {
            NotificationManager nm = (NotificationManager)
                    getSystemService(NOTIFICATION_SERVICE);
            if (ditolak) {
                if (nm != null) nm.notify(ID_NOTIF, notif(
                        "Terputus dari Hub: perangkat dicabut atau token tidak dikenal. Pasangkan ulang dari Hub."));
                return;
            }
            if (nm != null) nm.notify(ID_NOTIF, notif(
                    "Saluran ke Hub terputus, menyambung ulang."));
            // Cadangan Hub lama: tiga kegagalan sambung
            // berturut menjalankan SATU putaran denyut+ambil
            // HTTP lama, lalu saluran dicoba lagi oleh
            // sambung ulang SaluranHp. Saat saluran hidup,
            // tidak ada polling sama sekali.
            if (++gagalSambung >= 3) {
                gagalSambung = 0;
                Thread t = new Thread(LayananJembatan.this::putaranCadangan,
                        "jembatan-cadangan");
                t.setDaemon(true);
                t.start();
            }
        }
    };

    /** Satu putaran jalur lama (denyut + ambil), hanya sebagai
     *  cadangan saat saluran persisten tidak bisa tersambung. */
    private void putaranCadangan() {
        try {
            JSONObject d = JembatanKlien.denyut(this, baterai());
            if (d == null || d.optBoolean("mati", false)) return;
            JSONArray perintah = JembatanKlien.ambilPerintah(this);
            if (perintah != null) {
                for (int i = 0; i < perintah.length(); i++) {
                    jalankan(perintah.getJSONObject(i));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void jalankan(JSONObject p) {
        long id = p.optLong("id");
        String jenis = p.optString("jenis", "");
        JSONObject payload = p.optJSONObject("payload");
        if (payload == null) payload = new JSONObject();
        try {
            switch (jenis) {
                case "getar": {
                    Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                    if (v != null) v.vibrate(300);
                    JembatanKlien.hasil(this, id, true, "HP bergetar 300ms");
                    break;
                }
                case "buka_url": {
                    String url = payload.optString("url", "");
                    if (url.isEmpty()) {
                        JembatanKlien.hasil(this, id, false, "url kosong");
                    } else {
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                        JembatanKlien.hasil(this, id, true, "membuka " + url);
                    }
                    break;
                }
                case "klip_baca": {
                    String teks = bacaKlip();
                    if (teks == null) JembatanKlien.hasil(this, id, false, "papan klip kosong atau tidak terbaca");
                    else {
                        JSONObject b = new JSONObject();
                        b.put("text", teks);
                        JembatanKlien.post(this, "/v1/hp/klip", b);
                        JembatanKlien.hasil(this, id, true, "klip terkirim ke Hub (" + teks.length() + " karakter)");
                    }
                    break;
                }
                case "klip_tulis": {
                    String teks = payload.optString("teks", payload.optString("text", ""));
                    boolean ok = tulisKlip(teks);
                    JembatanKlien.hasil(this, id, ok, ok ? "klip HP diperbarui dari Hub" : "gagal menulis klip");
                    break;
                }
                case "foto": {
                    Intent i = new Intent(this, AmbilFotoActivity.class);
                    i.putExtra("id", id);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    break; // hasil dilaporkan aktivitas foto
                }
                case "layar": {
                    Intent i = new Intent(this, AmbilLayarActivity.class);
                    i.putExtra("id", id);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    break; // hasil dilaporkan aktivitas layar
                }
                case "lokasi": {
                    // Paired device tahap 5: lokasi hanya bila izin
                    // Android diberikan; tanpa izin gagal jujur,
                    // tidak mengarang koordinat.
                    if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED
                        && checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        JembatanKlien.hasil(this, id, false,
                            "izin lokasi Android belum diberikan");
                        break;
                    }
                    LocationManager lm = (LocationManager)
                        getSystemService(LOCATION_SERVICE);
                    Location terbaik = null;
                    if (lm != null) {
                        for (String penyedia : lm.getProviders(true)) {
                            try {
                                Location l = lm.getLastKnownLocation(penyedia);
                                if (l != null && (terbaik == null
                                        || l.getTime() > terbaik.getTime())) {
                                    terbaik = l;
                                }
                            } catch (SecurityException ignored) {
                            }
                        }
                    }
                    if (terbaik == null) {
                        JembatanKlien.hasil(this, id, false,
                            "lokasi terakhir tidak tersedia");
                    } else {
                        JembatanKlien.hasil(this, id, true,
                            "lokasi " + terbaik.getLatitude() + ","
                            + terbaik.getLongitude()
                            + " akurasi " + Math.round(terbaik.getAccuracy())
                            + "m waktu " + terbaik.getTime());
                    }
                    break;
                }
                case "makro": {
                    JSONArray langkah = payload.optJSONArray("langkah");
                    if (langkah == null) {
                        JembatanKlien.hasil(this, id, false, "makro tanpa langkah");
                    } else {
                        for (int i = 0; i < langkah.length(); i++) {
                            JSONObject l = langkah.getJSONObject(i);
                            JSONObject sub = new JSONObject();
                            sub.put("id", -1);
                            sub.put("jenis", l.optString("jenis", ""));
                            sub.put("payload", l.optJSONObject("payload") != null ? l.optJSONObject("payload") : new JSONObject());
                            if (!"makro".equals(sub.optString("jenis"))) jalankan(sub);
                        }
                        JembatanKlien.hasil(this, id, true, "makro selesai: " + langkah.length() + " langkah");
                    }
                    break;
                }
                default:
                    if (id > 0) JembatanKlien.hasil(this, id, false, "jenis perintah tidak dikenal: " + jenis);
            }
        } catch (Exception e) {
            if (id > 0) JembatanKlien.hasil(this, id, false, "galat: " + e.getMessage());
        }
    }

    private String bacaKlip() {
        final String[] hasil = new String[1];
        final CountDownLatch kait = new CountDownLatch(1);
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip()) {
                    ClipData cd = cm.getPrimaryClip();
                    if (cd != null && cd.getItemCount() > 0) {
                        CharSequence t = cd.getItemAt(0).coerceToText(this);
                        if (t != null) hasil[0] = t.toString();
                    }
                }
            } catch (Exception ignored) {
            }
            kait.countDown();
        });
        try {
            kait.await(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        return hasil[0];
    }

    private boolean tulisKlip(final String teks) {
        final boolean[] ok = new boolean[1];
        final CountDownLatch kait = new CountDownLatch(1);
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("osvyn", teks));
                    ok[0] = true;
                }
            } catch (Exception ignored) {
            }
            kait.countDown();
        });
        try {
            kait.await(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        return ok[0];
    }
}
