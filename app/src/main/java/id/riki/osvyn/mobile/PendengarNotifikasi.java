package id.riki.osvyn.mobile;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Cermin notifikasi arah HP ke Hub (0.7.24, pembeda 1):
 * meneruskan notifikasi yang masuk di HP ke Hub supaya
 * tampil di kartu Perangkat Pasangan. Hanya bekerja bila
 * Master sendiri mengaktifkan akses notifikasi untuk Osvyn
 * Mobile di pengaturan Android, dan hanya pada edisi Master
 * yang sudah terpasang ke Hub.
 */
public class PendengarNotifikasi extends NotificationListenerService {

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (!JembatanKlien.suiteJembatan() || !JembatanKlien.terpasang(this)) return;
        if (getPackageName().equals(sbn.getPackageName())) return;
        try {
            Notification n = sbn.getNotification();
            Bundle ex = n != null ? n.extras : null;
            String judul = ex != null ? String.valueOf(ex.getCharSequence(Notification.EXTRA_TITLE, "")) : "";
            String teks = ex != null ? String.valueOf(ex.getCharSequence(Notification.EXTRA_TEXT, "")) : "";
            JSONObject item = new JSONObject();
            item.put("package", sbn.getPackageName());
            item.put("title", judul);
            item.put("text", teks);
            item.put("time", sbn.getPostTime());
            JSONArray items = new JSONArray();
            items.put(item);
            final JSONArray kirim = items;
            new Thread(() -> JembatanKlien.kirimNotifikasi(this, kirim), "jembatan-notif").start();
        } catch (Exception ignored) {
        }
    }
}
