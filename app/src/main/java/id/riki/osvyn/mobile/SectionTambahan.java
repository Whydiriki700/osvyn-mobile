package id.riki.osvyn.mobile;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Impor semua profil Hub beserta sesi, HANYA edisi Master
 * (ACC preview Master 2026-12-12, kendaraan 0.7.91).
 *
 * Seluruh string dan logika fitur ini hidup di berkas ini saja.
 * build-manual.sh mengganti berkas ini dengan stub kosong pada
 * build non-Master, jadi edisi Berbayar tidak memuat string
 * fitur ini di classes.dex sama sekali, bukan sekadar
 * disembunyikan saat runtime.
 *
 * Alur satu klik: daftar profil Hub diambil, satu permintaan
 * persetujuan dikirim ke Hub, lalu profil diproses antre
 * satu-satu berurutan. Tiap paket sesi terenkripsi ujung ke
 * ujung (ECDH P-256 efemeral + HKDF-SHA256 + AES-256-GCM,
 * AAD = permintaan dan profil), berlaku paling lama 2 menit,
 * dan hanya sah untuk perangkat tujuan ini. Nilai cookie
 * tidak pernah tampil di layar, log, atau laporan; berkas ini
 * tidak punya satu pun panggilan log. Sesudah diterima,
 * salinan transit di HP disimpan terenkripsi kunci perangkat
 * hanya sampai proses profil memasangnya ke CookieManager
 * slot itu, lalu dihapus; Hub menerima akui per profil supaya
 * salinan transitnya ikut dihapus. Gagal tertutup: paket
 * kedaluwarsa, tujuan tidak cocok, atau domain di luar
 * muse.ai dan meta.com ditolak tanpa login paksa.
 *
 * Protokol pasangan Hub (sisi Hub kendaraan 0.7.91):
 *   POST /v1/hp/impor-semua/minta  {kunci_publik, nonce,
 *        jumlah, profil_ids} -> {ok, permintaan_id}
 *   POST /v1/hp/impor-semua/status {permintaan_id} ->
 *        {ok, status: menunggu|disetujui|ditolak|kedaluwarsa}
 *   POST /v1/hp/impor-semua/paket  {permintaan_id, profil_id}
 *        -> {ok, paket:{kunci_publik_hub, iv, teks_sandi}}
 *        teks terang JSON {profil_id, id_alat, nama, avatar,
 *        kedaluwarsa_ms, cookies:[{nama, nilai, domain, path,
 *        aman, http_only}]}
 *   POST /v1/hp/impor-semua/akui   {permintaan_id, profil_id,
 *        berhasil} (tanpa nilai cookie)
 */
public final class SectionTambahan {

    private SectionTambahan() {
    }

    private static volatile boolean berjalan = false;

    private static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static TextView tv(Activity a, String teks, float sp, int warna,
                               android.graphics.Typeface tf) {
        TextView t = new TextView(a);
        t.setText(Bahasa.t(a, teks));
        t.setTextSize(sp);
        t.setTextColor(warna);
        t.setTypeface(tf != null ? tf : Fonts.regular(a));
        return t;
    }

    /** Baris antrean satu profil: nama, status, persen, bilah. */
    private static final class Baris {
        final String id;
        final String nama;
        final JSONObject sumber;
        TextView status;
        TextView persen;
        TextView catatan;
        View isiBilah;
        View sisaBilah;

        Baris(String id, String nama, JSONObject sumber) {
            this.id = id;
            this.nama = nama;
            this.sumber = sumber;
        }
    }

