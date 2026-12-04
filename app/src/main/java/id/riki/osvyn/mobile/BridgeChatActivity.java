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
        TextView baru = tv("+ Chat baru", 14, Color.WHITE, Fonts.semibold(this));
        baru.setGravity(Gravity.CENTER);
        baru.setBackground(Ui.press(NavBar.AKSEN, 0xFF1F55C4, dp(12), 0));
        baru.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        blp.topMargin = dp(10);
        blp.bottomMargin = dp(4);
        baru.setLayoutParams(blp);
        baru.setOnClickListener(v -> {
            Ui.haptic(v);
            pilihProfil();
        });
        daftar.addView(baru);

        JSONArray arr = r.optJSONArray("percakapan");
        if (arr == null || arr.length() == 0) {
            daftar.addView(catatan("Belum ada percakapan. Mulai chat baru, atau buka Bridge di Hub."));
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject c = arr.optJSONObject(i);
            if (c != null) daftar.addView(barisPercakapan(c));
        }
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
            menunggu = "master".equals(cuplikan.optString("dari"))
                    && "berjalan".equals(c.optString("status"));
        }
        if (menunggu) pratinjau = nama + " sedang menjawab...";
        else if (BridgeState.bisuPercakapan(this, id)) pratinjau = "Dibisukan";
        else if (pratinjau.length() > 90) pratinjau = pratinjau.substring(0, 90) + "...";

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(PANEL, darkTheme ? 0xFF1E1E24 : 0xFFF4F4F7, dp(14), GARIS));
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

    private void pilihProfil() {
        new Thread(() -> {
            JSONObject r = JembatanKlien.get(this, "/v1/profiles", 4000, 8000);
            handler.post(() -> {
                if (r == null) {
                    statusTv.setText("Daftar profil tidak terjangkau.");
                    return;
                }
                JSONArray arr = r.optJSONArray("profil");
                android.app.Dialog dlg = new android.app.Dialog(this);
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(round(PANEL, 16, 0));
                card.setPadding(dp(20), dp(16), dp(20), dp(14));
                card.addView(tv("Chat dengan profil", 16, INK, Fonts.semibold(this)));
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject p = arr.optJSONObject(i);
                        if (p == null) continue;
                        String pid = p.optString("id");
                        String pnama = p.optString("nama", pid);
                        if ("master".equals(pid)) continue;
                        TextView t = tv(pnama + "  ·  " + p.optString("status", ""),
                                15, INK, Fonts.regular(this));
                        t.setPadding(dp(4), dp(13), dp(4), dp(13));
                        t.setOnClickListener(v -> {
                            dlg.dismiss();
                            Intent in = new Intent(this, BridgeRoomActivity.class);
                            in.putExtra("conv", 0);
                            in.putExtra("nama", pnama);
                            in.putExtra("lawan", pid);
                            in.putExtra("grup", false);
                            startActivity(in);
                        });
                        card.addView(t);
                    }
                }
                dlg.setContentView(card);
                if (dlg.getWindow() != null) {
                    dlg.getWindow().setBackgroundDrawable(
                            new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
                    dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    dlg.getWindow().setGravity(Gravity.BOTTOM);
                }
                dlg.show();
            });
        }).start();
    }
}
