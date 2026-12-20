package id.riki.osvyn.mobile;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

/**
 * Jembatan SMS terbatas daftar putih (0.7.24, pembeda 5):
 * SMS yang masuk diteruskan ke Hub, dan HUB yang memutuskan
 * menerima atau menolak berdasarkan daftar putih Master.
 * Penerima ini sendiri tidak menyaring dan tidak menyimpan;
 * tanpa pasangan Hub (edisi Master terpasang) ia diam.
 */
public class PenerimaSms extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        if (!JembatanKlien.suiteJembatan() || !JembatanKlien.terpasang(context)) return;
        try {
            SmsMessage[] pesan = Telephony.Sms.Intents.getMessagesFromIntent(intent);
            for (SmsMessage m : pesan) {
                final String dari = m.getOriginatingAddress() == null ? "" : m.getOriginatingAddress();
                final String teks = m.getMessageBody() == null ? "" : m.getMessageBody();
                final long waktu = m.getTimestampMillis();
                new Thread(() -> JembatanKlien.kirimSms(context, dari, teks, waktu), "jembatan-sms").start();
            }
        } catch (Exception ignored) {
        }
    }
}
