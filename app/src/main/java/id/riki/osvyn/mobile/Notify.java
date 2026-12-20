package id.riki.osvyn.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

/**
 * Message notifications (Riki, 2026-11-03): when a watched Muse
 * profile sees a new incoming message, post a sounding notification
 * whose tap opens that exact profile.
 */
public final class Notify {

    public static final String CH_MESSAGES = "muse_messages";
    public static final String CH_MESSAGES_SILENT = "muse_messages_quiet";
    public static final String CH_WATCHER = "watcher";
    // Berbayar fitur 4: saluran beda suara per jenis.
    public static final String CH_BRIDGE = "bridge_balasan";
    public static final String CH_TIDUR = "profil_tidur";
    public static final String CH_POOL = "pool_keadaan_sunyi";
    public static final int WATCHER_ID = 9001;

    private Notify() {
    }

    public static void ensureChannels(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        // Vibration follows the system (VD verdict, 3 Dec 2026):
        // the app-made 180/120/180 pattern is removed. Channels are
        // immutable once created, so the channel is recreated to
        // let the removal take effect on existing installs.
        nm.deleteNotificationChannel(CH_MESSAGES);
        NotificationChannel msgs = new NotificationChannel(
                CH_MESSAGES, "Muse messages", NotificationManager.IMPORTANCE_HIGH);
        msgs.setDescription("New incoming messages in your Muse profiles");
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        msgs.setSound(sound, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        msgs.enableVibration(true);
        msgs.enableLights(true);
        nm.createNotificationChannel(msgs);

        // Quiet hours channel (1.5.0): same messages, no sound, no
        // vibration, low importance, used while quiet hours are on.
        NotificationChannel quiet = new NotificationChannel(
                CH_MESSAGES_SILENT, "Muse messages (quiet hours)",
                NotificationManager.IMPORTANCE_LOW);
        quiet.setDescription("New messages while quiet hours are on arrive silently");
        quiet.setSound(null, null);
        quiet.enableVibration(false);
        nm.createNotificationChannel(quiet);

        NotificationChannel watcher = new NotificationChannel(
                CH_WATCHER, "Watcher", NotificationManager.IMPORTANCE_LOW);
        watcher.setDescription("Osvyn is watching your opened profiles for new messages");
        watcher.setSound(null, null);
        watcher.enableVibration(false);
        nm.createNotificationChannel(watcher);
        if (JembatanKlien.suiteJembatan()) {
            buatSaluran(nm, CH_BRIDGE, "Balasan Bridge",
                    RingtoneManager.TYPE_NOTIFICATION, NotificationManager.IMPORTANCE_HIGH);
            buatSaluran(nm, CH_TIDUR, "Profil tidur sendiri",
                    RingtoneManager.TYPE_ALARM, NotificationManager.IMPORTANCE_DEFAULT);
            // Keadaan pool sunyi total 1.9.9: channel lama berbunyi
            // nada dering tiap muncul, dihapus dan dibuat ulang sunyi.
            nm.deleteNotificationChannel(CH_POOL);
            NotificationChannel pool = new NotificationChannel(
                    CH_POOL, "Keadaan Pool", NotificationManager.IMPORTANCE_LOW);
            pool.setDescription("Keadaan Pool dan Hub, sunyi tanpa suara dan getar");
            pool.setSound(null, null);
            pool.enableVibration(false);
            nm.createNotificationChannel(pool);
        }
    }

    private static void buatSaluran(NotificationManager nm, String id,
                                    String nama, int jenisSuara, int penting) {
        NotificationChannel ch = new NotificationChannel(id, nama, penting);
        Uri suara = RingtoneManager.getDefaultUri(jenisSuara);
        ch.setSound(suara, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);
    }

    public static void postJenis(Context ctx, String saluran, int id,
                                 String judul, String isi) {
        if (!JembatanKlien.suiteJembatan()) return;
        ensureChannels(ctx);
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(ctx, saluran)
                : new Notification.Builder(ctx);
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(judul).setContentText(isi)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true);
        nm.notify(id, b.build());
    }

    public static void hapusJenis(Context ctx, int id) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(id);
    }

    public static int notifIdForSlot(int slot) {
        return 1000 + slot;
    }

    public static void postMessage(Context ctx, int slot, String profileId,
                                   String profileName, int count, String snippet) {
        ensureChannels(ctx);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Intent i = new Intent(ctx, ProfileStore.activityClassForSlot(slot));
        i.putExtra(BaseProfileActivity.EXTRA_PROFILE_ID, profileId);
        i.putExtra(BaseProfileActivity.EXTRA_PROFILE_NAME, profileName);
        i.putExtra(BaseProfileActivity.EXTRA_SLOT, slot);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(ctx, slot, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String text = count > 1
                ? count + " unread messages in Muse"
                : "New message in Muse";
        if (snippet != null && !snippet.trim().isEmpty()) {
            text = snippet.trim();
        }

        boolean quiet = HubState.quietNow(ctx);
        Notification.Builder b = new Notification.Builder(
                ctx, quiet ? CH_MESSAGES_SILENT : CH_MESSAGES)
                .setSmallIcon(R.drawable.ic_stat_muse)
                .setContentTitle(profileName + " · Muse")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setPriority(quiet ? Notification.PRIORITY_LOW : Notification.PRIORITY_HIGH);
        if (!quiet) {
            b.setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE
                    | Notification.DEFAULT_LIGHTS);
        }
        nm.notify(notifIdForSlot(slot), b.build());
    }

    /**
     * Bridge conversation message (1.8.0): sounds on the message
     * channel unless the caller already decided it must be silent
     * (a mute the user chose, or quiet hours); the tap opens the
     * exact conversation room.
     */
    public static void postBridgeMessage(Context ctx, int convId, String nama,
                                         String lawan, boolean grup, String teks,
                                         boolean senyap, boolean pratinjau) {
        ensureChannels(ctx);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Intent i = new Intent(ctx, BridgeRoomActivity.class);
        i.putExtra("conv", convId);
        i.putExtra("nama", nama);
        i.putExtra("lawan", lawan);
        i.putExtra("grup", grup);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(ctx, 5000 + convId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String isi = pratinjau && teks != null && !teks.trim().isEmpty()
                ? teks.trim() : "Pesan baru";
        Notification.Builder b = new Notification.Builder(
                ctx, senyap ? CH_MESSAGES_SILENT : CH_MESSAGES)
                .setSmallIcon(R.drawable.ic_stat_muse)
                .setContentTitle(nama)
                .setContentText(isi)
                .setStyle(new Notification.BigTextStyle().bigText(isi))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setPriority(senyap ? Notification.PRIORITY_LOW : Notification.PRIORITY_HIGH);
        if (!senyap) {
            b.setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE
                    | Notification.DEFAULT_LIGHTS);
        }
        nm.notify(5000 + convId, b.build());
    }

    public static void cancelForSlot(Context ctx, int slot) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(notifIdForSlot(slot));
    }
}
