package id.riki.osvyn.mobile;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Profile list persisted as profiles.json in the app files dir.
 * Only MainActivity (main process) writes it. Profile processes only read it,
 * fresh from disk on every launch, so no cross-process SharedPreferences.
 */
public final class ProfileStore {

    // Edition model, set per edition at build time. Two separate
    // build-time values (paid package architecture stage, Master's
    // decisions 9 Dec 2026, superseding the single-value model of
    // 1 Dec 2026 where MAX_PROFILES alone also identified the
    // edition):
    //   MAX_PROFILES  the profile cap. 0 or less is an explicit
    //                 NO-LIMIT sentinel: canAdd() never compares
    //                 the profile count against any cap then.
    //   BRIDGE_SUITE  whether the phone-to-Hub Bridge suite
    //                 (pairing, bridge service, notification and
    //                 SMS relays) exists in this build at all.
    // The three editions are: GRATIS = cap 3 + suite off;
    // BERBAYAR = cap 10 + suite on; MASTER = cap 0 + suite on.
    // The refusal lives in canAdd() so the Hub dialog and the
    // import path enforce the same number. The resting tree
    // values are the GRATIS edition's, the most restrictive, so
    // a build that forgets to set the edition fails safe.
    // SLOT_POOL is a separate mechanism: Android requires one
    // declared activity component per profile process, and the
    // build declares 200 of them (Profile1Activity..
    // Profile200Activity, generated stubs).
    public static final int MAX_PROFILES = 3;
    public static final boolean BRIDGE_SUITE = false;
    public static final int SLOT_POOL = 200;
    public static final String MUSE_URL = "https://muse.ai/";

    public static final class Profile {
        public final String id;
        public String name;
        public final int slot;   // owns one process + one WebView data dir
        public int color;  // index into COLORS
        public long opened;      // unix ms of last open, 0 = never opened
        public boolean pinned;   // pinned to the Hub's main deck (1.7.5)
        // 1.8.0 free profile customisation (Master, 3 Dec 2026): a
        // user-picked photo, stored as a file name inside the app's
        // profile_photos directory; "" keeps the letter avatar.
        public String photo = "";

        Profile(String id, String name, int slot, int color) {
            this.id = id;
            this.name = name;
            this.slot = slot;
            this.color = color;
            this.opened = 0;
            this.pinned = false;
        }

        Profile(String id, String name, int slot, int color, long opened) {
            this(id, name, slot, color, opened, false);
        }

        Profile(String id, String name, int slot, int color, long opened, boolean pinned) {
            this(id, name, slot, color, opened, pinned, "");
        }

        Profile(String id, String name, int slot, int color, long opened, boolean pinned,
                String photo) {
            this.id = id;
            this.name = name;
            this.slot = slot;
            this.color = color;
            this.opened = opened;
            this.pinned = pinned;
            this.photo = photo == null ? "" : photo;
        }
    }

    /** Hub avatar colours, copied from the desktop Hub (AURA palette). */
    public static final int[] AURA = {
            0xFF2B6FF2, 0xFF7C5CD6, 0xFF0E9F8A, 0xFFE08A1E, 0xFFD6577A,
            0xFF5B7A99, 0xFF2B6FF2, 0xFF7C5CD6, 0xFF0E9F8A, 0xFFE08A1E
    };

    public static final int[] COLORS = {
            0xFF15B3DA, 0xFFE67E22, 0xFF2ECC71, 0xFFE74C3C, 0xFF9B59B6,
            0xFFF1C40F, 0xFF1ABC9C, 0xFFE91E63, 0xFF95A5A6, 0xFF5D8AA8
    };

    private static File file(Context ctx) {
        return new File(ctx.getFilesDir(), "profiles.json");
    }

    public static synchronized List<Profile> load(Context ctx) {
        List<Profile> out = new ArrayList<>();
        File f = file(ctx);
        if (!f.exists()) return out;
        try {
            byte[] buf;
            try (FileInputStream in = new FileInputStream(f)) {
                // Read to EOF: a single read() is not guaranteed to
                // return the whole file.
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int n;
                while ((n = in.read(chunk)) != -1) bos.write(chunk, 0, n);
                buf = bos.toByteArray();
                if (buf.length == 0) return out;
            }
            JSONArray arr = new JSONArray(new String(buf, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Profile(
                        o.getString("id"),
                        o.getString("name"),
                        o.getInt("slot"),
                        o.optInt("color", 0),
                        o.optLong("opened", 0),
                        o.optBoolean("pinned", false),
                        o.optString("photo", "")));
            }
        } catch (Exception ignored) {
            // Corrupt file: return what was parsed rather than crash.
        }
        return out;
    }

