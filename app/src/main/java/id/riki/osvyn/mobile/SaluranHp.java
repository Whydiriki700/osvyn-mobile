package id.riki.osvyn.mobile;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import javax.net.ssl.SSLSocketFactory;

/**
 * Saluran WebSocket persisten HP-Hub (paired device tahap 4):
 * menggantikan polling denyut/ambil LayananJembatan (15 detik)
 * dan polling daftar percakapan BridgePoller (20 detik).
 *
 * Protokolnya persis rancangan tahap 2: GET /v1/hp/ws dengan
 * Bearer Bridge + kunci perangkat di header (tidak pernah di
 * URL), bingkai JSON beramplop {jenis, id, muatan}. Hub
 * mendorong perintah dan keadaan; HP mengirim hasil,
 * notifikasi, sms, klip, persetujuan, dan detak jantung.
 * Bingkai bridge adalah siaran identitas perubahan ruang yang
 * sama dengan kanal /v1/ws Desktop (tanpa isi pesan): HP
 * menyemak daftar percakapan sekali saat bingkai itu tiba.
 *
 * Klien WebSocket ditulis di sini di atas java.net.Socket
 * (tanpa dependensi baru): jabat tangan HTTP Upgrade, bingkai
 * teks termasking sisi klien, ping dijawab pong, fragmentasi
 * digabung. Sambung ulang berjenjang 1/2/5/10/20/30 detik;
 * penolakan 401/403 (token salah atau perangkat dicabut dari
 * Hub) menghentikan sambung ulang dan dilaporkan ke pendengar,
 * bukan dihantam berulang. Detak jantung HP tiap 20 detik;
 * saluran yang diam lebih dari 75 detik ditutup dan disambung
 * ulang bersih.
 */
public final class SaluranHp {

    public interface Pendengar {
        void perintah(JSONObject muatan);

        void keadaan(JSONObject muatan);

        void bridge(JSONObject muatan);

        void tersambung();

        /** ditolak=true: 401/403, sambung ulang berhenti. */
        void terputus(boolean ditolak);
    }

    private static final long[] JEDA_SAMBUNG_MS = {1000, 2000, 5000, 10000, 20000, 30000};
    private static final long DETAK_MS = 20000;
    private static final long DIAM_MAKS_MS = 75000;
    private static final int BATAS_BINGKAI = 1024 * 1024;

    private static volatile boolean jalan = false;
    private static volatile Socket soket;
    private static volatile OutputStream keluar;
    private static final Object kunciTulis = new Object();
    private static final ConcurrentHashMap<String, CountDownLatch> menungguAkui =
            new ConcurrentHashMap<>();
    private static final AtomicLong seqBingkai = new AtomicLong(0);
    private static Thread utas;
    private static ExecutorService pelaksanaPerintah;

    private SaluranHp() {
    }

