package id.riki.osvyn.mobile;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.List;

/**
 * Keep-alive for the message watcher (Riki, 2026-11-03). A light
 * foreground service in the main process with a quiet persistent
 * notification: it keeps Osvyn's processes from being swept away
 * while profiles are being watched for new Muse messages.
 *
 * Honest limit, stated to Riki before building: if the user force
 * stops the app or the system kills everything anyway, watching
 * stops. Muse offers no official push channel to third-party apps.
 */
public class WatchService extends Service {

    public static void start(Context ctx) {
        // Master switch (1.7.7): while the watcher is switched off
        // in the Hub, the service is never started at all.
        if (!HubState.watchEnabled(ctx)) return;
        Intent i = new Intent(ctx, WatchService.class);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(i);
            } else {
                ctx.startService(i);
            }
        } catch (Exception ignored) {
            // Starting a foreground service from the background can be
            // refused on newer Android; the next foreground open of the
            // app starts it again.
        }
    }

    // Manual freeze heartbeat (1.5.0): while the Hub's "freeze other
    // profiles" switch is on, this service (always alive in the main
    // process) refreshes the shared call marker under the reserved
    // owner "hub-manual", so background profiles stay frozen until
    // the switch is turned off. If the service dies, the marker goes
    // stale and everyone unfreezes on their own within seconds.
    private final Handler freezeHandler = new Handler(Looper.getMainLooper());
    // Self-stop (1.7.7): consecutive ticks that saw no live profile
    // process at all. Three ticks (about 15 s) of grace so a profile
    // that is just launching never trips the stop.
    private int emptyTicks = 0;
    private final Runnable freezeTick = new Runnable() {
        @Override public void run() {
            try {
                if (HubState.manualFreeze(WatchService.this)) {
                    CallMode.setActive(WatchService.this, "hub-manual", true);
                } else if ("hub-manual".equals(CallMode.freshOwner(WatchService.this))) {
                    CallMode.setActive(WatchService.this, "hub-manual", false);
                }
            } catch (Exception ignored) {
            }
            // Self-stop (1.7.7): nothing is being watched when no
            // profile process is alive; the service's only jobs are
            // watching profiles and holding the manual freeze for
            // them, so it stops itself and the next profile open
            // starts it again. The manual freeze marker is left to
            // go stale the same way it does when the service dies,
            // which unfreezes nothing because no profile is alive.
            try {
                if (countProfileProcesses() == 0) {
                    emptyTicks++;
                    if (emptyTicks >= 3) {
                        stopForeground(true);
                        stopSelf();
                        return;
                    }
                } else {
                    emptyTicks = 0;
                }
            } catch (Exception ignored) {
            }
            freezeHandler.postDelayed(this, 5000);
        }
    };

    /** Live profile processes of this app (":profile<slot>"). Our
     *  own processes are always visible to us. */
    private int countProfileProcesses() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager)
                    getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return -1;
            String prefix = getPackageName() + ":profile";
            int n = 0;
            for (android.app.ActivityManager.RunningAppProcessInfo p
                    : am.getRunningAppProcesses()) {
                if (p.processName != null && p.processName.startsWith(prefix)) n++;
            }
            return n;
        } catch (Exception e) {
            return -1;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Notify.ensureChannels(this);
        startForeground(Notify.WATCHER_ID, buildNotification());
        // Master switch (1.7.7): a sticky restart must not resurrect
        // the watcher while it is switched off.
        if (!HubState.watchEnabled(this)) {
            stopForeground(true);
            stopSelf();
            return;
        }
        freezeHandler.postDelayed(freezeTick, 5000);
    }

    @Override
    public void onDestroy() {
        freezeHandler.removeCallbacks(freezeTick);
        super.onDestroy();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Refresh the watched count whenever a profile opens.
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(Notify.WATCHER_ID, buildNotification());
        } catch (Exception ignored) {
        }
        return START_STICKY;
    }

    private Notification buildNotification() {
        int watched = 0;
        try {
            List<ProfileStore.Profile> all = ProfileStore.load(this);
            for (ProfileStore.Profile p : all) {
                if (p.opened > 0) watched++;
            }
        } catch (Exception ignored) {
        }
        String text = watched == 1
                ? "Watching 1 opened profile for new messages"
                : "Watching " + watched + " opened profiles for new messages";
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, Notify.CH_WATCHER)
                .setSmallIcon(R.drawable.ic_stat_muse)
                .setContentTitle("Osvyn watcher active")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .setPriority(Notification.PRIORITY_LOW)
                .build();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