    public static synchronized void save(Context ctx, List<Profile> profiles) {
        try {
            JSONArray arr = new JSONArray();
            for (Profile p : profiles) {
                JSONObject o = new JSONObject();
                o.put("id", p.id);
                o.put("name", p.name);
                o.put("slot", p.slot);
                o.put("color", p.color);
                o.put("opened", p.opened);
                o.put("pinned", p.pinned);
                o.put("photo", p.photo);
                arr.put(o);
            }
            // Atomic replace (1.4.3): write a temp file, then rename.
            // Writing profiles.json in place meant a kill mid-save left
            // a truncated file and the Hub came back with profiles
            // missing; a rename is atomic, so readers see the old list
            // or the new list, never half of one.
            File tmp = new File(ctx.getFilesDir(), "profiles.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
            File target = file(ctx);
            if (!tmp.renameTo(target)) {
                // Same-directory rename should not fail; fall back to a
                // direct write rather than losing the save entirely.
                try (FileOutputStream out = new FileOutputStream(target)) {
                    out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                }
                tmp.delete();
            }
        } catch (Exception ignored) {
        }
    }

    /** True while another profile may be created under MAX_PROFILES.
     *  A MAX_PROFILES of 0 or less means no profile cap at all (the
     *  Master edition): this returns true without any size comparison. */
    public static boolean canAdd(List<Profile> profiles) {
        return MAX_PROFILES <= 0 || profiles.size() < MAX_PROFILES;
    }

    /** Display name of this build's edition, derived from the two
     *  build-time edition values above (never stored separately). */
    public static String namaEdisi() {
        if (MAX_PROFILES <= 0) return "Edisi Master";
        return BRIDGE_SUITE ? "Osvyn Mobile" : "Edisi Gratis";
    }

    // Lisensi hidup di web saja (keputusan Master P4, paket
    // berbayar tahap 5): aplikasi TIDAK memuat aktivasi atau
    // kunci lisensi; baris Lisensi hanya penunjuk ke halaman
    // web tempat pembeli memasukkan lisensi dan mengunduh
    // APK. URL final mengikuti tahap landing page (tahap 11)
    // dan hidup di SATU konstanta ini.
    public static final String URL_LISENSI_WEB = "https://osvynspace.my.id/mobile";
    // Harga langganan terkunci Master 2026-12-09.
    public static final String HARGA_BERBAYAR = "Rp99.000/bulan";

    /** Subtitle for the Lisensi pointer row: edition name plus
     *  the web action that edition takes there. */
    public static String subjudulLisensi() {
        if (MAX_PROFILES <= 0) return "Edisi Master";
        if (BRIDGE_SUITE) return "Osvyn Mobile · Kelola langganan di web";
        return "Edisi Gratis · Osvyn Mobile " + HARGA_BERBAYAR + " di web";
    }

    /** Smallest free slot in 1..SLOT_POOL, or -1 when the pool is full. */
    public static int freeSlot(List<Profile> profiles) {
        boolean[] used = new boolean[SLOT_POOL + 1];
        for (Profile p : profiles) {
            if (p.slot >= 1 && p.slot <= SLOT_POOL) used[p.slot] = true;
        }
        for (int s = 1; s <= SLOT_POOL; s++) {
            if (!used[s]) return s;
        }
        return -1;
    }

    /** Marker written by a profile process after it wiped its own data. */
    public static File wipeMarker(Context ctx, int slot) {
        return new File(ctx.getFilesDir(), "wiped_slot_" + slot + ".done");
    }

    public static Class<?> activityClassForSlot(int slot) {
        // Reflective on purpose: the slot classes are generated stubs
        // (Profile<slot>Activity), so no switch needs editing when the
        // pool grows. Falls back to slot 1's class if a slot has no
        // declared component, which freeSlot's pool bound prevents.
        try {
            return Class.forName("id.riki.osvyn.mobile.Profile" + slot + "Activity");
        } catch (Throwable t) {
            return Profile1Activity.class;
        }
    }
}