    public static synchronized void mulai(Context ctx, Pendengar pendengar) {
        if (jalan) return;
        jalan = true;
        final Context app = ctx.getApplicationContext();
        pelaksanaPerintah = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "saluran-hp-perintah");
            t.setDaemon(true);
            return t;
        });
        utas = new Thread(() -> putaran(app, pendengar), "saluran-hp");
        utas.setDaemon(true);
        utas.start();
    }

    public static synchronized void berhenti() {
        jalan = false;
        tutupSoket();
        if (utas != null) utas.interrupt();
        utas = null;
        if (pelaksanaPerintah != null) pelaksanaPerintah.shutdownNow();
        pelaksanaPerintah = null;
    }

    public static boolean hidup() {
        Socket s = soket;
        return jalan && s != null && s.isConnected() && !s.isClosed();
    }

    /** Kirim satu bingkai; false bila saluran tidak hidup. */
    public static boolean kirim(String jenis, long id, JSONObject muatan) {
        OutputStream os = keluar;
        if (!hidup() || os == null) return false;
        try {
            JSONObject b = new JSONObject();
            b.put("jenis", jenis);
            b.put("id", id);
            b.put("muatan", muatan == null ? new JSONObject() : muatan);
            tulisBingkai(os, 0x1, b.toString().getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            tutupSoket();
            return false;
        }
    }

    /**
     * Kirim dan tunggu bingkai akui Hub untuk jenis+id ini.
     * Dipakai hasil perintah: tanpa akui, pemanggil jatuh ke
     * HTTP lama (idempoten untuk hasil).
     */
    public static boolean kirimTungguAkui(String jenis, long id, JSONObject muatan,
                                          long batasMs) {
        String kunci = jenis + ":" + id;
        CountDownLatch kait = new CountDownLatch(1);
        menungguAkui.put(kunci, kait);
        try {
            if (!kirim(jenis, id, muatan)) return false;
            return kait.await(batasMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            menungguAkui.remove(kunci, kait);
        }
    }

    public static long idBingkaiBaru() {
        return seqBingkai.incrementAndGet();
    }

    private static void putaran(Context ctx, Pendengar pendengar) {
        int percobaan = 0;
        while (jalan) {
            boolean ditolak = false;
            try {
                sambungDanLayani(ctx, pendengar);
                percobaan = 0;
            } catch (DitolakException e) {
                ditolak = true;
            } catch (Exception ignored) {
                // Hub mati / Tailscale putus / soket reset:
                // sambung ulang berjenjang di bawah.
            } finally {
                tutupSoket();
            }
            if (!jalan) return;
            pendengar.terputus(ditolak);
            if (ditolak) {
                // Dicabut atau token salah: berhenti menghantam
                // Hub. Pasangan ulang memulai layanan lagi.
                jalan = false;
                return;
            }
            long jeda = JEDA_SAMBUNG_MS[Math.min(percobaan, JEDA_SAMBUNG_MS.length - 1)];
            percobaan++;
            try {
                Thread.sleep(jeda);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static final class DitolakException extends Exception {
    }

    private static void sambungDanLayani(Context ctx, Pendengar pendengar)
            throws Exception {
        URI uri = new URI(JembatanKlien.alamat(ctx));
        boolean tls = "https".equalsIgnoreCase(uri.getScheme())
                || "wss".equalsIgnoreCase(uri.getScheme());
        String host = uri.getHost();
        if (host == null) throw new IOException("alamat Hub tidak terbaca");
        int port = uri.getPort() > 0 ? uri.getPort() : (tls ? 443 : 80);
        Socket s = tls
                ? SSLSocketFactory.getDefault().createSocket()
                : new Socket();
        s.connect(new InetSocketAddress(host, port), 10000);
        s.setTcpNoDelay(true);
        s.setSoTimeout(5000);
        soket = s;
        InputStream masuk = new BufferedInputStream(s.getInputStream());
        OutputStream os = s.getOutputStream();

        byte[] acak = new byte[16];
        new SecureRandom().nextBytes(acak);
        StringBuilder req = new StringBuilder();
        req.append("GET /v1/hp/ws HTTP/1.1\r\n");
        req.append("Host: ").append(host).append(':').append(port).append("\r\n");
        req.append("Upgrade: websocket\r\n");
        req.append("Connection: Upgrade\r\n");
        req.append("Sec-WebSocket-Version: 13\r\n");
        req.append("Sec-WebSocket-Key: ")
                .append(Base64.encodeToString(acak, Base64.NO_WRAP)).append("\r\n");
        String tb = JembatanKlien.pref(ctx).getString("token_bridge", "");
        if (tb != null && !tb.isEmpty()) {
            req.append("Authorization: Bearer ").append(tb).append("\r\n");
        }
        String idAlat = JembatanKlien.idAlat(ctx);
        String kunciAlat = JembatanKlien.kunciAlat(ctx);
        if (!idAlat.isEmpty() && !kunciAlat.isEmpty()) {
            req.append("X-Osvyn-Device-Id: ").append(idAlat).append("\r\n");
            req.append("X-Osvyn-Device-Key: ").append(kunciAlat).append("\r\n");
        } else if (!JembatanKlien.tokenAlat(ctx).isEmpty()) {
            // Transisi migrasi: pasangan lama tanpa kunci registri.
            req.append("X-Osvyn-Device-Token: ")
                    .append(JembatanKlien.tokenAlat(ctx)).append("\r\n");
        }
        req.append("\r\n");
        os.write(req.toString().getBytes(StandardCharsets.UTF_8));
        os.flush();

        String kepala = bacaKepala(masuk);
        String barisPertama = kepala.split("\r\n", 2)[0];
        if (!barisPertama.contains(" 101")) {
            if (barisPertama.contains(" 401") || barisPertama.contains(" 403")) {
                throw new DitolakException();
            }
            throw new IOException("jabat tangan ditolak: " + barisPertama);
        }
        keluar = os;
        pendengar.tersambung();

        final long[] terakhirMasuk = {System.currentTimeMillis()};
        Thread detak = new Thread(() -> {
            while (jalan && soket == s && !s.isClosed()) {
                try {
                    Thread.sleep(DETAK_MS);
                } catch (InterruptedException e) {
                    return;
                }
                if (soket != s || s.isClosed()) return;
                try {
                    JSONObject m = new JSONObject();
                    m.put("battery", baterai(ctx));
                    m.put("version", JembatanKlien.versiApp(ctx));
                    if (!kirim("detak", idBingkaiBaru(), m)) return;
                } catch (Exception ignored) {
                    return;
                }
            }
        }, "saluran-hp-detak");
        detak.setDaemon(true);
        detak.start();
        try {
            bacaBingkai(masuk, os, pendengar, terakhirMasuk);
        } finally {
            detak.interrupt();
            keluar = null;
        }
    }

    private static String bacaKepala(InputStream masuk) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int cocok = 0;
        byte[] akhir = {'\r', '\n', '\r', '\n'};
        long batas = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < batas) {
            int b;
            try {
                b = masuk.read();
            } catch (java.net.SocketTimeoutException e) {
                continue;
            }
            if (b < 0) break;
            buf.write(b);
            if (buf.size() > 65536) throw new IOException("kepala balasan terlalu besar");
            cocok = (b == akhir[cocok]) ? cocok + 1 : (b == '\r' ? 1 : 0);
            if (cocok == 4) break;
        }
        return buf.toString(StandardCharsets.UTF_8.name());
    }

    private static void bacaBingkai(InputStream masuk, OutputStream os,
                                    Pendengar pendengar, long[] terakhirMasuk)
            throws Exception {
        ByteArrayOutputStream fragmen = null;
        while (jalan) {
            int b0;
            try {
                b0 = masuk.read();
            } catch (java.net.SocketTimeoutException e) {
                if (System.currentTimeMillis() - terakhirMasuk[0] > DIAM_MAKS_MS) {
                    throw new IOException("saluran diam terlalu lama");
                }
                continue;
            }
            if (b0 < 0) return;
            terakhirMasuk[0] = System.currentTimeMillis();
            boolean fin = (b0 & 0x80) != 0;
            int opcode = b0 & 0x0F;
            int b1 = bacaPasti(masuk);
            boolean termasking = (b1 & 0x80) != 0;
            long panjang = b1 & 0x7F;
            if (panjang == 126) {
                panjang = ((long) bacaPasti(masuk) << 8) | bacaPasti(masuk);
            } else if (panjang == 127) {
                panjang = 0;
                for (int i = 0; i < 8; i++) {
                    panjang = (panjang << 8) | bacaPasti(masuk);
                }
            }
            if (panjang < 0 || panjang > BATAS_BINGKAI) {
                throw new IOException("bingkai terlalu besar: " + panjang);
            }
            byte[] mask = new byte[4];
            if (termasking) {
                for (int i = 0; i < 4; i++) mask[i] = (byte) bacaPasti(masuk);
            }
            byte[] muatan = new byte[(int) panjang];
            int terbaca = 0;
            while (terbaca < muatan.length) {
                int n = masuk.read(muatan, terbaca, muatan.length - terbaca);
                if (n < 0) return;
                terbaca += n;
            }
            if (termasking) {
                for (int i = 0; i < muatan.length; i++) {
                    muatan[i] = (byte) (muatan[i] ^ mask[i % 4]);
                }
            }
            switch (opcode) {
                case 0x8: // close
                    return;
                case 0x9: // ping -> pong
                    tulisBingkai(os, 0xA, muatan);
                    break;
                case 0xA: // pong
                    break;
                case 0x1: // text
                case 0x2: // binary (diperlakukan sebagai teks JSON)
                case 0x0: { // continuation
                    if (opcode != 0x0) fragmen = new ByteArrayOutputStream();
                    if (fragmen == null) fragmen = new ByteArrayOutputStream();
                    fragmen.write(muatan);
                    if (fin) {
                        String teks = fragmen.toString(StandardCharsets.UTF_8.name());
                        fragmen = null;
                        tanganiTeks(teks, pendengar);
                    }
                    break;
                }
                default:
                    break;
            }
        }
    }

    private static int bacaPasti(InputStream masuk) throws IOException {
        int b = masuk.read();
        if (b < 0) throw new IOException("soket tertutup di tengah bingkai");
        return b;
    }

    private static void tanganiTeks(String teks, Pendengar pendengar) {
        try {
            JSONObject v = new JSONObject(teks);
            String jenis = v.optString("jenis", "");
            JSONObject muatan = v.optJSONObject("muatan");
            if (muatan == null) muatan = new JSONObject();
            switch (jenis) {
                case "perintah": {
                    final JSONObject m = muatan;
                    ExecutorService ex = pelaksanaPerintah;
                    if (ex != null) ex.execute(() -> pendengar.perintah(m));
                    else pendengar.perintah(m);
                    break;
                }
                case "keadaan":
                    pendengar.keadaan(muatan);
                    break;
                case "bridge":
                    pendengar.bridge(muatan);
                    break;
                case "akui": {
                    String kunci = muatan.optString("untuk", "") + ":" + v.optLong("id");
                    CountDownLatch kait = menungguAkui.get(kunci);
                    if (kait != null) kait.countDown();
                    break;
                }
                default:
                    // sambung, detak balasan, galat: tidak ada
                    // tindakan permukaan; galat diikuti penutupan
                    // soket oleh Hub.
                    break;
            }
        } catch (Exception ignored) {
            // Bingkai tak terbaca tidak menjatuhkan saluran.
        }
    }

    /** Tulis satu bingkai klien termasking (wajib RFC 6455). */
    private static void tulisBingkai(OutputStream os, int opcode, byte[] muatan)
            throws IOException {
        byte[] mask = new byte[4];
        new SecureRandom().nextBytes(mask);
        synchronized (kunciTulis) {
            ByteArrayOutputStream kepala = new ByteArrayOutputStream();
            kepala.write(0x80 | opcode);
            if (muatan.length < 126) {
                kepala.write(0x80 | muatan.length);
            } else if (muatan.length <= 0xFFFF) {
                kepala.write(0x80 | 126);
                kepala.write((muatan.length >> 8) & 0xFF);
                kepala.write(muatan.length & 0xFF);
            } else {
                kepala.write(0x80 | 127);
                long n = muatan.length;
                for (int i = 7; i >= 0; i--) {
                    kepala.write((int) ((n >> (8 * i)) & 0xFF));
                }
            }
            kepala.write(mask);
            os.write(kepala.toByteArray());
            byte[] termasking = new byte[muatan.length];
            for (int i = 0; i < muatan.length; i++) {
                termasking[i] = (byte) (muatan[i] ^ mask[i % 4]);
            }
            os.write(termasking);
            os.flush();
        }
    }

    private static void tutupSoket() {
        Socket s = soket;
        soket = null;
        keluar = null;
        if (s != null) {
            try {
                s.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static int baterai(Context ctx) {
        try {
            Intent b = ctx.registerReceiver(null,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b != null) {
                int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int skala = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && skala > 0) return Math.round(100f * level / skala);
            }
        } catch (Exception ignored) {
        }
        return -1;
    }
}