    /** Section Impor semua di layar Impor dari Hub. */
    public static void tambahSection(Activity act, LinearLayout isi) {
        if (!JembatanKlien.edisiMaster()) return;
        Ui.Palet p = Ui.palet(act);

        LinearLayout kartu = new LinearLayout(act);
        kartu.setOrientation(LinearLayout.VERTICAL);
        kartu.setBackground(Ui.round(p.panel, dp(act, 16), p.garis));
        kartu.setPadding(dp(act, 16), dp(act, 16), dp(act, 16), dp(act, 16));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.topMargin = dp(act, 18);
        kartu.setLayoutParams(klp);

        kartu.addView(tv(act, "Impor semua", 16, p.ink, Fonts.semibold(act)));
        TextView desc = tv(act,
                "Semua profil Hub masuk ke HP ini beserta sesinya, "
                        + "terenkripsi, antre satu-satu. Satu persetujuan di Hub "
                        + "untuk kiriman ini. Nilai cookie tidak tampil di layar "
                        + "atau log, dan salinan transit dihapus sesudah diterima.",
                13, p.ink2, null);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(act, 6);
        desc.setLayoutParams(dlp);
        kartu.addView(desc);

        TextView ringkasan = tv(act, "Belum berjalan", 12.5f, p.ink3, null);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(act, 12);
        ringkasan.setLayoutParams(rlp);
        kartu.addView(ringkasan);

        LinearLayout antrean = new LinearLayout(act);
        antrean.setOrientation(LinearLayout.VERTICAL);
        kartu.addView(antrean);

        TextView tombol = tv(act, "Impor semua", 15, 0xFFFFFFFF, Fonts.semibold(act));
        tombol.setGravity(Gravity.CENTER);
        tombol.setBackground(Ui.press(Ui.AKSEN_UTAMA, Ui.AKSEN_UTAMA_TEKAN, dp(act, 14), 0));
        tombol.setPadding(dp(act, 16), dp(act, 15), dp(act, 16), dp(act, 15));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(act, 16);
        tombol.setLayoutParams(tlp);
        tombol.setOnClickListener(v -> {
            Ui.haptic(v);
            if (berjalan) return;
            mulai(act, p, antrean, ringkasan, tombol);
        });
        kartu.addView(tombol);

        isi.addView(kartu);
    }

