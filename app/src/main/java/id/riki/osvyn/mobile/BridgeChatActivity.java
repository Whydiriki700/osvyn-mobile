package id.riki.osvyn.mobile;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Chat tab (1.8.0): the phone as a client of the same PC Bridge the
 * Hub shows. The conversation list, the transcripts and the sends
 * all come from the Bridge API, so a conversation started here
 * continues in the Hub and the other way around. Master's side of
 * every conversation is the same "master" identity the Hub uses.
 */
public class BridgeChatActivity extends TabDasar {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout daftar;
    private TextView statusTv;
    private LinearLayout pita;
    private boolean pernahBerhasil = false;
    private JSONArray profilBridge;
    private java.util.Map<String, android.graphics.Bitmap> fotoMap =
            new java.util.HashMap<>();
    private boolean jalan = false;
    private final Runnable putaran = new Runnable() {
        @Override public void run() {
            muat();
            if (jalan) handler.postDelayed(this, 5000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bingkai(NavBar.CHAT, "Chat");
        statusTv = tv("", 12, INK3, null);
        isi.addView(statusTv);
        pita = pitaLuring(this::muat);
        isi.addView(pita);
        daftar = new LinearLayout(this);
        daftar.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(8);
        daftar.setLayoutParams(dlp);
        isi.addView(daftar);
        daftar.addView(rangkaDaftar(4));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bahasa.pohon(this, getWindow().getDecorView());
        jalan = true;
        handler.post(putaran);
    }

    @Override
    protected void onPause() {
        super.onPause();
        jalan = false;
        handler.removeCallbacks(putaran);
    }

    private void muat() {
        if (!JembatanKlien.terpasang(this)) {
            statusTv.setText("Belum terhubung ke Hub. Pasang perangkat dulu di halaman Profil.");
            daftar.removeAllViews();
            daftar.addView(barisMenu("Pasang perangkat", null, v ->
                    startActivity(new Intent(this, MainActivity.class))));
            return;
        }
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/conversations", 4000, 8000);
            JSONObject pr = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            if (pr != null) profilBridge = pr.optJSONArray("profil");
            java.util.Map<String, android.graphics.Bitmap> foto =
                    pr == null ? fotoMap : petaFoto(pr.optJSONArray("profil"));
            handler.post(() -> gambar(r, foto));
        }).start();
    }

    private void gambar(JSONObject r, java.util.Map<String, android.graphics.Bitmap> foto) {
        if (r == null) {
            // Offline: the last content stays; only the ribbon shows.
            pita.setVisibility(View.VISIBLE);
            if (!pernahBerhasil) {
                daftar.removeAllViews();
                daftar.addView(catatan("Belum ada data. Periksa Hub di PC dan koneksi Tailscale."));
            }
            return;
        }
        pita.setVisibility(View.GONE);
        pernahBerhasil = true;
        fotoMap = foto;
        daftar.removeAllViews();
        statusTv.setText("Terhubung ke Bridge di PC.");
        // Muatan profil terakhir disimpan untuk sheet buat grup.
        // Paket poles 1.3 tahap 7 (perintah Master 2026-12-08):
        // tombol chat baru IKON SAJA, tidak lagi tombol biru
        // panjang; perilaku persis sama (dialog pilih profil).
        android.widget.ImageView baru = new android.widget.ImageView(this);
        baru.setImageResource(R.drawable.ic_paket_tambah);
        baru.setBackground(Ui.press(NavBar.AKSEN, 0xFF1F55C4, dp(12), 0));
        baru.setPadding(dp(12), dp(12), dp(12), dp(12));
        baru.setContentDescription("Chat baru");
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(48), dp(48));
        blp.topMargin = dp(10);
        blp.bottomMargin = dp(4);
        baru.setLayoutParams(blp);
        baru.setOnClickListener(v -> {
            Ui.haptic(v);
            pilihProfil();
        });
        daftar.addView(baru);

