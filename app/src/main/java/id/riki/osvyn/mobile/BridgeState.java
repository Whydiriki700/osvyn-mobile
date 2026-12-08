package id.riki.osvyn.mobile;

import android.content.Context;

import org.json.JSONArray;

/**
 * Preferences of the 1.8.0 Hub-parity surfaces (theme choice,
 * message-notification behaviour, the Settings account list), stored
 * in the shared HubState file so the main process and the bridge
 * service read the same values. Keys are namespaced; nothing here
 * touches the pre-1.8.0 keys.
 */
public final class BridgeState {

    private BridgeState() {
    }

    // ---------- theme ----------

    /**
     * Raw stored value. Since 1.8.2 the value space is Ui's
     * (1 = HITAM, 2 = PUTIH, 3 = KRIM) once tema.versi = 2 is
     * stored; before that it is the 1.8.0 space (0 = follow the
     * phone, 1 = Gelap, 2 = Terang). Readers must go through
     * Ui.tema(), which migrates first; only Ui and the migration
     * read this raw getter.
     */
    public static int temaPilihan(Context ctx) {
        return HubState.getInt(ctx, "tema.pilihan", 0);
    }

    /** Writes a new-space theme value plus the version marker in
     *  one synchronous commit (HubState writes are atomic). */
    public static void setTemaPilihan(Context ctx, int v) {
        HubState.setBanyak(ctx,
                "tema.pilihan", String.valueOf(v),
                "tema.versi", "2");
    }

    // ---------- message notifications (Master, 3 Dec 2026) ----------
    // Default: every incoming Bridge message SOUNDS. The user may
    // mute globally or per conversation; both switches live here and
    // the Settings screen and the chat room header write the same
    // keys, so the two surfaces can never disagree.

    public static boolean bunyiPesan(Context ctx) {
        return !"0".equals(HubState.get(ctx, "notif.bunyi", "1"));
    }

    public static void setBunyiPesan(Context ctx, boolean on) {
        HubState.set(ctx, "notif.bunyi", on ? "1" : "0");
    }

    public static boolean pratinjauPesan(Context ctx) {
        return !"0".equals(HubState.get(ctx, "notif.pratinjau", "1"));
    }

    public static void setPratinjauPesan(Context ctx, boolean on) {
        HubState.set(ctx, "notif.pratinjau", on ? "1" : "0");
    }

    public static boolean bisuGlobal(Context ctx) {
        return "1".equals(HubState.get(ctx, "notif.bisu.global", "0"));
    }

    public static void setBisuGlobal(Context ctx, boolean bisu) {
        HubState.set(ctx, "notif.bisu.global", bisu ? "1" : "0");
    }

    public static boolean bisuPercakapan(Context ctx, int convId) {
        return "1".equals(HubState.get(ctx, "notif.bisu.conv." + convId, "0"));
    }

    public static void setBisuPercakapan(Context ctx, int convId, boolean bisu) {
        HubState.set(ctx, "notif.bisu.conv." + convId, bisu ? "1" : "0");
    }

    /** True when an incoming message in this conversation must stay silent. */
    public static boolean senyap(Context ctx, int convId) {
        return !bunyiPesan(ctx) || bisuGlobal(ctx) || bisuPercakapan(ctx, convId);
    }

    // ---------- poller bookkeeping (written by BridgePoller) ----------

    /** Last seen history length per conversation, for new-message detection. */
    public static int terlihatTerakhir(Context ctx, int convId) {
        return HubState.getInt(ctx, "notif.lihat." + convId, -1);
    }

    public static void setTerlihatTerakhir(Context ctx, int convId, int n) {
        HubState.set(ctx, "notif.lihat." + convId, String.valueOf(n));
    }

    // ---------- Settings account list ----------
    // The Settings Akun group (Master, 3 Dec 2026): the user records
    // the email / other accounts that belong to this installation.
    // Stored as a JSON array of strings in one HubState value.

    public static JSONArray akunList(Context ctx) {
        try {
            return new JSONArray(HubState.get(ctx, "akun.list", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void akunTambah(Context ctx, String akun) {
        JSONArray a = akunList(ctx);
        a.put(akun);
        HubState.set(ctx, "akun.list", a.toString());
    }

    public static void akunHapus(Context ctx, int index) {
        JSONArray a = akunList(ctx);
        JSONArray b = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            if (i != index) b.put(a.optString(i));
        }
        HubState.set(ctx, "akun.list", b.toString());
    }
}