    private static View buatBaris(Activity act, Ui.Palet p, Baris b) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(Ui.round(p.kartuLembut, dp(act, 14), p.garis));
        row.setPadding(dp(act, 12), dp(act, 10), dp(act, 12), dp(act, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(act, 10);
        row.setLayoutParams(lp);

        LinearLayout atas = new LinearLayout(act);
        atas.setOrientation(LinearLayout.HORIZONTAL);
        atas.setGravity(Gravity.CENTER_VERTICAL);

        TextView ubin = new TextView(act);
        String bersih = b.nama.trim();
        ubin.setText(bersih.isEmpty() ? "?"
                : bersih.substring(0, Math.min(1, bersih.length())).toUpperCase());
        ubin.setTextSize(15);
        ubin.setTextColor(0xFFFFFFFF);
        ubin.setTypeface(Fonts.semibold(act));
        ubin.setGravity(Gravity.CENTER);
        GradientDrawable lingkaran = new GradientDrawable();
        lingkaran.setShape(GradientDrawable.OVAL);
        lingkaran.setColor(0xFFC9973F);
        ubin.setBackground(lingkaran);
        ubin.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 40), dp(act, 40)));
        atas.addView(ubin);

        LinearLayout teks = new LinearLayout(act);
        teks.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(act, 12);
        teks.setLayoutParams(tlp);
        TextView nama = tv(act, b.nama, 14.5f, p.ink, Fonts.semibold(act));
        nama.setSingleLine(true);
        nama.setEllipsize(android.text.TextUtils.TruncateAt.END);
        teks.addView(nama);
        b.catatan = tv(act, "Belum dikirim", 12.5f, p.ink3, null);
        teks.addView(b.catatan);
        atas.addView(teks);

        b.status = tv(act, "Antre", 12.5f, p.ink3, Fonts.semibold(act));
        atas.addView(b.status);
        b.persen = tv(act, "0%", 12.5f, p.ink, Fonts.semibold(act));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = dp(act, 10);
        b.persen.setLayoutParams(plp);
        atas.addView(b.persen);
        row.addView(atas);

        LinearLayout bilah = new LinearLayout(act);
        bilah.setOrientation(LinearLayout.HORIZONTAL);
        bilah.setBackground(Ui.round(p.garis, dp(act, 4), 0));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 6));
        blp.topMargin = dp(act, 10);
        bilah.setLayoutParams(blp);
        b.isiBilah = new View(act);
        b.isiBilah.setBackground(Ui.round(Ui.AKSEN_UTAMA, dp(act, 4), 0));
        b.isiBilah.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 0f));
        b.sisaBilah = new View(act);
        b.sisaBilah.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 100f));
        bilah.addView(b.isiBilah);
        bilah.addView(b.sisaBilah);
        row.addView(bilah);

        if (Ui.motionOk(act)) {
            row.setAlpha(0f);
            row.setTranslationY(dp(act, 8));
            row.animate().alpha(1f).translationY(0f).setDuration(240)
                    .setInterpolator(Ui.EASE).start();
        }
        return row;
    }

    private static void ubahBaris(Activity act, Ui.Palet p, Baris b,
                                  String status, String catatan, int persen) {
        act.runOnUiThread(() -> {
            if (act.isFinishing()) return;
            b.status.setText(status);
            b.status.setTextColor("Gagal".equals(status) ? p.red
                    : "Antre".equals(status) ? p.ink3 : Ui.AKSEN_UTAMA);
            b.catatan.setText(catatan);
            b.persen.setText(persen + "%");
            b.isiBilah.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, persen));
            b.sisaBilah.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 100 - persen));
        });
    }

    private static void mulai(Activity act, Ui.Palet p, LinearLayout antrean,
                              TextView ringkasan, TextView tombol) {
        berjalan = true;
        // Tombol nonaktif selama berjalan (tahap 7): tidak
        // bisa diklik ulang, keadaannya terbaca dari teks.
        tombol.setEnabled(false);
        tombol.setAlpha(0.55f);
        tombol.setText("Mengimpor");
        ringkasan.setText("Mengambil daftar profil Hub");
        antrean.removeAllViews();
        new Thread(() -> {
            int[] hitung = new int[3]; // selesai, gagal, total
            try {
                JSONObject daftar = JembatanKlien.get(act, "/v1/profiles", 4000, 8000);
                JSONArray profil = daftar == null ? null : daftar.optJSONArray("profil");
                if (profil == null || profil.length() == 0) {
                    act.runOnUiThread(() -> ringkasan.setText(
                            "Profil Hub tidak terjangkau. Periksa Hub dan Tailscale."));
                    return;
                }
                List<Baris> baris = new ArrayList<>();
                for (int i = 0; i < profil.length(); i++) {
                    JSONObject pr = profil.optJSONObject(i);
                    if (pr == null) continue;
                    String nama = pr.optString("nama", pr.optString("id"));
                    baris.add(new Baris(pr.optString("id"), nama, pr));
                }
                hitung[2] = baris.size();
                act.runOnUiThread(() -> {
                    for (Baris b : baris) antrean.addView(buatBaris(act, p, b));
                    ringkasan.setText(baris.size() + " profil dipilih · 0 selesai · 0 gagal · "
                            + baris.size() + " belum selesai");
                });

                // Kunci efemeral satu kiriman; privat tidak pernah
                // meninggalkan memori proses ini.
                KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
                kpg.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
                KeyPair pasangan = kpg.generateKeyPair();
                byte[] nonce = new byte[16];
                new SecureRandom().nextBytes(nonce);

                JSONObject minta = new JSONObject();
                minta.put("kunci_publik", Base64.encodeToString(
                        pasangan.getPublic().getEncoded(), Base64.NO_WRAP));
                minta.put("nonce", Base64.encodeToString(nonce, Base64.NO_WRAP));
                minta.put("jumlah", baris.size());
                JSONArray ids = new JSONArray();
                for (Baris b : baris) ids.put(b.id);
                minta.put("profil_ids", ids);
                int[] kode = new int[1];
                JSONObject balasan = JembatanKlien.postRinci(
                        act, "/v1/hp/impor-semua/minta", minta, kode);
                String permintaanId = balasan == null ? ""
                        : balasan.optString("permintaan_id", "");
                if (balasan == null || !balasan.optBoolean("ok") || permintaanId.isEmpty()) {
                    String sebab = kode[0] == 404 || kode[0] == 405
                            ? "Pasangan Hub belum tersambung"
                            : "Hub tidak menerima permintaan";
                    for (Baris b : baris) {
                        ubahBaris(act, p, b, "Gagal", sebab, 0);
                        hitung[1]++;
                        ringkas(act, ringkasan, hitung);
                    }
                    return;
                }

                for (Baris b : baris) {
                    ubahBaris(act, p, b, "Menunggu", "Persetujuan Hub", 0);
                }
                String keadaan = tungguPersetujuan(act, permintaanId);
                if (!"disetujui".equals(keadaan)) {
                    String sebab = "ditolak".equals(keadaan)
                            ? "Ditolak di Hub"
                            : "kedaluwarsa".equals(keadaan)
                            ? "Persetujuan kedaluwarsa"
                            : "Hub belum menyetujui";
                    for (Baris b : baris) {
                        ubahBaris(act, p, b, "Gagal", sebab, 10);
                        hitung[1]++;
                        ringkas(act, ringkasan, hitung);
                    }
                    return;
                }

                // Antre satu-satu berurutan: satu profil tuntas
                // (berhasil atau gagal) sebelum berikutnya mulai.
                for (Baris b : baris) {
                    boolean ok = prosesSatu(act, p, b, permintaanId, pasangan, nonce);
                    if (ok) hitung[0]++; else hitung[1]++;
                    ringkas(act, ringkasan, hitung);
                }
            } catch (Exception e) {
                act.runOnUiThread(() -> ringkasan.setText(
                        "Impor semua berhenti: " + hitung[0] + " selesai, "
                                + hitung[1] + " gagal dari " + hitung[2] + " profil"));
            } finally {
                berjalan = false;
                act.runOnUiThread(() -> {
                    if (!act.isFinishing()) {
                        tombol.setText("Impor semua");
                        tombol.setEnabled(true);
                        tombol.setAlpha(1f);
                    }
                });
            }
        }).start();
    }

    private static void ringkas(Activity act, TextView ringkasan, int[] hitung) {
        int antre = Math.max(0, hitung[2] - hitung[0] - hitung[1]);
        act.runOnUiThread(() -> {
            if (!act.isFinishing()) {
                // "Belum selesai" mencakup yang berjalan dan
                // yang antre, jadi ringkasan selalu cocok
                // dengan jumlah baris (tahap 7).
                ringkasan.setText(hitung[2] + " profil dipilih · " + hitung[0]
                        + " selesai · " + hitung[1] + " gagal · " + antre
                        + " belum selesai");
            }
        });
    }

    private static String tungguPersetujuan(Activity act, String permintaanId) {
        long batas = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < batas) {
            try {
                JSONObject badan = new JSONObject();
                badan.put("permintaan_id", permintaanId);
                JSONObject r = JembatanKlien.post(act, "/v1/hp/impor-semua/status", badan);
                String status = r == null ? "" : r.optString("status", "");
                if ("disetujui".equals(status) || "ditolak".equals(status)
                        || "kedaluwarsa".equals(status)) return status;
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "kedaluwarsa";
            } catch (Exception e) {
                return "kedaluwarsa";
            }
        }
        return "kedaluwarsa";
    }

    private static boolean prosesSatu(Activity act, Ui.Palet p, Baris b,
                                      String permintaanId, KeyPair pasangan,
                                      byte[] nonce) {
        byte[] terang = null;
        try {
            ubahBaris(act, p, b, "Mengirim", "Terenkripsi", 45);
            JSONObject badan = new JSONObject();
            badan.put("permintaan_id", permintaanId);
            badan.put("profil_id", b.id);
            int[] kode = new int[1];
            JSONObject r = JembatanKlien.postRinci(
                    act, "/v1/hp/impor-semua/paket", badan, kode);
            JSONObject paket = r == null ? null : r.optJSONObject("paket");
            if (r == null || !r.optBoolean("ok") || paket == null) {
                ubahBaris(act, p, b, "Gagal",
                        kode[0] == 404 ? "Pasangan Hub belum tersambung"
                                : "Paket tidak diterima", 45);
                akui(act, permintaanId, b.id, false);
                return false;
            }
            terang = dekripsi(paket, pasangan, nonce, permintaanId, b.id);
            JSONObject isiPaket = new JSONObject(
                    new String(terang, StandardCharsets.UTF_8));

            // Gagal tertutup: identitas, tujuan, dan umur paket.
            if (!b.id.equals(isiPaket.optString("profil_id"))) {
                ubahBaris(act, p, b, "Gagal", "Profil tidak cocok", 45);
                akui(act, permintaanId, b.id, false);
                return false;
            }
            String idAlat = JembatanKlien.idAlat(act);
            String tujuan = isiPaket.optString("id_alat", "");
            if (!idAlat.isEmpty() && !tujuan.isEmpty() && !idAlat.equals(tujuan)) {
                ubahBaris(act, p, b, "Gagal", "Tujuan tidak cocok", 45);
                akui(act, permintaanId, b.id, false);
                return false;
            }
            long kedaluwarsa = isiPaket.optLong("kedaluwarsa_ms", 0);
            if (kedaluwarsa <= System.currentTimeMillis()) {
                ubahBaris(act, p, b, "Gagal", "Paket kedaluwarsa", 45);
                akui(act, permintaanId, b.id, false);
                return false;
            }
            JSONArray cookies = isiPaket.optJSONArray("cookies");
            if (cookies == null || cookies.length() == 0 || !domainSah(cookies)) {
                ubahBaris(act, p, b, "Gagal", "Sesi tidak sah", 45);
                akui(act, permintaanId, b.id, false);
                return false;
            }

            ubahBaris(act, p, b, "Memasang", "Sesi ke slot profil", 80);
            String nama = isiPaket.optString("nama", b.nama);
            if (nama.trim().isEmpty()) nama = b.nama;
            int slot = pasangProfil(act, b, nama,
                    isiPaket.optString("avatar", b.sumber.optString("avatar", "")));
            if (slot < 0) {
                ubahBaris(act, p, b, "Gagal", "Tidak ada slot profil bebas", 80);
                akui(act, permintaanId, b.id, false);
                return false;
            }
            // Transit terenkripsi kunci perangkat; dihapus proses
            // profil sesudah sesi terpasang (pasangSesiTertunda).
            // Paket Hub kedaluwarsa 2 menit; salinan di HP yang
            // sudah diterima dan terenkripsi kunci perangkat
            // menunggu profil dibuka pertama kali, paling lama
            // 24 jam, lalu dihapus apa pun hasilnya.
            JSONObject transit = new JSONObject();
            transit.put("kedaluwarsa_ms",
                    System.currentTimeMillis() + 24L * 60 * 60 * 1000);
            transit.put("cookies", cookies);
            tulisTransit(act, slot, transit.toString().getBytes(StandardCharsets.UTF_8));
            // Proses profil yang sudah hidup diminta tidur supaya
            // pembukaan berikutnya lewat onCreate dan memasang
            // sesi ini sebelum halaman dimuat.
            HubState.requestSleep(act, slot);

            akui(act, permintaanId, b.id, true);
            ubahBaris(act, p, b, "Selesai", "Sesi diterima, terpasang saat profil dibuka", 100);
            return true;
        } catch (Exception e) {
            ubahBaris(act, p, b, "Gagal", "Paket tidak dapat dibuka", 45);
            akui(act, permintaanId, b.id, false);
            return false;
        } finally {
            if (terang != null) Arrays.fill(terang, (byte) 0);
        }
    }

    private static void akui(Activity act, String permintaanId,
                             String profilId, boolean berhasil) {
        try {
            JSONObject badan = new JSONObject();
            badan.put("permintaan_id", permintaanId);
            badan.put("profil_id", profilId);
            badan.put("berhasil", berhasil);
            JembatanKlien.post(act, "/v1/hp/impor-semua/akui", badan);
        } catch (Exception ignored) {
            // Akui gagal tidak membatalkan hasil di HP; salinan
            // transit Hub kedaluwarsa sendiri dalam 2 menit.
        }
    }

    private static boolean domainSah(JSONArray cookies) {
        for (int i = 0; i < cookies.length(); i++) {
            JSONObject c = cookies.optJSONObject(i);
            if (c == null) return false;
            String domain = c.optString("domain", "").toLowerCase();
            if (domain.startsWith(".")) domain = domain.substring(1);
            boolean sah = domain.equals("muse.ai") || domain.endsWith(".muse.ai")
                    || domain.equals("meta.com") || domain.endsWith(".meta.com");
            if (!sah || c.optString("nama", "").isEmpty()) return false;
        }
        return true;
    }

    /** Buat profil baru atau pakai slot nama yang sama; -1 bila penuh. */
    private static int pasangProfil(Activity act, Baris b, String nama, String avatar) {
        List<ProfileStore.Profile> profiles = ProfileStore.load(act);
        ProfileStore.Profile target = null;
        for (ProfileStore.Profile pr : profiles) {
            if (pr.name.equalsIgnoreCase(nama)) {
                target = pr;
                break;
            }
        }
        if (target == null) {
            if (!ProfileStore.canAdd(profiles)) return -1;
            int slot = ProfileStore.freeSlot(profiles);
            if (slot < 0) return -1;
            target = new ProfileStore.Profile(
                    "profil-" + System.currentTimeMillis() + "-" + slot,
                    nama, slot, slot - 1);
            profiles.add(target);
        }
        if (avatar != null && avatar.startsWith("data:image")) {
            int koma = avatar.indexOf(',');
            if (koma > 0) {
                try {
                    byte[] mentah = Base64.decode(avatar.substring(koma + 1),
                            Base64.DEFAULT);
                    Bitmap bmp = BitmapFactory.decodeByteArray(mentah, 0, mentah.length);
                    if (bmp != null) {
                        int maks = Math.max(bmp.getWidth(), bmp.getHeight());
                        if (maks > 512) {
                            float skala = 512f / maks;
                            bmp = Bitmap.createScaledBitmap(bmp,
                                    Math.max(1, (int) (bmp.getWidth() * skala)),
                                    Math.max(1, (int) (bmp.getHeight() * skala)), true);
                        }
                        File dir = new File(act.getFilesDir(), "profile_photos");
                        if (!dir.exists()) dir.mkdirs();
                        String berkas = "foto-" + Math.abs(target.id.hashCode()) + ".jpg";
                        try (FileOutputStream out = new FileOutputStream(
                                new File(dir, berkas))) {
                            bmp.compress(Bitmap.CompressFormat.JPEG, 88, out);
                        }
                        target.photo = berkas;
                    }
                } catch (Exception ignored) {
                    // Foto rusak: profil tetap masuk avatar huruf.
                }
            }
        }
        ProfileStore.save(act, profiles);
        return target.slot;
    }

    // ---------- Kripto paket ----------

    private static byte[] dekripsi(JSONObject paket, KeyPair pasangan, byte[] nonce,
                                   String permintaanId, String profilId) throws Exception {
        byte[] publikHub = Base64.decode(paket.getString("kunci_publik_hub"),
                Base64.DEFAULT);
        byte[] iv = Base64.decode(paket.getString("iv"), Base64.DEFAULT);
        byte[] sandi = Base64.decode(paket.getString("teks_sandi"), Base64.DEFAULT);
        PublicKey kunciHub = KeyFactory.getInstance("EC")
                .generatePublic(new X509EncodedKeySpec(publikHub));
        KeyAgreement ka = KeyAgreement.getInstance("ECDH");
        ka.init(pasangan.getPrivate());
        ka.doPhase(kunciHub, true);
        byte[] bersama = ka.generateSecret();
        byte[] kunci = hkdf(bersama, nonce,
                "osvyn-impor-semua-v1".getBytes(StandardCharsets.UTF_8), 32);
        Arrays.fill(bersama, (byte) 0);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(kunci, "AES"),
                    new GCMParameterSpec(128, iv));
            cipher.updateAAD((permintaanId + ":" + profilId)
                    .getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(sandi);
        } finally {
            Arrays.fill(kunci, (byte) 0);
        }
    }

    private static byte[] hkdf(byte[] ikm, byte[] salt, byte[] info, int panjang)
            throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(salt, "HmacSHA256"));
        byte[] prk = mac.doFinal(ikm);
        byte[] hasil = new byte[panjang];
        byte[] blok = new byte[0];
        int terisi = 0;
        byte penghitung = 1;
        while (terisi < panjang) {
            mac.init(new SecretKeySpec(prk, "HmacSHA256"));
            mac.update(blok);
            mac.update(info);
            mac.update(penghitung++);
            blok = mac.doFinal();
            int ambil = Math.min(blok.length, panjang - terisi);
            System.arraycopy(blok, 0, hasil, terisi, ambil);
            terisi += ambil;
        }
        Arrays.fill(prk, (byte) 0);
        return hasil;
    }

    // ---------- Transit terenkripsi di HP ----------

    private static final String ALIAS_TRANSIT = "osvyn_transit_sesi";

    private static File berkasTransit(Context ctx, int slot) {
        return new File(ctx.getFilesDir(), "transit_sesi_" + slot + ".bin");
    }

    private static SecretKey kunciTransit(boolean buatBilaBelumAda) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS_TRANSIT)) {
            return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS_TRANSIT, null)).getSecretKey();
        }
        if (!buatBilaBelumAda) return null;
        KeyGenerator kg = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(ALIAS_TRANSIT,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    private static void tulisTransit(Context ctx, int slot, byte[] terang)
            throws Exception {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, kunciTransit(true));
            byte[] iv = cipher.getIV();
            byte[] sandi = cipher.doFinal(terang);
            try (FileOutputStream out = new FileOutputStream(berkasTransit(ctx, slot))) {
                out.write(iv.length);
                out.write(iv);
                out.write(sandi);
            }
        } finally {
            Arrays.fill(terang, (byte) 0);
        }
    }

    /**
     * Dipanggil proses profil sesudah suffix data WebView slot
     * terpasang dan sebelum halaman dimuat: pasang sesi tertunda
     * ke CookieManager slot ini, lalu hapus salinan transit apa
     * pun hasilnya. Tanpa berkas transit, tidak melakukan apa pun.
     */
    public static void pasangSesiTertunda(Context ctx, int slot) {
        if (!JembatanKlien.edisiMaster()) return;
        File berkas = berkasTransit(ctx, slot);
        if (!berkas.exists()) return;
        byte[] terang = null;
        try {
            byte[] mentah;
            try (FileInputStream in = new FileInputStream(berkas)) {
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] potong = new byte[4096];
                int n;
                while ((n = in.read(potong)) != -1) bos.write(potong, 0, n);
                mentah = bos.toByteArray();
            }
            int panjangIv = mentah[0] & 0xFF;
            byte[] iv = Arrays.copyOfRange(mentah, 1, 1 + panjangIv);
            byte[] sandi = Arrays.copyOfRange(mentah, 1 + panjangIv, mentah.length);
            SecretKey kunci = kunciTransit(false);
            if (kunci == null) return;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, kunci, new GCMParameterSpec(128, iv));
            terang = cipher.doFinal(sandi);
            JSONObject transit = new JSONObject(
                    new String(terang, StandardCharsets.UTF_8));
            if (transit.optLong("kedaluwarsa_ms", 0) <= System.currentTimeMillis()) {
                return;
            }
            JSONArray cookies = transit.optJSONArray("cookies");
            if (cookies == null || !domainSah(cookies)) return;
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            for (int i = 0; i < cookies.length(); i++) {
                JSONObject c = cookies.optJSONObject(i);
                if (c == null) continue;
                String domain = c.optString("domain", "");
                String tuan = domain.startsWith(".") ? domain.substring(1) : domain;
                StringBuilder nilai = new StringBuilder();
                nilai.append(c.optString("nama")).append('=')
                        .append(c.optString("nilai"));
                nilai.append("; Domain=").append(domain);
                nilai.append("; Path=").append(c.optString("path", "/"));
                if (c.optBoolean("aman", true)) nilai.append("; Secure");
                if (c.optBoolean("http_only", false)) nilai.append("; HttpOnly");
                cm.setCookie("https://" + tuan + "/", nilai.toString());
            }
            cm.flush();
        } catch (Exception ignored) {
            // Gagal tertutup: transit tetap dihapus di finally,
            // profil membuka halaman login biasa tanpa paksaan.
        } finally {
            if (terang != null) Arrays.fill(terang, (byte) 0);
            // Salinan transit dihapus sesudah diterima, berhasil
            // maupun gagal.
            berkas.delete();
        }
    }
}
