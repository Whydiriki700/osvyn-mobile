package id.riki.osvyn.mobile;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Incoming Bridge message notifications (1.8.0; Master's order,
 * 3 Dec 2026): while the phone bridge service runs, poll the PC
 * Bridge conversation list; a conversation that gains an entry
 * whose sender is not Master raises a SOUNDING notification by
 * default. Silence comes only from switches the user chose: the
 * global sound switch, the global mute, or the per-conversation
 * mute (BridgeState, shared with Settings and the chat room
 * header), plus the app's existing quiet-hours window, which posts
 * silently exactly like the watcher messages do. The first sight
 * of a conversation only seeds the counter, so nothing old ever
 * rings.
 */
public final class BridgePoller {

    private static Thread utas;
    private static volatile boolean jalan = false;

    private BridgePoller() {
    }

    public static synchronized void mulai(Context ctx) {
        if (jalan) return;
        jalan = true;
        final Context app = ctx.getApplicationContext();
        utas = new Thread(() -> putaran(app), "bridge-poller");
        utas.setDaemon(true);
        utas.start();
    }

    public static synchronized void berhenti() {
        jalan = false;
        if (utas != null) utas.interrupt();
        utas = null;
    }

    private static void putaran(Context ctx) {
        while (jalan) {
            try {
                if (JembatanKlien.terpasang(ctx)) semak(ctx);
            } catch (Exception ignored) {
                // A failed poll is silent; the next round retries.
            }
            try {
                Thread.sleep(20000);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static void semak(Context ctx) {
        JSONObject r = JembatanKlien.get(ctx, "/v1/conversations");
        if (r == null) return;
        JSONArray arr = r.optJSONArray("percakapan");
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject c = arr.optJSONObject(i);
            if (c == null) continue;
            int id = c.optInt("id");
            int n = c.optInt("entri");
            int terlihat = BridgeState.terlihatTerakhir(ctx, id);
            if (terlihat < 0) {
                BridgeState.setTerlihatTerakhir(ctx, id, n);
                continue;
            }
            if (n <= terlihat) {
                BridgeState.setTerlihatTerakhir(ctx, id, n);
                continue;
            }
            BridgeState.setTerlihatTerakhir(ctx, id, n);
            JSONObject cuplikan = c.optJSONObject("cuplikan");
            if (cuplikan == null) continue;
            if ("master".equals(cuplikan.optString("dari"))) continue;
            boolean grup = c.optBoolean("grup");
            String nama = grup ? c.optString("nama", "Grup")
                    : ("master".equals(c.optString("a"))
                            ? c.optString("b_nama") : c.optString("a_nama"));
            String lawan = grup ? "grup:" + id
                    : ("master".equals(c.optString("a")) ? c.optString("b") : c.optString("a"));
            boolean senyap = BridgeState.senyap(ctx, id) || HubState.quietNow(ctx);
            Notify.postBridgeMessage(ctx, id, nama, lawan, grup,
                    cuplikan.optString("teks", ""), senyap,
                    BridgeState.pratinjauPesan(ctx));
        }
    }
}
