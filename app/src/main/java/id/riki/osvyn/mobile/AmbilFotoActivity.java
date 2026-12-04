package id.riki.osvyn.mobile;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Base64;
import android.util.Size;
import android.view.Surface;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Mata agen di HP: foto kamera atas perintah Hub (0.7.24,
 * pembeda 2). Aktivitas transparan yang membuka kamera
 * belakang, mengambil satu foto JPEG, mengirimnya ke Hub
 * sebagai berkas jembatan, lalu selesai. Hasil perintah
 * dilaporkan dari sini langsung ke Bridge.
 */
public class AmbilFotoActivity extends Activity {

    private long idPerintah = -1;
    private HandlerThread utas;
    private Handler latar;
    private CameraDevice kamera;
    private boolean selesai = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        idPerintah = getIntent().getLongExtra("id", -1);
        if (checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 7701);
            return;
        }
        ambil();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == 7701) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) ambil();
            else laporkan(false, "izin kamera ditolak di HP");
        }
    }

    private void laporkan(boolean sukses, String teks) {
        if (selesai) return;
        selesai = true;
        final long id = idPerintah;
        new Thread(() -> {
            if (id > 0) JembatanKlien.hasil(this, id, sukses, teks);
            tutup();
        }, "jembatan-foto-lapor").start();
    }

    private void tutup() {
        try {
            if (kamera != null) kamera.close();
        } catch (Exception ignored) {
        }
        if (utas != null) utas.quitSafely();
        runOnUiThread(this::finish);
    }

    private void ambil() {
        utas = new HandlerThread("jembatan-foto");
        utas.start();
        latar = new Handler(utas.getLooper());
        latar.postDelayed(() -> laporkan(false, "waktu ambil foto habis"), 25000);
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm == null) {
                laporkan(false, "kamera tidak tersedia");
                return;
            }
            String idKamera = null;
            for (String cid : cm.getCameraIdList()) {
                Integer hadap = cm.getCameraCharacteristics(cid)
                        .get(android.hardware.camera2.CameraCharacteristics.LENS_FACING);
                if (hadap != null && hadap == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK) {
                    idKamera = cid;
                    break;
                }
            }
            if (idKamera == null) idKamera = cm.getCameraIdList()[0];
            Size[] ukuran = cm.getCameraCharacteristics(idKamera)
                    .get(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                    .getOutputSizes(ImageFormat.JPEG);
            Size pilih = ukuran[0];
            for (Size u : ukuran) {
                if ((long) u.getWidth() * u.getHeight() > (long) pilih.getWidth() * pilih.getHeight()
                        && u.getWidth() <= 1920) pilih = u;
            }
            ImageReader pembaca = ImageReader.newInstance(pilih.getWidth(), pilih.getHeight(), ImageFormat.JPEG, 1);
            pembaca.setOnImageAvailableListener(r -> {
                try (Image img = r.acquireLatestImage()) {
                    if (img == null) return;
                    ByteBuffer buf = img.getPlanes()[0].getBuffer();
                    byte[] data = new byte[buf.remaining()];
                    buf.get(data);
                    final String b64 = Base64.encodeToString(data, Base64.NO_WRAP);
                    final String nama = "foto-" + System.currentTimeMillis() + ".jpg";
                    new Thread(() -> {
                        JembatanKlien.kirimBerkas(this, nama, b64);
                        laporkan(true, "foto terkirim sebagai berkas " + nama);
                    }, "jembatan-foto-kirim").start();
                } catch (Exception e) {
                    laporkan(false, "galat membaca foto: " + e.getMessage());
                }
            }, latar);
            SurfaceTexture st = new SurfaceTexture(10);
            st.setDefaultBufferSize(640, 480);
            Surface permukaanPratinjau = new Surface(st);
            final String idFinal = idKamera;
            cm.openCamera(idFinal, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice camera) {
                    kamera = camera;
                    try {
                        camera.createCaptureSession(
                                Arrays.asList(pembaca.getSurface(), permukaanPratinjau),
                                new CameraCaptureSession.StateCallback() {
                                    @Override
                                    public void onConfigured(CameraCaptureSession session) {
                                        try {
                                            CaptureRequest.Builder b = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
                                            b.addTarget(pembaca.getSurface());
                                            b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                                            session.capture(b.build(), null, latar);
                                        } catch (Exception e) {
                                            laporkan(false, "galat memotret: " + e.getMessage());
                                        }
                                    }

                                    @Override
                                    public void onConfigureFailed(CameraCaptureSession session) {
                                        laporkan(false, "sesi kamera gagal dikonfigurasi");
                                    }
                                }, latar);
                    } catch (Exception e) {
                        laporkan(false, "galat membuka sesi kamera: " + e.getMessage());
                    }
                }

                @Override
                public void onDisconnected(CameraDevice camera) {
                    laporkan(false, "kamera terputus");
                }

                @Override
                public void onError(CameraDevice camera, int error) {
                    laporkan(false, "galat kamera " + error);
                }
            }, latar);
        } catch (Exception e) {
            laporkan(false, "galat menyiapkan kamera: " + e.getMessage());
        }
    }
}