        JSONArray arr = r.optJSONArray("percakapan");
        java.util.List<JSONObject> grups = new java.util.ArrayList<>();
        java.util.List<JSONObject> satu = new java.util.ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject c = arr.optJSONObject(i);
                if (c == null) continue;
                if (c.optBoolean("grup")) grups.add(c); else satu.add(c);
            }
        }
        // Section GRUP (paket grup 1.4, arah VD): di bawah baris
        // koneksi, di atas daftar 1:1 berkepala PERCAKAPAN.
        daftar.addView(kepalaSectionGrup(grups.size()));
        if (grups.isEmpty()) {
            daftar.addView(barisGrupKosong());
        } else {
            for (JSONObject c : grups) daftar.addView(barisGrup(c));
        }
        daftar.addView(kepalaSectionTeks("PERCAKAPAN"));
        if (satu.isEmpty()) {
            daftar.addView(catatan("Belum ada percakapan. Mulai chat baru, atau buka Bridge di Hub."));
            return;
        }
        for (JSONObject c : satu) daftar.addView(barisPercakapan(c));
    }

    private TextView kepalaSectionTeks(String teks) {
        TextView t = tv(teks, 11, INK2, Fonts.mono(this));
        t.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22);
        lp.bottomMargin = dp(2);
        t.setLayoutParams(lp);
        return t;
    }

    private View kepalaSectionGrup(int jumlah) {
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        baris.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(18);
        baris.setLayoutParams(blp);
        TextView t = tv("GRUP · " + jumlah, 11, INK2, Fonts.mono(this));
        t.setLetterSpacing(0.08f);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        baris.addView(t);
        android.widget.ImageView plus = new android.widget.ImageView(this);
        plus.setImageResource(R.drawable.ic_paket_tambah);
        plus.setColorFilter(INK2);
        plus.setBackground(round(GRAY_BG, dp(10), 0));
        plus.setPadding(dp(7), dp(7), dp(7), dp(7));
        plus.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        plus.setContentDescription("Buat grup");
        plus.setOnClickListener(v -> { Ui.haptic(v); sheetBuatGrup(); });
        baris.addView(plus);
        return baris;
    }

    private View barisGrupKosong() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);
        android.widget.ImageView ikon = new android.widget.ImageView(this);
        ikon.setImageResource(R.drawable.ic_paket_grup);
        ikon.setColorFilter(INK3);
        ikon.setBackground(round(GRAY_BG, dp(12), 0));
        ikon.setPadding(dp(12), dp(12), dp(12), dp(12));
        ikon.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        row.addView(ikon);
        TextView t = tv("Belum ada grup", 14, INK2, Fonts.bodySemibold(this));
        t.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        t.setPadding(dp(12), 0, dp(4), 0);
        row.addView(t);
        TextView aksi = tv("Buat grup", 13, NavBar.AKSEN, Fonts.semibold(this));
        row.addView(aksi);
        row.setOnClickListener(v -> { Ui.haptic(v); sheetBuatGrup(); });
        return row;
    }

    /** Ubin mini anggota untuk gugus grup (foto atau inisial). */
    private View ubinMiniGrup(String idProfil, String namaProfil) {
        android.graphics.Bitmap foto = fotoMap.get(idProfil);
        if (foto != null) {
            android.widget.ImageView fiv = new android.widget.ImageView(this);
            fiv.setImageBitmap(foto);
            fiv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            final int rr = 8;
            fiv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(rr));
                }
            });
            fiv.setClipToOutline(true);
            return fiv;
        }
        TextView av = new TextView(this);
        av.setText(namaProfil.trim().isEmpty() ? "?"
                : namaProfil.trim().substring(0, 1).toUpperCase());
        int warna = ProfileStore.AURA[Math.abs(namaProfil.hashCode()) % ProfileStore.AURA.length];
        av.setTextColor(warna);
        av.setTextSize(10);
        av.setTypeface(Fonts.bodySemibold(this));
        av.setGravity(Gravity.CENTER);
        GradientDrawable latar = new GradientDrawable();
        latar.setColor(Color.argb(28, Color.red(warna), Color.green(warna), Color.blue(warna)));
        latar.setCornerRadius(dp(8));
        latar.setStroke(dp(2), PANEL);
        av.setBackground(latar);
        return av;
    }

    private String formatWaktuGrup(long ms) {
        if (ms <= 0) return "";
        java.util.Calendar kini = java.util.Calendar.getInstance();
        java.util.Calendar w = java.util.Calendar.getInstance();
        w.setTimeInMillis(ms);
        if (kini.get(java.util.Calendar.YEAR) == w.get(java.util.Calendar.YEAR)
                && kini.get(java.util.Calendar.DAY_OF_YEAR) == w.get(java.util.Calendar.DAY_OF_YEAR)) {
            return new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                    .format(new java.util.Date(ms));
        }
        kini.add(java.util.Calendar.DAY_OF_YEAR, -1);
        if (kini.get(java.util.Calendar.YEAR) == w.get(java.util.Calendar.YEAR)
                && kini.get(java.util.Calendar.DAY_OF_YEAR) == w.get(java.util.Calendar.DAY_OF_YEAR)) {
            return "Kemarin";
        }
        return new java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault())
                .format(new java.util.Date(ms));
    }

    private View barisGrup(JSONObject c) {
        int id = c.optInt("id");
        String nama = c.optString("nama", "Grup");
        JSONArray anggota = c.optJSONArray("anggota");
        JSONArray anggotaNama = c.optJSONArray("anggota_nama");
        int nAnggota = anggota == null ? 0 : anggota.length();
        JSONObject cuplikan = c.optJSONObject("cuplikan");
        String pratinjau;
        long waktu = 0;
        if (cuplikan != null) {
            String dari = cuplikan.optString("dari", "");
            String namaDari = "master".equals(dari) ? "Master" : dari;
            if (anggota != null && anggotaNama != null) {
                for (int i = 0; i < anggota.length(); i++) {
                    if (dari.equals(anggota.optString(i))) {
                        namaDari = anggotaNama.optString(i, dari);
                        break;
                    }
                }
            }
            if ("master".equals(dari)) namaDari = "Master";
            pratinjau = namaDari + ": " + cuplikan.optString("teks", "");
            waktu = cuplikan.optLong("waktu", 0);
        } else {
            pratinjau = "Grup baru · " + nAnggota + " anggota";
        }
        if (BridgeState.bisuPercakapan(this, id)) pratinjau = "Dibisukan";

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);

        // Ubin gugus: hingga tiga ubin mini diagonal bercincin
        // tanah halaman; kurang dari dua anggota dikenal = satu
        // ubin inisial nama grup.
        android.widget.FrameLayout gugus = new android.widget.FrameLayout(this);
        gugus.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        if (nAnggota >= 2 && anggota != null && anggotaNama != null) {
            int[][] pos = { {0, 0}, {22, 22}, {0, 22} };
            int maks = Math.min(3, nAnggota);
            for (int i = maks - 1; i >= 0; i--) {
                View mini = ubinMiniGrup(anggota.optString(i), anggotaNama.optString(i, "?"));
                android.widget.FrameLayout.LayoutParams mlp =
                        new android.widget.FrameLayout.LayoutParams(dp(26), dp(26));
                mlp.leftMargin = dp(pos[i][0]);
                mlp.topMargin = dp(pos[i][1]);
                mini.setLayoutParams(mlp);
                gugus.addView(mini);
            }
        } else {
            TextView av = new TextView(this);
            av.setText(nama.trim().isEmpty() ? "?" : nama.trim().substring(0, 1).toUpperCase());
            int warna = ProfileStore.AURA[Math.abs(nama.hashCode()) % ProfileStore.AURA.length];
            av.setTextColor(warna);
            av.setTextSize(17);
            av.setTypeface(Fonts.bodySemibold(this));
            av.setGravity(Gravity.CENTER);
            GradientDrawable latar = new GradientDrawable();
            latar.setColor(Color.argb(28, Color.red(warna), Color.green(warna), Color.blue(warna)));
            latar.setCornerRadius(dp(12));
            av.setBackground(latar);
            gugus.addView(av, new android.widget.FrameLayout.LayoutParams(dp(48), dp(48)));
        }
        row.addView(gugus);

        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        ident.setPadding(dp(12), 0, dp(4), 0);
        ident.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout barisNama = new LinearLayout(this);
        barisNama.setOrientation(LinearLayout.HORIZONTAL);
        barisNama.setGravity(Gravity.CENTER_VERTICAL);
        TextView nm = tv(nama, 15, INK, Fonts.semibold(this));
        nm.setMaxLines(1);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        barisNama.addView(nm);
        if (BridgeState.bisuPercakapan(this, id)) {
            android.widget.ImageView bisu = new android.widget.ImageView(this);
            bisu.setImageResource(R.drawable.ic_bisu);
            bisu.setColorFilter(INK3);
            LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(dp(14), dp(14));
            blp2.leftMargin = dp(6);
            bisu.setLayoutParams(blp2);
            barisNama.addView(bisu);
        }
        ident.addView(barisNama);
        TextView pv = tv(pratinjau, 12.5f, INK2, null);
        pv.setMaxLines(1);
        pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams pvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pvlp.topMargin = dp(3);
        pv.setLayoutParams(pvlp);
        ident.addView(pv);
        row.addView(ident);

        TextView wv = tv(formatWaktuGrup(waktu), 11.5f, INK3, null);
        row.addView(wv);
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            Intent in = new Intent(this, BridgeRoomActivity.class);
            in.putExtra("conv", id);
            in.putExtra("nama", nama);
            in.putExtra("lawan", "grup:" + id);
            in.putExtra("grup", true);
            startActivity(in);
        });
        return row;
    }

    private View catatan(String teks) {
        TextView t = tv(teks, 12, INK3, null);
        t.setLineSpacing(0, 1.4f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        t.setLayoutParams(lp);
        return t;
    }

    private View barisPercakapan(JSONObject c) {
        int id = c.optInt("id");
        boolean grup = c.optBoolean("grup");
        String nama;
        String lawanId;
        if (grup) {
            nama = c.optString("nama", "Grup");
            lawanId = "grup:" + id;
        } else {
            String a = c.optString("a");
            if ("master".equals(a)) {
                nama = c.optString("b_nama", c.optString("b"));
                lawanId = c.optString("b");
            } else {
                nama = c.optString("a_nama", a);
                lawanId = a;
            }
        }
        JSONObject cuplikan = c.optJSONObject("cuplikan");
        String pratinjau = "";
        boolean menunggu = false;
        if (cuplikan != null) {
            pratinjau = cuplikan.optString("teks", "");
            // Hanya kewajiban jawab aktif ruang ini; grup
            // pengumuman tanpa penjawab tidak menunggu siapa
            // pun walau statusnya berjalan (2026-12-11).
            org.json.JSONArray oleh = c.optJSONArray("menjawab_oleh");
            if (oleh != null) {
                menunggu = oleh.length() > 0;
            } else {
                menunggu = !grup
                        && "master".equals(cuplikan.optString("dari"))
                        && "berjalan".equals(c.optString("status"));
            }
        }
        if (menunggu) pratinjau = nama + " sedang menjawab...";
        else if (BridgeState.bisuPercakapan(this, id)) pratinjau = "Dibisukan";
        else if (pratinjau.length() > 90) pratinjau = pratinjau.substring(0, 90) + "...";

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);

        android.graphics.Bitmap fotoProfil = grup ? null : fotoMap.get(lawanId);
        if (fotoProfil != null) {
            android.widget.ImageView fiv = new android.widget.ImageView(this);
            fiv.setImageBitmap(fotoProfil);
            fiv.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(fiv);
        } else {
            TextView av = new TextView(this);
            av.setText(nama.trim().isEmpty() ? "?" : nama.trim().substring(0, 1).toUpperCase());
            av.setTextColor(Color.WHITE);
            av.setTextSize(15);
            av.setTypeface(Fonts.semibold(this));
            av.setGravity(Gravity.CENTER);
            GradientDrawable ac = new GradientDrawable();
            ac.setShape(GradientDrawable.OVAL);
            ac.setColor(ProfileStore.AURA[Math.abs(nama.hashCode()) % ProfileStore.AURA.length]);
            av.setBackground(ac);
            av.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(av);
        }

        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        ident.setPadding(dp(12), 0, dp(4), 0);
        ident.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nm = tv(nama + (grup ? " · Grup" : ""), 16, INK, Fonts.semibold(this));
        nm.setMaxLines(1);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ident.addView(nm);
        TextView pv = tv(pratinjau, 12, menunggu ? NavBar.AKSEN : INK3, null);
        pv.setMaxLines(1);
        pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams pvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pvlp.topMargin = dp(3);
        pv.setLayoutParams(pvlp);
        ident.addView(pv);
        row.addView(ident);

        if (BridgeState.bisuPercakapan(this, id)) {
            android.widget.ImageView bisu = new android.widget.ImageView(this);
            bisu.setImageResource(R.drawable.ic_bisu);
            bisu.setColorFilter(INK3);
            bisu.setLayoutParams(new LinearLayout.LayoutParams(dp(18), dp(18)));
            row.addView(bisu);
        }
        final String fNama = nama;
        final String fLawan = lawanId;
        final boolean fGrup = grup;
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            Intent in = new Intent(this, BridgeRoomActivity.class);
            in.putExtra("conv", id);
            in.putExtra("nama", fNama);
            in.putExtra("lawan", fLawan);
            in.putExtra("grup", fGrup);
            startActivity(in);
        });
        return row;
    }

    /** Pemilih "Chat dengan profil" (revisi paket preview
     *  Mobile, ACC Master 2026-12-09; arah VD + audit FE):
     *  sheet bawah berbahasa sheet buat grup (tanah sheetBg,
     *  radius atas 32, pegangan, jendela 85 persen), kepala +
     *  hitungan mono, kolom cari keluarga search rumah,
     *  daftar berkelompok BANGUN lalu TIDUR dengan avatar
     *  44dp (foto petaFoto atau inisial oval AURA), titik +
     *  kata status, baris tidur berkekuatan penuh dan tetap
     *  bisa diketuk. Data tetap dibaca segar saat dibuka
     *  (perilaku lama) dan kontrak klik dipertahankan
     *  persis: dismiss lalu BridgeRoomActivity conv=0. */
    private void pilihProfil() {
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            handler.post(() -> {
                if (r == null || r.optJSONArray("profil") == null) {
                    statusTv.setText("Daftar profil tidak terjangkau.");
                    return;
                }
                final JSONArray arr = r.optJSONArray("profil");
                final java.util.Map<String, android.graphics.Bitmap> foto = petaFoto(arr);
                int total = 0;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject p = arr.optJSONObject(i);
                    if (p == null) continue;
                    String pid = p.optString("id");
                    if (!"master".equals(pid) && !pid.isEmpty()) total++;
                }
                final int totalProfil = total;
                android.app.Dialog dlg = new android.app.Dialog(this);
                LinearLayout kartu = new LinearLayout(this);
                kartu.setOrientation(LinearLayout.VERTICAL);
                GradientDrawable latar = new GradientDrawable();
                latar.setColor(palet.sheetBg);
                latar.setCornerRadii(new float[]{dp(32), dp(32), dp(32), dp(32), 0, 0, 0, 0});
                kartu.setBackground(latar);
                kartu.setPadding(dp(20), dp(10), dp(20), dp(18));
                LinearLayout pegangan = new LinearLayout(this);
                pegangan.setGravity(Gravity.CENTER);
                View peg = new View(this);
                GradientDrawable pegLatar = new GradientDrawable();
                pegLatar.setColor(INK3);
                pegLatar.setCornerRadius(dp(3));
                peg.setBackground(pegLatar);
                peg.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(5)));
                pegangan.addView(peg);
                pegangan.setPadding(0, dp(2), 0, dp(10));
                kartu.addView(pegangan);

                LinearLayout kepala = new LinearLayout(this);
                kepala.setOrientation(LinearLayout.HORIZONTAL);
                kepala.setGravity(Gravity.CENTER_VERTICAL);
                TextView judul = tv("Chat dengan profil", 17, INK, Fonts.semibold(this));
                judul.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                kepala.addView(judul);
                android.widget.ImageView tutup = new android.widget.ImageView(this);
                tutup.setImageResource(R.drawable.ic_paket_tambah);
                tutup.setRotation(45);
                tutup.setColorFilter(INK2);
                tutup.setBackground(round(GRAY_BG, dp(10), 0));
                tutup.setPadding(dp(7), dp(7), dp(7), dp(7));
                tutup.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
                tutup.setOnClickListener(v -> dlg.dismiss());
                kepala.addView(tutup);
                kartu.addView(kepala);

                final TextView hitung = tv(totalProfil + " PROFIL", 11, INK2, Fonts.mono(this));
                hitung.setLetterSpacing(0.08f);
                LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                hlp.topMargin = dp(14);
                hlp.bottomMargin = dp(4);
                hitung.setLayoutParams(hlp);
                kartu.addView(hitung);

                android.widget.FrameLayout bungkusCari = new android.widget.FrameLayout(this);
                final android.widget.EditText cari = new android.widget.EditText(this);
                cari.setHint("Cari profil...");
                cari.setSingleLine(true);
                cari.setTextColor(INK);
                cari.setHintTextColor(INK3);
                cari.setTextSize(14);
                cari.setTypeface(Fonts.regular(this));
                cari.setBackground(round(GRAY_BG, 14, 0));
                cari.setPadding(dp(38), dp(10), dp(38), dp(10));
                bungkusCari.addView(cari, new android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                android.widget.ImageView ikonCari = new android.widget.ImageView(this);
                ikonCari.setImageResource(R.drawable.ic_paket_cari);
                ikonCari.setColorFilter(INK3);
                android.widget.FrameLayout.LayoutParams iclp = new android.widget.FrameLayout.LayoutParams(dp(18), dp(18));
                iclp.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
                iclp.leftMargin = dp(12);
                ikonCari.setLayoutParams(iclp);
                bungkusCari.addView(ikonCari);
                final TextView hapus = tv("×", 17, INK2, null);
                hapus.setGravity(Gravity.CENTER);
                android.widget.FrameLayout.LayoutParams hplp = new android.widget.FrameLayout.LayoutParams(dp(32), dp(32));
                hplp.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
                hplp.rightMargin = dp(4);
                hapus.setLayoutParams(hplp);
                hapus.setVisibility(View.GONE);
                hapus.setOnClickListener(v -> { Ui.haptic(v); cari.setText(""); });
                bungkusCari.addView(hapus);
                kartu.addView(bungkusCari);

                android.widget.ScrollView gulir = new android.widget.ScrollView(this);
                final LinearLayout daftar = new LinearLayout(this);
                daftar.setOrientation(LinearLayout.VERTICAL);
                gulir.addView(daftar);
                gulir.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
                kartu.addView(gulir);

                final Runnable[] segarRef = new Runnable[1];
                segarRef[0] = () -> {
                    String q = cari.getText().toString().trim()
                            .toLowerCase(java.util.Locale.ROOT);
                    hapus.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                    daftar.removeAllViews();
                    String[] labelSection = { "BANGUN", "TIDUR" };
                    int tampil = 0;
                    for (int s = 0; s < 2; s++) {
                        java.util.List<JSONObject> isi = new java.util.ArrayList<>();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject p = arr.optJSONObject(i);
                            if (p == null) continue;
                            String pid = p.optString("id");
                            if ("master".equals(pid) || pid.isEmpty()) continue;
                            String st = p.optString("status", "");
                            boolean bangun = "aktif".equals(st) || "dibuka".equals(st);
                            if ((s == 0) != bangun) continue;
                            String pnama = p.optString("nama", pid);
                            if (!q.isEmpty() && !pnama.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
                            isi.add(p);
                        }
                        if (isi.isEmpty()) continue;
                        daftar.addView(kepalaSectionTeks(labelSection[s] + " · " + isi.size()));
                        for (JSONObject p : isi) {
                            daftar.addView(barisPemilihProfil(p, foto, dlg));
                            tampil++;
                        }
                    }
                    if (tampil == 0) {
                        TextView kosong = tv("Tidak ada profil bernama itu", 13, INK2, null);
                        kosong.setGravity(Gravity.CENTER);
                        kosong.setPadding(0, dp(22), 0, dp(22));
                        kosong.setOnClickListener(v -> cari.setText(""));
                        daftar.addView(kosong);
                    }
                    hitung.setText(q.isEmpty()
                            ? totalProfil + " PROFIL"
                            : tampil + " DARI " + totalProfil + " PROFIL");
                };
                cari.addTextChangedListener(new android.text.TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                    public void onTextChanged(CharSequence s, int a, int b, int c) { segarRef[0].run(); }
                    public void afterTextChanged(android.text.Editable s) {}
                });
                segarRef[0].run();
                dlg.setContentView(kartu);
                if (dlg.getWindow() != null) {
                    dlg.getWindow().setBackgroundDrawable(
                            new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
                    int tinggi = (int) (getResources().getDisplayMetrics().heightPixels * 0.85);
                    dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, tinggi);
                    dlg.getWindow().setGravity(Gravity.BOTTOM);
                    dlg.getWindow().setSoftInputMode(
                            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                }
                dlg.show();
            });
        }).start();
    }

    /** Satu baris pemilih profil (bahasa baris percakapan):
     *  kartu PANEL Ui.press, avatar 44dp, nama semibold 16,
     *  titik + kata status; klik mempertahankan kontrak lama
     *  pemilih (dismiss, lalu ruang chat conv=0). */
    private View barisPemilihProfil(JSONObject p, java.util.Map<String, android.graphics.Bitmap> foto,
                                    android.app.Dialog dlg) {
        final String pid = p.optString("id");
        final String pnama = p.optString("nama", pid);
        String st = p.optString("status", "");
        boolean bangun = "aktif".equals(st) || "dibuka".equals(st);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);
        android.graphics.Bitmap f = foto.get(pid);
        if (f != null) {
            android.widget.ImageView fiv = new android.widget.ImageView(this);
            fiv.setImageBitmap(f);
            fiv.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(fiv);
        } else {
            TextView av = new TextView(this);
            av.setText(pnama.trim().isEmpty() ? "?" : pnama.trim().substring(0, 1).toUpperCase());
            av.setTextColor(Color.WHITE);
            av.setTextSize(15);
            av.setTypeface(Fonts.semibold(this));
            av.setGravity(Gravity.CENTER);
            GradientDrawable ac = new GradientDrawable();
            ac.setShape(GradientDrawable.OVAL);
            ac.setColor(ProfileStore.AURA[Math.abs(pnama.hashCode()) % ProfileStore.AURA.length]);
            av.setBackground(ac);
            av.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(av);
        }
        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        ident.setPadding(dp(12), 0, dp(4), 0);
        ident.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nm = tv(pnama, 16, INK, Fonts.semibold(this));
        nm.setMaxLines(1);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ident.addView(nm);
        LinearLayout barisStatus = new LinearLayout(this);
        barisStatus.setOrientation(LinearLayout.HORIZONTAL);
        barisStatus.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams bslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bslp.topMargin = dp(3);
        barisStatus.setLayoutParams(bslp);
        View titik = new View(this);
        GradientDrawable tl = new GradientDrawable();
        tl.setShape(GradientDrawable.OVAL);
        tl.setColor(bangun ? palet.green : INK3);
        titik.setBackground(tl);
        titik.setLayoutParams(new LinearLayout.LayoutParams(dp(8), dp(8)));
        barisStatus.addView(titik);
        TextView kata = tv(bangun ? "Bangun" : ("belum".equals(st) ? "Belum dibuka" : "Tidur"),
                12, INK2, null);
        kata.setPadding(dp(7), 0, 0, 0);
        barisStatus.addView(kata);
        ident.addView(barisStatus);
        row.addView(ident);
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            dlg.dismiss();
            Intent in = new Intent(this, BridgeRoomActivity.class);
            in.putExtra("conv", 0);
            in.putExtra("nama", pnama);
            in.putExtra("lawan", pid);
            in.putExtra("grup", false);
            startActivity(in);
        });
        return row;
    }

    // ================= Paket grup 1.4: sheet buat grup =================

    /** Sheet buat grup (arah VD + disiplin audit FE): nama, pilih
     *  profil satu per satu dari muatan /v1/profiles ke strip
     *  keping, minimum DUA anggota ditegakkan klien, tombol Buat
     *  mati selama panggilan terbang, tanpa retry otomatis, teks
     *  galat server tampil apa adanya. */
    private void sheetBuatGrup() {
        if (profilBridge == null) {
            statusTv.setText("Daftar profil tidak terjangkau.");
            return;
        }
        final java.util.LinkedHashMap<String, String> terpilih =
                new java.util.LinkedHashMap<>();
        final boolean[] sedangBuat = { false };
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout kartu = new LinearLayout(this);
        kartu.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable latar = new GradientDrawable();
        latar.setColor(palet.sheetBg);
        latar.setCornerRadii(new float[]{dp(32), dp(32), dp(32), dp(32), 0, 0, 0, 0});
        kartu.setBackground(latar);
        kartu.setPadding(dp(20), dp(10), dp(20), dp(18));
        LinearLayout pegangan = new LinearLayout(this);
        pegangan.setGravity(Gravity.CENTER);
        View peg = new View(this);
        GradientDrawable pegLatar = new GradientDrawable();
        pegLatar.setColor(INK3);
        pegLatar.setCornerRadius(dp(3));
        peg.setBackground(pegLatar);
        peg.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(5)));
        pegangan.addView(peg);
        pegangan.setPadding(0, dp(2), 0, dp(10));
        kartu.addView(pegangan);

        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        TextView judul = tv("Buat grup", 17, INK, Fonts.semibold(this));
        judul.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        kepala.addView(judul);
        android.widget.ImageView tutup = new android.widget.ImageView(this);
        tutup.setImageResource(R.drawable.ic_paket_tambah);
        tutup.setRotation(45);
        tutup.setColorFilter(INK2);
        tutup.setBackground(round(GRAY_BG, dp(10), 0));
        tutup.setPadding(dp(7), dp(7), dp(7), dp(7));
        tutup.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        tutup.setOnClickListener(v -> dlg.dismiss());
        kepala.addView(tutup);
        kartu.addView(kepala);

        // Baris nama + ubin pratinjau inisial langsung.
        LinearLayout barisNama = new LinearLayout(this);
        barisNama.setOrientation(LinearLayout.HORIZONTAL);
        barisNama.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams bnlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bnlp.topMargin = dp(14);
        barisNama.setLayoutParams(bnlp);
        final TextView ubinNama = new TextView(this);
        ubinNama.setText("?");
        ubinNama.setTextSize(17);
        ubinNama.setTypeface(Fonts.bodySemibold(this));
        ubinNama.setGravity(Gravity.CENTER);
        ubinNama.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        barisNama.addView(ubinNama);
        final android.widget.EditText kolomNama = new android.widget.EditText(this);
        kolomNama.setHint("Nama grup");
        kolomNama.setSingleLine(true);
        kolomNama.setTextColor(INK);
        kolomNama.setHintTextColor(INK3);
        kolomNama.setTextSize(15);
        kolomNama.setTypeface(Fonts.regular(this));
        kolomNama.setBackground(round(GRAY_BG, 14, 0));
        kolomNama.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams knlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        knlp.leftMargin = dp(12);
        kolomNama.setLayoutParams(knlp);
        barisNama.addView(kolomNama);
        kartu.addView(barisNama);

        final LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setVisibility(View.GONE);
        kartu.addView(strip);

        final TextView hitung = tv("ANGGOTA · 0", 11, INK2, Fonts.mono(this));
        hitung.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(18);
        hlp.bottomMargin = dp(4);
        hitung.setLayoutParams(hlp);
        kartu.addView(hitung);

        final android.widget.EditText cari = new android.widget.EditText(this);
        cari.setHint("Cari profil");
        cari.setSingleLine(true);
        cari.setTextColor(INK);
        cari.setHintTextColor(INK3);
        cari.setTextSize(14);
        cari.setTypeface(Fonts.regular(this));
        cari.setBackground(round(GRAY_BG, 14, 0));
        cari.setPadding(dp(14), dp(10), dp(14), dp(10));
        kartu.addView(cari);

        android.widget.ScrollView gulirSheet = new android.widget.ScrollView(this);
        final LinearLayout daftarProfil = new LinearLayout(this);
        daftarProfil.setOrientation(LinearLayout.VERTICAL);
        gulirSheet.addView(daftarProfil);
        LinearLayout.LayoutParams gslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        gulirSheet.setLayoutParams(gslp);
        kartu.addView(gulirSheet);

        final TextView galat = tv("", 12.5f, palet.red, null);
        galat.setVisibility(View.GONE);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = dp(10);
        galat.setLayoutParams(glp);
        kartu.addView(galat);

        final TextView buat = tv("Buat grup", 15, Color.WHITE, Fonts.semibold(this));
        buat.setGravity(Gravity.CENTER);
        buat.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams bulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bulp.topMargin = dp(10);
        buat.setLayoutParams(bulp);
        kartu.addView(buat);

        final Runnable[] segarRef = new Runnable[1];
        segarRef[0] = () -> {
            // Ubin pratinjau nama.
            String namaKini = kolomNama.getText().toString().trim();
            String huruf = namaKini.isEmpty() ? "?" : namaKini.substring(0, 1).toUpperCase();
            int warnaNama = ProfileStore.AURA[Math.abs(
                    (namaKini.isEmpty() ? "grup" : namaKini).hashCode()) % ProfileStore.AURA.length];
            ubinNama.setText(huruf);
            ubinNama.setTextColor(warnaNama);
            GradientDrawable ubinLatar = new GradientDrawable();
            ubinLatar.setColor(Color.argb(28, Color.red(warnaNama),
                    Color.green(warnaNama), Color.blue(warnaNama)));
            ubinLatar.setCornerRadius(dp(12));
            ubinNama.setBackground(ubinLatar);
            // Strip keping anggota (membungkus, diukur dari teks).
            strip.removeAllViews();
            strip.setVisibility(terpilih.isEmpty() ? View.GONE : View.VISIBLE);
            if (!terpilih.isEmpty()) {
                android.graphics.Paint pengukur = new android.graphics.Paint();
                pengukur.setTypeface(Fonts.bodySemibold(this));
                pengukur.setTextSize(dp(12.5f));
                int lebarMaks = getResources().getDisplayMetrics().widthPixels - dp(40);
                LinearLayout barisKeping = null;
                int lebarBaris = 0;
                for (java.util.Map.Entry<String, String> e : terpilih.entrySet()) {
                    int lebarKeping = dp(30) + (int) pengukur.measureText(e.getValue()) + dp(30);
                    if (barisKeping == null || lebarBaris + lebarKeping > lebarMaks) {
                        barisKeping = new LinearLayout(this);
                        barisKeping.setOrientation(LinearLayout.HORIZONTAL);
                        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                        rlp.topMargin = dp(8);
                        barisKeping.setLayoutParams(rlp);
                        strip.addView(barisKeping);
                        lebarBaris = 0;
                    }
                    barisKeping.addView(kepingAnggota(e.getKey(), e.getValue(),
                            () -> { terpilih.remove(e.getKey()); segarRef[0].run(); }));
                    lebarBaris += lebarKeping + dp(8);
                }
            }
            hitung.setText("ANGGOTA · " + terpilih.size());
            // Daftar pilih per section BANGUN / TIDUR.
            daftarProfil.removeAllViews();
            String q = cari.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            String[] labelSection = { "BANGUN", "TIDUR" };
            for (int s = 0; s < 2; s++) {
                java.util.List<JSONObject> isiSection = new java.util.ArrayList<>();
                for (int i = 0; i < profilBridge.length(); i++) {
                    JSONObject p = profilBridge.optJSONObject(i);
                    if (p == null) continue;
                    String pid = p.optString("id");
                    if ("master".equals(pid) || pid.isEmpty()) continue;
                    String st = p.optString("status", "");
                    boolean bangun = "aktif".equals(st) || "dibuka".equals(st);
                    if ((s == 0) != bangun) continue;
                    String pnama = p.optString("nama", pid);
                    if (!q.isEmpty() && !pnama.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
                    isiSection.add(p);
                }
                if (isiSection.isEmpty()) continue;
                daftarProfil.addView(kepalaSectionTeks(labelSection[s] + " · " + isiSection.size()));
                for (JSONObject p : isiSection) {
                    daftarProfil.addView(barisPilihProfil(p, terpilih, segarRef[0]));
                }
            }
            boolean siap = !namaKini.isEmpty() && terpilih.size() >= 2 && !sedangBuat[0];
            buat.setEnabled(siap);
            buat.setText(sedangBuat[0] ? "Membuat..." : "Buat grup");
            buat.setTextColor(siap || sedangBuat[0] ? Color.WHITE : INK3);
            buat.setBackground(round(siap || sedangBuat[0] ? NavBar.AKSEN : GRAY_BG, dp(14), 0));
        };
        kolomNama.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { segarRef[0].run(); }
            public void afterTextChanged(android.text.Editable s) {}
        });
        cari.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { segarRef[0].run(); }
            public void afterTextChanged(android.text.Editable s) {}
        });
        buat.setOnClickListener(v -> {
            String namaKini = kolomNama.getText().toString().trim();
            if (namaKini.isEmpty() || terpilih.size() < 2 || sedangBuat[0]) return;
            sedangBuat[0] = true;
            galat.setVisibility(View.GONE);
            segarRef[0].run();
            final JSONArray members = new JSONArray();
            for (String pid : terpilih.keySet()) members.put(pid);
            new Thread(() -> {
                JSONObject badan = new JSONObject();
                try {
                    badan.put("from", "master");
                    badan.put("name", namaKini);
                    badan.put("members", members);
                } catch (Exception ignored) {}
                int[] status = new int[1];
                JSONObject hasil = JembatanKlien.postRinci(this, "/v1/groups", badan, status);
                handler.post(() -> {
                    sedangBuat[0] = false;
                    if (status[0] == 200 && hasil != null) {
                        dlg.dismiss();
                        muat();
                    } else {
                        String pesan = hasil != null
                                ? hasil.optString("error", "") : "";
                        if (pesan.isEmpty()) {
                            pesan = status[0] == 0
                                    ? "Hub tidak terjangkau. Periksa koneksi ke PC."
                                    : "Gagal membuat grup (HTTP " + status[0] + ")";
                        }
                        galat.setText(pesan);
                        galat.setVisibility(View.VISIBLE);
                        segarRef[0].run();
                    }
                });
            }).start();
        });
        segarRef[0].run();
        dlg.setContentView(kartu);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int tinggi = (int) (getResources().getDisplayMetrics().heightPixels * 0.85);
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, tinggi);
            dlg.getWindow().setGravity(Gravity.BOTTOM);
            dlg.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dlg.show();
        kolomNama.requestFocus();
    }

    private View kepingAnggota(String pid, String pnama, Runnable lepas) {
        LinearLayout keping = new LinearLayout(this);
        keping.setOrientation(LinearLayout.HORIZONTAL);
        keping.setGravity(Gravity.CENTER_VERTICAL);
        keping.setBackground(round(GRAY_BG, dp(999), 0));
        keping.setPadding(dp(4), dp(3), dp(8), dp(3));
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.rightMargin = dp(8);
        keping.setLayoutParams(klp);
        View mini = ubinMiniGrup(pid, pnama);
        mini.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        keping.addView(mini);
        TextView nm = tv(pnama, 12.5f, INK, Fonts.bodySemibold(this));
        nm.setPadding(dp(6), 0, dp(6), 0);
        keping.addView(nm);
        TextView x = tv("×", 14, INK3, null);
        x.setOnClickListener(v -> { Ui.haptic(v); lepas.run(); });
        keping.addView(x);
        return keping;
    }

    private View barisPilihProfil(JSONObject p, java.util.Map<String, String> terpilih,
                                   Runnable segar) {
        String pid = p.optString("id");
        String pnama = p.optString("nama", pid);
        String st = p.optString("status", "");
        boolean dipilih = terpilih.containsKey(pid);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (dipilih) {
            int aksen = NavBar.AKSEN;
            row.setBackground(round(Color.argb(26, Color.red(aksen), Color.green(aksen),
                    Color.blue(aksen)), dp(14), 0));
        } else {
            row.setBackground(Ui.press(PANEL, TEKAN, dp(14), GARIS));
        }
        row.setPadding(dp(10), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);
        View ubin = ubinMiniGrup(pid, pnama);
        ubin.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        row.addView(ubin);
        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        ident.setPadding(dp(10), 0, dp(4), 0);
        ident.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nm = tv(pnama, 14, INK, Fonts.bodySemibold(this));
        nm.setMaxLines(1);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ident.addView(nm);
        TextView chip = tv("tidur".equals(st) ? "Tidur" : ("belum".equals(st) ? "Belum dibuka" : "Aktif"),
                11, INK3, null);
        ident.addView(chip);
        row.addView(ident);
        if (dipilih) {
            android.widget.FrameLayout lencana = new android.widget.FrameLayout(this);
            GradientDrawable ll = new GradientDrawable();
            ll.setShape(GradientDrawable.OVAL);
            ll.setColor(NavBar.AKSEN);
            lencana.setBackground(ll);
            lencana.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(20)));
            android.widget.ImageView centang = new android.widget.ImageView(this);
            centang.setImageResource(R.drawable.ic_paket_centang);
            centang.setColorFilter(Color.WHITE);
            android.widget.FrameLayout.LayoutParams clp =
                    new android.widget.FrameLayout.LayoutParams(dp(12), dp(12));
            clp.gravity = Gravity.CENTER;
            centang.setLayoutParams(clp);
            lencana.addView(centang);
            row.addView(lencana);
        }
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            if (terpilih.containsKey(pid)) terpilih.remove(pid);
            else terpilih.put(pid, pnama);
            segar.run();
        });
        return row;
    }
}

