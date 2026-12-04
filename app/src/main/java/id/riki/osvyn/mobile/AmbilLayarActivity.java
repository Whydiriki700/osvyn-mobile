package id.riki.osvyn.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

/**
 * Mata agen di HP: tangkapan layar atas perintah Hub
 * (0.7.24, pembeda 2). Izin MediaProjection diminta per
 * sesi oleh Android sendiri di layar HP; tanpa izin Master
 * perintah ini gagal dengan jujur. Hasil PNG dikirim ke
 * Hub sebagai berkas jembatan.
 */
public class AmbilLayarActivity extends Activity {

    private long idPerintah = -1;
    private MediaProjection proyeksi;
    private VirtualDisplay tampil;
    private ImageReader pembaca;
    private boolean selesai = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        idPerintah = getIntent().getLongExtra("id", -1);
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mpm == null) {
            laporkan(false, "layanan proyeksi tidak tersedia");
            return;
        }
        startActivityForResult(mpm.createScreenCaptureIntent(), 7702);
        new Handler(Looper.getMainLooper()).postDelayed(
                () -> laporkan(false, "waktu tangkapan layar habis"), 30000);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != 7702) return;
        if (resultCode != RESULT_OK || data == null) {
            laporkan(false, "izin tangkapan layar ditolak di HP");
            return;
        }
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        proyeksi = mpm.getMediaProjection(resultCode, data);
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        final int lebar = dm.widthPixels, tinggi = dm.heightPixels, dpi = dm.densityDpi;
        pembaca = ImageReader.newInstance(lebar, tinggi, PixelFormat.RGBA_8888, 2);
        tampil = proyeksi.createVirtualDisplay("osvyn-layar", lebar, tinggi, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, pembaca.getSurface(), null, null);
        pembaca.setOnImageAvailableListener(r -> {
            Image img = null;
            try {
                img = r.acquireLatestImage();
                if (img == null) return;
                Image.Plane bidang = img.getPlanes()[0];
                ByteBuffer buf = bidang.getBuffer();
                int langkahBaris = bidang.getRowStride();
                int langkahPiksel = bidang.getPixelStride();
                Bitmap mentah = Bitmap.createBitmap(lebar + (langkahBaris - lebar * langkahPiksel) / langkahPiksel,
                        tinggi, Bitmap.Config.ARGB_8888);
                mentah.copyPixelsFromBuffer(buf);
                Bitmap bersih = Bitmap.createBitmap(mentah, 0, 0, lebar, tinggi);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bersih.compress(Bitmap.CompressFormat.PNG, 100, baos);
                final String b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                final String nama = "layar-" + System.currentTimeMillis() + ".png";
                new Thread(() -> {
                    JembatanKlien.kirimBerkas(this, nama, b64);
                    laporkan(true, "tangkapan layar terkirim sebagai berkas " + nama);
                }, "jembatan-layar-kirim").start();
            } catch (Exception e) {
                laporkan(false, "galat menangkap layar: " + e.getMessage());
            } finally {
                if (img != null) img.close();
            }
        }, new Handler(Looper.getMainLooper()));
    }

    private void laporkan(boolean sukses, String teks) {
        if (selesai) return;
        selesai = true;
        final long id = idPerintah;
        new Thread(() -> {
            if (id > 0) JembatanKlien.hasil(this, id, sukses, teks);
            bersih();
        }, "jembatan-layar-lapor").start();
    }

    private void bersih() {
        try {
            if (tampil != null) tampil.release();
            if (pembaca != null) pembaca.close();
            if (proyeksi != null) proyeksi.stop();
        } catch (Exception ignored) {
        }
        runOnUiThread(this::finish);
    }
}
