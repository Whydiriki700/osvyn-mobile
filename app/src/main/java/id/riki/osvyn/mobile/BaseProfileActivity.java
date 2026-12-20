package id.riki.osvyn.mobile;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.IntentFilter;
import android.database.Cursor;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.graphics.Color;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One Muse profile: a WebView loading muse.ai inside a dedicated process.
 *
 * Isolation: WebView.setDataDirectorySuffix() is called before any WebView
 * exists in this process, and each slot owns its process (:profileN), so the
 * suffix can never clash. Cookies and storage are therefore fully separate
 * per profile, exactly like the desktop build's per-profile data folders.
 *
 * DeepSleep: after 3 minutes in the background the page is released to
 * about:blank (RAM freed, login cookies kept on disk). Coming back reloads
 * muse.ai with the session intact.
 */
public abstract class BaseProfileActivity extends Activity {

    public static final String EXTRA_PROFILE_ID = "profile_id";
    public static final String EXTRA_PROFILE_NAME = "profile_name";
    public static final String EXTRA_SLOT = "slot";
    public static final String EXTRA_WIPE = "wipe";
    public static final String EXTRA_KELUAR_LOGIN = "keluar_login";

    private static final long DEEP_SLEEP_MS = 180_000L;
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int MEDIA_PERMISSION_REQUEST = 1002;

    protected abstract int mySlot();

    private WebView webView;
    private FrameLayout stage;
    private WebView popupView;
    private View popupBox;
    private View errorBox;
    private String failedUrl;
    private FrameLayout progressTrack;
    private View progressFill;
    private android.animation.ValueAnimator progressAnim;
    private float progressFraction = 0f;
    private boolean slept = false;
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingMediaRequest;
    private volatile boolean inForeground = false;
    private String myProfileId = "";
    private String myProfileName = "";
    private int mySlotValue = 0;
    private long lastNotifiedAt = 0L;
    private String lastNotifiedSig = "";
    // Paket poles Varian B: counts label on the fixed Semua profil
    // button, and the directory sheet's moving parts.
    private TextView semuaHitung;
    private android.app.Dialog sheetDialog;
    private LinearLayout sheetDaftar;
    private View sheetPanel;
    private View sheetScrim;

    // Paket tema (1.8.2): this chrome was hard dark in every theme.
    // It now reads the one resolver in Ui; the view references below
    // let onResume re-apply the palette when the theme changed
    // while this activity sat in the back stack (a dark bar or
    // sheet over a KRIM app is exactly the leftover surface the
    // package forbids). The sheet itself is rebuilt from the
    // palette on every open, so it never goes stale.
    private Ui.Palet palet;
    private int temaTerpasang = -1;
    private LinearLayout kromRoot;
    private LinearLayout kromBar;
    private android.graphics.drawable.GradientDrawable sprDrawable;
    private android.graphics.drawable.GradientDrawable snmDrawable;
    private ImageView gridIcon;
    private TextView semuaLabel;
    private ImageView chevIcon;
    private TextView hubTab;
    private TextView plusTab;
    private TextView reloadTab;

    /** Desktop Chrome UA: muse.ai serves Osvyn desktop a full layout;
     *  its mobile layout is what left artifact panels blank in testing. */
    static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    private final Handler handler = new Handler(Looper.getMainLooper());
    // DeepSleep since 1.3.0: the page stays loaded and its JavaScript
    // keeps running (only the renderer is waived in onPause) instead of
    // being blanked, so the message watcher keeps hearing new messages
    // while the profile is in the background, and reopening is instant.
    // The old about:blank unload would have made notifications
    // impossible. The runnable now only marks the profile as slept;
    // the Hub card text describes this state.
    private final Runnable sleepRunnable = () -> slept = true;

    // Call Mode (1.4.4): while ANOTHER profile is in a call, a
    // backgrounded profile freezes for real (page paused, watcher
    // disconnected) so the call gets the whole phone. The accepted
    // trade-off, approved by Riki: this profile's message
    // notifications pause for the length of the call and resume when
    // it ends. The check runs only while backgrounded, every 3 s,
    // against the shared call marker (CallMode); a stale marker
    // (caller died mid-call) unfreezes automatically.
    private boolean callFrozen = false;
    private final Runnable callCheckRunnable = new Runnable() {
        @Override public void run() {
            if (inForeground || webView == null) return;
            // Manual sleep (1.7.0): the Hub asked this profile to rest.
            // Honoured here, in the background-only check, and skipped
            // while this profile owns a call. Sleeping is real: the
            // page pauses and the activity finishes, so the WebView
            // and its renderer are destroyed, not parked. The watcher
            // for this profile stops hearing messages until it is
            // opened again, which is the point of putting it to sleep.
            if (mySlotValue > 0
                    && HubState.sleepRequestedAt(BaseProfileActivity.this, mySlotValue) > 0
                    && !myProfileId.equals(CallMode.freshOwner(BaseProfileActivity.this))) {
                HubState.consumeSleepRequest(BaseProfileActivity.this, mySlotValue);
                slept = true;
                webView.onPause();
                applyWatcherSuspend();
                finish();
                return;
            }
            boolean otherInCall = CallMode.freshOwnedByOther(
                    BaseProfileActivity.this, myProfileId);
            if (otherInCall && !callFrozen) {
                callFrozen = true;
                webView.onPause();
                applyWatcherSuspend();
            } else if (!otherInCall && callFrozen) {
                callFrozen = false;
                webView.onResume();
                applyWatcherSuspend();
            }
            handler.postDelayed(this, 3000);
        }
    };

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        int slot = getIntent() != null ? getIntent().getIntExtra(EXTRA_SLOT, mySlot()) : mySlot();

        // Must run before any WebView is created in this process.
        try {
            WebView.setDataDirectorySuffix("osvyn_profile_" + slot);
        } catch (IllegalStateException ignored) {
            // Process already initialised with this slot's suffix. Same slot,
            // same process, so isolation still holds.
        }

        super.onCreate(savedInstanceState);

        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_WIPE, false)) {
            wipeAndFinish(slot);
            return;
        }

        String profileName = getIntent() != null
                ? getIntent().getStringExtra(EXTRA_PROFILE_NAME) : null;
        if (profileName == null) profileName = "Profile " + slot;
        String profileId = getIntent() != null
                ? getIntent().getStringExtra(EXTRA_PROFILE_ID) : null;
        myProfileId = profileId == null ? "" : profileId;
        myProfileName = profileName;
        mySlotValue = slot;

        SectionTambahan.pasangSesiTertunda(this, slot);
        buildUi(profileName, slot);
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_KELUAR_LOGIN, false)) {
            // Keluar dan log in kembali: sesi profil ini saja dibersihkan,
            // profil lain dan data aplikasi tidak disentuh.
            try {
                WebStorage.getInstance().deleteAllData();
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(null);
                cm.flush();
                webView.clearCache(true);
                webView.clearHistory();
            } catch (Exception ignored) {
            }
            Bahasa.toast(this, "Sudah keluar, silakan log in kembali", Toast.LENGTH_LONG).show();
        }
        webView.loadUrl(ProfileStore.MUSE_URL);
    }

    private void wipeAndFinish(int slot) {
        try {
            WebStorage.getInstance().deleteAllData();
            CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(null);
            cm.flush();
            WebView dummy = null;
            // No WebView was created, so storage wipe above covers the profile.
        } catch (Exception ignored) {
        }
        try (FileOutputStream out = new FileOutputStream(ProfileStore.wipeMarker(this, slot))) {
            out.write("done".getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
        Bahasa.toast(this, "Profile data wiped", Toast.LENGTH_SHORT).show();
        finish();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void buildUi(String profileName, int slot) {
        Ui.terapkanGaya(this);
        palet = Ui.palet(this);
        temaTerpasang = palet.tema;
        getWindow().setStatusBarColor(palet.bg);
        getWindow().setNavigationBarColor(palet.bg);
        getWindow().getDecorView().setSystemUiVisibility(Ui.visibilitasBilah(this));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(palet.bg);
        kromRoot = root;

        // Paket poles (Master, 8 Dec 2026, Varian B terkunci): the
        // sliding pill bar is gone. A FIXED bar that never scrolls
        // sideways in any state: Hub tab, the "Semua profil" button
        // (grid icon + live awake/asleep counts + chevron) opening
        // the bottom-sheet directory, +, reload. Every function of
        // the old bar survives; profile switching moves into the
        // sheet (two taps, like the Hub's All Profiles pattern).
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(palet.bg);
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));
        kromBar = bar;

        TextView hub = tab("Hub", false, false);
        hubTab = hub;
        hub.setOnClickListener(v -> {
            Ui.haptic(v);
            // Straight to the Hub in one tap, however deep the profile
            // stack is: CLEAR_TOP brings the existing MainActivity to
            // the front and clears every profile activity above it.
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });
        bar.addView(hub);

        LinearLayout semua = new LinearLayout(this);
        semua.setOrientation(LinearLayout.HORIZONTAL);
        semua.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.StateListDrawable sbg = new android.graphics.drawable.StateListDrawable();
        android.graphics.drawable.GradientDrawable spr = new android.graphics.drawable.GradientDrawable();
        spr.setColor(palet.pillTekan); spr.setCornerRadius(dp(999));
        android.graphics.drawable.GradientDrawable snm = new android.graphics.drawable.GradientDrawable();
        snm.setColor(palet.pillNormal); snm.setCornerRadius(dp(999));
        sprDrawable = spr;
        snmDrawable = snm;
        sbg.addState(new int[]{android.R.attr.state_pressed}, spr);
        sbg.addState(new int[]{}, snm);
        semua.setBackground(sbg);
        semua.setPadding(dp(14), dp(7), dp(12), dp(7));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = dp(2);
        slp.rightMargin = dp(8);
        semua.setLayoutParams(slp);
        ImageView grid = new ImageView(this);
        grid.setImageResource(R.drawable.ic_paket_grid);
        grid.setColorFilter(palet.inkBar2);
        grid.setLayoutParams(new LinearLayout.LayoutParams(dp(17), dp(17)));
        gridIcon = grid;
        semua.addView(grid);
        TextView semuaLabel = new TextView(this);
        semuaLabel.setText("Semua profil");
        semuaLabel.setTextSize(13.5f);
        semuaLabel.setTypeface(Fonts.display(this));
        semuaLabel.setTextColor(palet.inkBar);
        this.semuaLabel = semuaLabel;
        semuaLabel.setSingleLine(true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.leftMargin = dp(8);
        semuaLabel.setLayoutParams(llp);
        semua.addView(semuaLabel);
        semuaHitung = new TextView(this);
        semuaHitung.setTextSize(10.5f);
        semuaHitung.setTypeface(Fonts.mono(this));
        semuaHitung.setTextColor(palet.inkBar3);
        semuaHitung.setSingleLine(true);
        LinearLayout.LayoutParams hlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp2.leftMargin = dp(8);
        semuaHitung.setLayoutParams(hlp2);
        semua.addView(semuaHitung);
        ImageView chev = new ImageView(this);
        chev.setImageResource(R.drawable.ic_paket_chevron);
        chev.setColorFilter(palet.inkBar3);
        chevIcon = chev;
        LinearLayout.LayoutParams chlp2 = new LinearLayout.LayoutParams(dp(15), dp(15));
        chlp2.leftMargin = dp(6);
        chev.setLayoutParams(chlp2);
        semua.addView(chev);
        semua.setOnClickListener(v -> {
            Ui.haptic(v);
            if (Ui.motionOk(this)) {
                chev.animate().rotation(180f).setDuration(280)
                        .setInterpolator(Ui.EASE)
                        .withEndAction(() -> chev.animate().rotation(0f)
                                .setDuration(240).setInterpolator(Ui.EASE).start())
                        .start();
            }
            tampilkanSheetProfil();
        });
        bar.addView(semua);

        TextView plus = tab("+", false, false);
        plusTab = plus;
        plus.setTextSize(16);
        plus.setOnClickListener(v -> {
            Ui.haptic(v);
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            i.putExtra("open_add", true);
            startActivity(i);
        });
        bar.addView(plus);

        TextView reload = tab("↻", false, false);
        reloadTab = reload;
        reload.setOnClickListener(v -> {
            Ui.haptic(v);
            slept = false;
            if (webView != null) webView.loadUrl(ProfileStore.MUSE_URL);
        });
        bar.addView(reload);

        root.addView(bar);
        segarkanHitungSemua();

        // Loading line (1.6.0): a custom 3dp track + cyan fill whose
        // width eases between progress values on the locked curve,
        // instead of the stock ProgressBar's stepped jumps.
        progressTrack = new FrameLayout(this);
        progressTrack.setBackgroundColor(palet.garis);
        progressTrack.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
        progressFill = new View(this);
        progressFill.setBackgroundColor(Ui.AKSEN_ISI);
        progressTrack.addView(progressFill, new FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(progressTrack);

        stage = new FrameLayout(this);
        stage.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(stage);

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // The visible profile owns the renderer; hidden profiles
            // waive theirs in onPause, so switching stays snappy.
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false);
        }
        stage.addView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowContentAccess(true);
        s.setAllowFileAccess(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(DESKTOP_UA);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        webView.addJavascriptInterface(new BlobBridge(), "OsvynBridge");
        webView.addJavascriptInterface(new NotifyBridge(), "OsvynNotify");
        webView.addJavascriptInterface(new CallBridge(), "OsvynCall");
        WatchService.start(this);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (tanganiPdf(view, u)) return true;
                String scheme = u.getScheme() == null ? "" : u.getScheme();
                if (scheme.equals("http") || scheme.equals("https")) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                showProgress(0);
                hidePageError();
                jadwalTimeoutMuat(view, url);
                // A fresh page load ends any previous call context.
                clearCallAudio();
            }

            // Page error handling (1.7.0): before this, a failed load
            // (a flaky network moment while opening a web page from a
            // Muse chat) landed on the WebView's bare system error
            // page with no way back, which is the dead-end try/retry
            // screen Riki kept hitting. Now a failed main-frame load
            // gets an Osvyn error card with a real reload button.
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) {
                    showPageError(request.getUrl().toString(),
                            String.valueOf(error.getDescription()));
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 500) {
                    showPageError(request.getUrl().toString(),
                            "Server error " + response.getStatusCode());
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                batalTimeoutMuat();
                hideProgress();
                // Repaint jujur sesudah halaman selesai: composer sempat
                // muncul lalu hilang di video user 2026-12-20, permukaan
                // WebView dipaksa gambar ulang.
                view.invalidate();
                view.requestLayout();
                view.postDelayed(() -> { view.invalidate(); }, 350);
                CookieManager.getInstance().flush();
                // The download bridge runs on every page (1.7.1): PDF
                // and blob downloads live on ordinary websites too,
                // not only muse.ai. The script is idempotent.
                view.evaluateJavascript(BRIDGE_JS, null);
                if (url != null && url.contains("muse.ai")) {
                    // Master switch (1.7.7): while the watcher is off
                    // in the Hub, the watcher script is never injected,
                    // so no observer or scan ever starts in this page.
                    if (HubState.watchEnabled(BaseProfileActivity.this)) {
                        view.evaluateJavascript(WATCH_JS, null);
                    }
                    view.evaluateJavascript(CALL_JS, null);
                    applyWatcherSuspend();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int p) {
                setProgressSmooth(p);
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                handleMediaPermission(request);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose file"), FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture,
                                          android.os.Message resultMsg) {
                // Real popup window in an overlay, keeping window.opener
                // alive. The old behaviour (load the popup URL in the main
                // view and destroy the popup) broke Muse connector OAuth
                // windows and artifact windows that talk back via
                // postMessage.
                closePopup();
                LinearLayout box = new LinearLayout(BaseProfileActivity.this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setBackgroundColor(palet.panel);

                LinearLayout pbar = new LinearLayout(BaseProfileActivity.this);
                pbar.setOrientation(LinearLayout.HORIZONTAL);
                pbar.setGravity(Gravity.CENTER_VERTICAL);
                pbar.setBackgroundColor(palet.bg);
                pbar.setPadding(dp(14), dp(8), dp(8), dp(8));
                TextView ptitle = new TextView(BaseProfileActivity.this);
                ptitle.setText("Muse window");
                ptitle.setTextColor(palet.inkBar);
                ptitle.setTextSize(13.5f);
                ptitle.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                pbar.addView(ptitle);
                TextView pclose = new TextView(BaseProfileActivity.this);
                pclose.setText("✕");
                pclose.setTextColor(palet.inkBar);
                pclose.setTextSize(16);
                pclose.setPadding(dp(12), dp(4), dp(12), dp(4));
                pclose.setOnClickListener(v -> closePopup());
                pbar.addView(pclose);
                box.addView(pbar);

                WebView popup = new WebView(view.getContext());
                WebSettings ps = popup.getSettings();
                ps.setJavaScriptEnabled(true);
                ps.setDomStorageEnabled(true);
                ps.setDatabaseEnabled(true);
                ps.setSupportMultipleWindows(true);
                ps.setJavaScriptCanOpenWindowsAutomatically(true);
                ps.setUseWideViewPort(true);
                ps.setLoadWithOverviewMode(true);
                ps.setUserAgentString(DESKTOP_UA);
                CookieManager.getInstance().setAcceptThirdPartyCookies(popup, true);
                popup.addJavascriptInterface(new BlobBridge(), "OsvynBridge");
                // Popup client (1.7.0): the popup used to get a bare
                // WebViewClient, so a failed page inside a Muse
                // window (an opened web page, a connector OAuth) died
                // on the system error page and its downloads went
                // nowhere. It now gets the download bridge injection,
                // the shared download handler, and its own error bar
                // with a working retry.
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageFinished(WebView v, String url) {
                        // Every page (1.7.1), same reason as the main
                        // view: downloads live outside muse.ai too.
                        v.evaluateJavascript(BRIDGE_JS, null);
                    }

                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v,
                                                            WebResourceRequest request) {
                        return tanganiPdf(v, request.getUrl());
                    }

                    @Override
                    public void onReceivedError(WebView v, WebResourceRequest request,
                                                WebResourceError error) {
                        if (request.isForMainFrame()) {
                            showPopupError(box, popup, request.getUrl().toString(),
                                    String.valueOf(error.getDescription()));
                        }
                    }

                    @Override
                    public void onReceivedHttpError(WebView v, WebResourceRequest request,
                                                    WebResourceResponse response) {
                        if (request.isForMainFrame() && response.getStatusCode() >= 500) {
                            showPopupError(box, popup, request.getUrl().toString(),
                                    "Server error " + response.getStatusCode());
                        }
                    }
                });
                popup.setDownloadListener(new DownloadListener() {
                    @Override
                    public void onDownloadStart(String url, String userAgent,
                                                String contentDisposition, String mimeType,
                                                long contentLength) {
                        handleDownload(popup, url, userAgent, contentDisposition,
                                mimeType, contentLength);
                    }
                });
                popup.setWebChromeClient(new WebChromeClient() {
                    @Override
                    public void onCloseWindow(WebView window) {
                        closePopup();
                    }

                    @Override
                    public void onPermissionRequest(PermissionRequest request) {
                        handleMediaPermission(request);
                    }
                });
                box.addView(popup, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

                stage.addView(box, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                popupView = popup;
                popupBox = box;

                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public void onCloseWindow(WebView window) {
                closePopup();
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimeType, long contentLength) {
                handleDownload(webView, url, userAgent, contentDisposition,
                        mimeType, contentLength);
            }
        });

        // PDF opening (1.7.1): when a download that began as a PDF
        // navigation finishes, open the file in the phone's viewer.
        pdfSelesai = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (!pdfBukaIds.remove(id)) return;
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm == null) return;
                try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                    if (c != null && c.moveToFirst()) {
                        int ti = c.getColumnIndex(DownloadManager.COLUMN_TITLE);
                        if (ti >= 0 && c.getString(ti) != null) {
                            bukaPdfTersimpan(c.getString(ti));
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        };
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(pdfSelesai, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED); else registerReceiver(pdfSelesai, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));

        setContentView(root);
    }

    /**
     * A desktop-bar pill tab: dot + label in one rounded pill.
     * awake=true draws the cyan presence dot, false the grey sleeping dot.
     * Tabs without a profile (Hub, +, reload) pass a label starting with a
     * space-free symbol and no dot is drawn for them.
     */
    private TextView tab(String text, boolean active, boolean awake) {
        boolean withDot = !(text.equals("Hub") || text.equals("+") || text.equals("↻"));
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13.5f);
        t.setLetterSpacing(0.03f);
        t.setTypeface(Fonts.semibold(this));
        if (active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            t.setElevation(dp(3));
        }
        t.setSingleLine(true);
        pasangLatarTab(t, active, awake, withDot);
        if (withDot) {
            t.setCompoundDrawablePadding(dp(8));
            t.setPadding(dp(14), dp(7), dp(18), dp(7));
        } else {
            t.setPadding(dp(18), dp(7), dp(18), dp(7));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    /**
     * The pill colours of one bar tab, from the palette. Split out
     * of tab() so onResume can repaint the standing tabs after a
     * theme change without rebuilding the bar.
     */
    private void pasangLatarTab(TextView t, boolean active, boolean awake, boolean withDot) {
        t.setTextColor(active ? palet.pillAktifTeks : palet.pillNormalTeks);
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        android.graphics.drawable.GradientDrawable pressed = new android.graphics.drawable.GradientDrawable();
        pressed.setColor(active ? palet.pillAktifTekan : palet.pillTekan);
        pressed.setCornerRadius(dp(999));
        pressed.setStroke(dp(1), active ? palet.pillAktifStroke : palet.pillTekanStroke);
        android.graphics.drawable.GradientDrawable normal = new android.graphics.drawable.GradientDrawable();
        normal.setColor(active ? palet.pillAktif : palet.pillNormal);
        normal.setCornerRadius(dp(999));
        normal.setStroke(dp(1), active ? palet.pillAktifStroke : palet.pillNormalStroke);
        bg.addState(new int[]{android.R.attr.state_pressed}, pressed);
        bg.addState(new int[]{}, normal);
        t.setBackground(bg);
        if (withDot) {
            android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
            dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            dot.setColor(awake ? Ui.AKSEN_ISI : Ui.ABU_TIDUR);
            dot.setBounds(0, 0, dp(8), dp(8));
            t.setCompoundDrawables(dot, null, null, null);
        }
    }

    /**
     * Re-applies the current palette to the standing chrome (window,
     * bar, Semua profil button, tabs, progress line) after the
     * theme changed while this activity was in the back stack.
     */
    private void segarkanWarnaKrom() {
        getWindow().setStatusBarColor(palet.bg);
        getWindow().setNavigationBarColor(palet.bg);
        getWindow().getDecorView().setSystemUiVisibility(Ui.visibilitasBilah(this));
        if (kromRoot != null) kromRoot.setBackgroundColor(palet.bg);
        if (kromBar != null) kromBar.setBackgroundColor(palet.bg);
        if (sprDrawable != null) sprDrawable.setColor(palet.pillTekan);
        if (snmDrawable != null) snmDrawable.setColor(palet.pillNormal);
        if (gridIcon != null) gridIcon.setColorFilter(palet.inkBar2);
        if (semuaLabel != null) semuaLabel.setTextColor(palet.inkBar);
        if (semuaHitung != null) semuaHitung.setTextColor(palet.inkBar3);
        if (chevIcon != null) chevIcon.setColorFilter(palet.inkBar3);
        if (hubTab != null) pasangLatarTab(hubTab, false, false, false);
        if (plusTab != null) pasangLatarTab(plusTab, false, false, false);
        if (reloadTab != null) pasangLatarTab(reloadTab, false, false, false);
        if (progressTrack != null) progressTrack.setBackgroundColor(palet.garis);
    }

    // ---------- Paket poles: sheet direktori profil (Varian B) ----------

    private void segarkanHitungSemua() {
        if (semuaHitung == null) return;
        List<ProfileStore.Profile> all = ProfileStore.load(this);
        int bangun = 0;
        for (ProfileStore.Profile p : all) {
            if (!HubState.isSleeping(this, p.slot)) bangun++;
        }
        semuaHitung.setText(bangun + " aktif · " + (all.size() - bangun) + " tidur");
    }

    private void tampilkanSheetProfil() {
        if (sheetDialog != null && sheetDialog.isShowing()) return;
        android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        FrameLayout wadah = new FrameLayout(this);
        sheetScrim = new View(this);
        sheetScrim.setBackgroundColor(0x99050708);
        sheetScrim.setAlpha(0f);
        sheetScrim.setOnClickListener(v -> tutupSheetProfil());
        wadah.addView(sheetScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable sbgd = new android.graphics.drawable.GradientDrawable();
        sbgd.setColor(palet.sheetBg);
        sbgd.setCornerRadii(new float[]{dp(28), dp(28), dp(28), dp(28), 0, 0, 0, 0});
        sheet.setBackground(sbgd);
        sheet.setPadding(dp(20), dp(10), dp(20), dp(14));
        int tinggi = (int) (getResources().getDisplayMetrics().heightPixels * 0.78f);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, tinggi);
        slp.gravity = Gravity.BOTTOM;
        sheet.setLayoutParams(slp);
        wadah.addView(sheet);
        sheetPanel = sheet;

        View handle = new View(this);
        android.graphics.drawable.GradientDrawable hg = new android.graphics.drawable.GradientDrawable();
        hg.setColor((palet.ink3 & 0x00FFFFFF) | 0x8C000000); hg.setCornerRadius(dp(999));
        handle.setBackground(hg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(40), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp(12);
        handle.setLayoutParams(hlp);
        sheet.addView(handle);

        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        TextView judul = new TextView(this);
        judul.setText("Semua profil");
        judul.setTextSize(17f);
        judul.setTypeface(Fonts.display(this));
        judul.setTextColor(palet.ink);
        judul.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        kepala.addView(judul);
        ImageView tutup = new ImageView(this);
        tutup.setImageResource(R.drawable.ic_x);
        tutup.setColorFilter(palet.ink3);
        tutup.setPadding(dp(8), dp(8), dp(8), dp(8));
        tutup.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        tutup.setOnClickListener(v -> {
            Ui.haptic(v);
            tutupSheetProfil();
        });
        kepala.addView(tutup);
        sheet.addView(kepala);

        // Search field with the family search icon.
        LinearLayout cariBox = new LinearLayout(this);
        cariBox.setOrientation(LinearLayout.HORIZONTAL);
        cariBox.setGravity(Gravity.CENTER_VERTICAL);
        cariBox.setBackground(roundSheet(palet.sheetIsi, 16));
        cariBox.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        clp.topMargin = dp(10);
        clp.bottomMargin = dp(6);
        cariBox.setLayoutParams(clp);
        ImageView icCari = new ImageView(this);
        icCari.setImageResource(R.drawable.ic_paket_cari);
        icCari.setColorFilter(palet.ink3);
        icCari.setLayoutParams(new LinearLayout.LayoutParams(dp(18), dp(18)));
        cariBox.addView(icCari);
        EditText cari = new EditText(this);
        cari.setHint("Cari profil");
        cari.setHintTextColor(palet.ink3);
        cari.setTextColor(palet.ink);
        cari.setTextSize(14f);
        cari.setTypeface(Fonts.body(this));
        cari.setBackground(null);
        cari.setSingleLine(true);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        elp.leftMargin = dp(8);
        cari.setLayoutParams(elp);
        cariBox.addView(cari);
        sheet.addView(cariBox);

        ScrollView gulir = new ScrollView(this);
        gulir.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        sheetDaftar = new LinearLayout(this);
        sheetDaftar.setOrientation(LinearLayout.VERTICAL);
        sheetDaftar.setPadding(0, dp(6), 0, dp(8));
        gulir.addView(sheetDaftar);
        sheet.addView(gulir);

        cari.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                isiDaftarSheet(s.toString().trim().toLowerCase());
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });

        dlg.setContentView(wadah);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setDimAmount(0f);
        }
        dlg.setOnDismissListener(d -> sheetDialog = null);
        sheetDialog = dlg;
        isiDaftarSheet("");
        dlg.show();
        if (Ui.motionOk(this)) {
            sheet.setTranslationY(tinggi);
            sheet.animate().translationY(0f).setDuration(280).setInterpolator(Ui.EASE).start();
            sheetScrim.animate().alpha(1f).setDuration(280).setInterpolator(Ui.EASE).start();
        } else {
            sheetScrim.setAlpha(1f);
        }
    }

    private android.graphics.drawable.GradientDrawable roundSheet(int warna, int radiusDp) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(warna);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private void tutupSheetProfil() {
        if (sheetDialog == null) return;
        android.app.Dialog dlg = sheetDialog;
        if (!Ui.motionOk(this) || sheetPanel == null) {
            dlg.dismiss();
            return;
        }
        sheetPanel.animate().translationY(sheetPanel.getHeight())
                .setDuration(240).setInterpolator(Ui.EASE)
                .withEndAction(dlg::dismiss).start();
        if (sheetScrim != null) {
            sheetScrim.animate().alpha(0f).setDuration(240).setInterpolator(Ui.EASE).start();
        }
    }

    private void isiDaftarSheet(String kunci) {
        if (sheetDaftar == null) return;
        sheetDaftar.removeAllViews();
        List<ProfileStore.Profile> all = ProfileStore.load(this);
        List<ProfileStore.Profile> bangun = new ArrayList<>();
        List<ProfileStore.Profile> tidur = new ArrayList<>();
        for (ProfileStore.Profile p : all) {
            if (!kunci.isEmpty() && !p.name.toLowerCase().contains(kunci)) continue;
            if (HubState.isSleeping(this, p.slot)) tidur.add(p);
            else bangun.add(p);
        }
        java.util.Comparator<ProfileStore.Profile> urut = (a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            if (a.opened != b.opened) return Long.compare(b.opened, a.opened);
            return a.name.compareToIgnoreCase(b.name);
        };
        bangun.sort(urut);
        tidur.sort(urut);

        // Hub row first, exactly like the Hub directory.
        if (kunci.isEmpty() || "hub".contains(kunci)) {
            sheetDaftar.addView(barisHubSheet());
        }
        sheetDaftar.addView(kepalaSectionSheet("BANGUN", bangun.size()));
        if (bangun.isEmpty()) sheetDaftar.addView(catatanSheet(
                kunci.isEmpty() ? "Semua profil sedang tidur." : "Tidak ada profil bangun yang cocok."));
        for (ProfileStore.Profile p : bangun) sheetDaftar.addView(barisSheet(p, false));
        sheetDaftar.addView(kepalaSectionSheet("TIDUR", tidur.size()));
        if (tidur.isEmpty()) sheetDaftar.addView(catatanSheet(
                kunci.isEmpty() ? "Belum ada profil yang tidur." : "Tidak ada profil tidur yang cocok."));
        for (ProfileStore.Profile p : tidur) sheetDaftar.addView(barisSheet(p, true));
    }

    private TextView kepalaSectionSheet(String nama, int jumlah) {
        TextView t = new TextView(this);
        t.setText(nama + " · " + jumlah);
        t.setTextSize(11f);
        t.setTypeface(Fonts.mono(this));
        t.setTextColor(palet.ink3);
        t.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        lp.bottomMargin = dp(4);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView catatanSheet(String teks) {
        TextView t = new TextView(this);
        t.setText(teks);
        t.setTextSize(13f);
        t.setTypeface(Fonts.body(this));
        t.setTextColor(palet.ink3);
        t.setPadding(dp(4), dp(8), dp(4), dp(8));
        return t;
    }

    private View barisHubSheet() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(palet.panel, palet.tekan, dp(16), 0));
        row.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        rlp.topMargin = dp(6);
        row.setLayoutParams(rlp);
        FrameLayout ubin = new FrameLayout(this);
        ubin.setBackground(roundSheet(palet.sheetUbin, 12));
        ubin.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        ImageView gi = new ImageView(this);
        gi.setImageResource(R.drawable.ic_paket_grid);
        gi.setColorFilter(palet.ink);
        FrameLayout.LayoutParams gilp = new FrameLayout.LayoutParams(dp(20), dp(20));
        gilp.gravity = Gravity.CENTER;
        gi.setLayoutParams(gilp);
        ubin.addView(gi);
        row.addView(ubin);
        TextView nm = new TextView(this);
        nm.setText("Hub");
        nm.setTextSize(14.5f);
        nm.setTypeface(Fonts.bodySemibold(this));
        nm.setTextColor(palet.ink);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = dp(12);
        nm.setLayoutParams(nlp);
        row.addView(nm);
        row.setOnClickListener(v -> {
            Ui.haptic(v);
            if (sheetDialog != null) sheetDialog.dismiss();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });
        return row;
    }

    private View barisSheet(ProfileStore.Profile p, boolean tidur) {
        boolean aktif = p.slot == mySlotValue;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(palet.panel, palet.tekan, dp(16), 0));
        row.setPadding(dp(12), 0, dp(10), 0);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        rlp.topMargin = dp(6);
        row.setLayoutParams(rlp);

        row.addView(ubinProfilSheet(p, 40));

        LinearLayout ident = new LinearLayout(this);
        ident.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ilp.leftMargin = dp(12);
        ident.setLayoutParams(ilp);
        TextView nm = new TextView(this);
        nm.setText(p.name);
        nm.setTextSize(14.5f);
        nm.setTypeface(Fonts.bodySemibold(this));
        nm.setTextColor(palet.ink);
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ident.addView(nm);
        LinearLayout statusBaris = new LinearLayout(this);
        statusBaris.setOrientation(LinearLayout.HORIZONTAL);
        statusBaris.setGravity(Gravity.CENTER_VERTICAL);
        View titik = new View(this);
        android.graphics.drawable.GradientDrawable tg = new android.graphics.drawable.GradientDrawable();
        tg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        tg.setColor(tidur ? Ui.ABU_TIDUR : Ui.AKSEN_ISI);
        titik.setBackground(tg);
        statusBaris.addView(titik, new LinearLayout.LayoutParams(dp(7), dp(7)));
        TextView st = new TextView(this);
        st.setText(tidur ? "Tidur" : "Aktif");
        st.setTextSize(11f);
        st.setTypeface(Fonts.body(this));
        st.setTextColor(palet.ink3);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.leftMargin = dp(6);
        st.setLayoutParams(stlp);
        statusBaris.addView(st);
        if (p.pinned) {
            TextView pin = new TextView(this);
            pin.setText("PIN");
            pin.setTextSize(9.5f);
            pin.setTypeface(Fonts.mono(this));
            pin.setTextColor(palet.aksenGores);
            LinearLayout.LayoutParams plp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp2.leftMargin = dp(8);
            pin.setLayoutParams(plp2);
            statusBaris.addView(pin);
        }
        ident.addView(statusBaris);
        row.addView(ident);

        if (aktif) {
            FrameLayout ckb = Ui.lencanaCentang(this, 26, 15, 0, 0);
            ckb.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
            row.addView(ckb);
        } else if (!tidur) {
            ImageView x = new ImageView(this);
            x.setImageResource(R.drawable.ic_x);
            x.setColorFilter(palet.ink3);
            x.setPadding(dp(9), dp(9), dp(9), dp(9));
            x.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
            x.setOnClickListener(v -> {
                Ui.haptic(v);
                HubState.requestSleep(this, p.slot);
                segarkanHitungSemua();
                isiDaftarSheet("");
            });
            row.addView(x);
        } else {
            ImageView daya = new ImageView(this);
            daya.setImageResource(R.drawable.ic_paket_daya);
            daya.setColorFilter(palet.ink3);
            daya.setPadding(dp(8), dp(8), dp(8), dp(8));
            daya.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
            daya.setOnClickListener(v -> {
                Ui.haptic(v);
                pindahProfil(p);
            });
            row.addView(daya);
        }

        if (!aktif) {
            row.setOnClickListener(v -> {
                Ui.haptic(v);
                pindahProfil(p);
            });
        }
        return row;
    }

    private View ubinProfilSheet(ProfileStore.Profile p, int ukuranDp) {
        FrameLayout box = new FrameLayout(this);
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        android.graphics.Bitmap foto = null;
        if (!p.photo.isEmpty()) {
            java.io.File f = new java.io.File(
                    new java.io.File(getFilesDir(), "profile_photos"), p.photo);
            if (f.exists()) foto = android.graphics.BitmapFactory.decodeFile(f.getPath());
        }
        if (foto != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(foto);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(12));
                }
            });
            iv.setClipToOutline(true);
            box.addView(iv, new FrameLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        } else {
            int warna = ProfileStore.AURA[Math.abs(p.color) % ProfileStore.AURA.length];
            TextView av = new TextView(this);
            av.setText(p.name.trim().isEmpty() ? "?" : p.name.trim().substring(0, 1).toUpperCase());
            av.setTextColor(warna);
            av.setTextSize(ukuranDp * 0.38f);
            av.setTypeface(Fonts.bodySemibold(this));
            av.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable ac = new android.graphics.drawable.GradientDrawable();
            ac.setColor((warna & 0x00FFFFFF) | 0x24000000);
            ac.setCornerRadius(dp(12));
            av.setBackground(ac);
            box.addView(av, new FrameLayout.LayoutParams(dp(ukuranDp), dp(ukuranDp)));
        }
        return box;
    }

    private void pindahProfil(ProfileStore.Profile p) {
        if (sheetDialog != null) sheetDialog.dismiss();
        // Directory semantics, same as MainActivity.openProfile:
        // opening wakes the profile and stamps it last-opened.
        HubState.clearSleep(this, p.slot);
        List<ProfileStore.Profile> all = ProfileStore.load(this);
        for (ProfileStore.Profile x : all) {
            if (x.slot == p.slot) x.opened = System.currentTimeMillis();
        }
        ProfileStore.save(this, all);
        Intent i = new Intent(this, ProfileStore.activityClassForSlot(p.slot));
        i.putExtra(EXTRA_PROFILE_ID, p.id);
        i.putExtra(EXTRA_PROFILE_NAME, p.name);
        i.putExtra(EXTRA_SLOT, p.slot);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private final android.os.Handler handlerMuat = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable tugasTimeoutMuat;

    private void jadwalTimeoutMuat(WebView view, String url) {
        batalTimeoutMuat();
        tugasTimeoutMuat = () -> {
            // Loading tidak selesai 20 detik: kartu error jujur dengan
            // tombol muat ulang, bukan layar putih kosong tanpa akhir.
            showPageError(url == null ? ProfileStore.MUSE_URL : url,
                    "Memuat terlalu lama, jaringan atau halaman belum selesai");
        };
        handlerMuat.postDelayed(tugasTimeoutMuat, 20000);
    }

    private void batalTimeoutMuat() {
        if (tugasTimeoutMuat != null) handlerMuat.removeCallbacks(tugasTimeoutMuat);
        tugasTimeoutMuat = null;
    }

    private void showProgress(int p) {
        if (progressAnim != null) progressAnim.cancel();
        progressFraction = 0f;
        progressTrack.setVisibility(View.VISIBLE);
        setFillFraction(0f);
        if (p > 0) setProgressSmooth(p);
    }

    private void setProgressSmooth(int p) {
        float target = p / 100f;
        progressTrack.setVisibility(View.VISIBLE);
        if (!Ui.motionOk(this)) {
            progressFraction = target;
            setFillFraction(target);
            if (p >= 100) hideProgress();
            return;
        }
        if (progressAnim != null) progressAnim.cancel();
        final float from = progressFraction;
        progressAnim = android.animation.ValueAnimator.ofFloat(from, target);
        progressAnim.setDuration(240);
        progressAnim.setInterpolator(Ui.EASE);
        progressAnim.addUpdateListener(a -> {
            progressFraction = (float) a.getAnimatedValue();
            setFillFraction(progressFraction);
        });
        progressAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (progressFraction >= 0.999f) hideProgress();
            }
        });
        progressAnim.start();
    }

    private void setFillFraction(float f) {
        int w = progressTrack.getWidth();
        if (w <= 0) return;
        FrameLayout.LayoutParams fl = (FrameLayout.LayoutParams) progressFill.getLayoutParams();
        fl.width = (int) (w * f);
        progressFill.setLayoutParams(fl);
    }

    private void hideProgress() {
        if (progressAnim != null) progressAnim.cancel();
        progressTrack.setVisibility(View.GONE);
    }

    private void closePopup() {
        if (popupView != null && popupBox != null && stage != null) {
            stage.removeView(popupBox);
            popupView.destroy();
        }
        popupView = null;
        popupBox = null;
    }

    /**
     * Download bridge, the Android port of the desktop build's
     * jembatan_unduhan.js + simpan_unduhan_blob. Evidence from the desktop
     * (29 Oct test): muse.ai attachment downloads are blob: URLs and the
     * native download path receives the event but never finishes, on
     * WebView2 and on Android WebView alike. The injected script reads the
     * blob in the page and sends it here in base64 chunks; this side
     * assembles it and writes it to the phone's Downloads folder.
     */
    private final Map<String, StringBuilder> blobParts = new ConcurrentHashMap<>();
    private final Map<String, String[]> blobMeta = new ConcurrentHashMap<>();

    private class BlobBridge {
        @JavascriptInterface
        public void beginBlob(String id, String name, String mime, int total) {
            blobParts.put(id, new StringBuilder());
            blobMeta.put(id, new String[]{sanitizeName(name), mime == null ? "" : mime});
        }

        @JavascriptInterface
        public void blobChunk(String id, int index, String data) {
            StringBuilder sb = blobParts.get(id);
            if (sb != null && data != null) {
                synchronized (sb) {
                    sb.append(data);
                }
            }
        }

        @JavascriptInterface
        public void endBlob(String id) {
            StringBuilder sb = blobParts.remove(id);
            String[] meta = blobMeta.remove(id);
            if (sb == null || meta == null) return;
            try {
                byte[] bytes = Base64.decode(sb.toString(), Base64.DEFAULT);
                if (izinGaleriKurang(meta[1])) {
                    // Hold this media save and ask for the Gallery
                    // permission first; the result handler completes
                    // it either way.
                    galeriTertundaMeta = meta;
                    galeriTertundaBytes = bytes;
                    runOnUiThread(() -> requestPermissions(
                            new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},
                            KODE_IZIN_GALERI));
                    toastOnUi("Izin galeri diperlukan supaya foto masuk Galeri");
                    return;
                }
                String where = saveDownload(meta[0], meta[1], bytes);
                // Download history (1.5.0): the Hub lists what came
                // down through the app and reopens it from there.
                HubState.addDownload(BaseProfileActivity.this, meta[0], meta[1],
                        bytes.length, myProfileName);
                toastOnUi("Saved to " + where);
                // PDFs open themselves (1.7.1): saving silently was
                // the "cannot open the PDF" complaint.
                if ("application/pdf".equals(meta[1])) bukaPdfTersimpan(meta[0]);
            } catch (Exception e) {
                toastOnUi("Download failed: " + e.getClass().getSimpleName());
            }
        }
    }

    /**
     * Message watcher bridge. The injected script (WATCH_JS) watches
     * the Muse page for unread signals and reports here; this side
     * posts the sounding notification, but only while this profile is
     * not on screen, and never twice for the same unread state inside
     * 45 seconds.
     */
    private class NotifyBridge {
        @JavascriptInterface
        public void onUnread(int count, String sig, String snippet) {
            // The shared unread count feeds the Hub badge and the home
            // screen widget (1.5.0), so it is recorded even when the
            // sounding notification below is suppressed or deduped.
            if (mySlotValue > 0) {
                HubState.setUnread(BaseProfileActivity.this, mySlotValue, count);
                UnreadWidget.refresh(BaseProfileActivity.this);
            }
            if (inForeground || mySlotValue <= 0) return;
            long now = System.currentTimeMillis();
            String s = sig == null ? "" : sig;
            if (s.equals(lastNotifiedSig) && now - lastNotifiedAt < 45_000L) return;
            lastNotifiedSig = s;
            lastNotifiedAt = now;
            Notify.postMessage(BaseProfileActivity.this, mySlotValue, myProfileId,
                    myProfileName, count, snippet);
        }

        @JavascriptInterface
        public void onAllRead() {
            lastNotifiedSig = "";
            if (mySlotValue > 0) {
                HubState.setUnread(BaseProfileActivity.this, mySlotValue, 0);
                UnreadWidget.refresh(BaseProfileActivity.this);
                Notify.cancelForSlot(BaseProfileActivity.this, mySlotValue);
            }
        }
    }

    /** Call state bridge: the page reports whether a call is live in
     *  this profile; the marker lets every other profile freeze while
     *  this one is in a call (Call Mode, 1.4.4). */
    private class CallBridge {
        @JavascriptInterface
        public void onCallState(boolean active) {
            CallMode.setActive(BaseProfileActivity.this, myProfileId, active);
        }
    }

    /**
     * Call detection for Call Mode (1.4.4). Wraps getUserMedia and
     * counts live media tracks: while at least one track is live this
     * profile is in a call, and the native side marks it so the other
     * profiles can freeze. Track stop() does not fire 'ended' in
     * Chrome, so the heartbeat recounts by readyState instead of
     * trusting events alone.
     */
    static final String CALL_JS = """
            (function () {
              if (window.__osvynCallHook) return;
              window.__osvynCallHook = true;
              var tracks = [];
              var reported = false;
              var hb = null;
              function liveCount() {
                var n = 0;
                for (var i = tracks.length - 1; i >= 0; i--) {
                  if (tracks[i].readyState === 'live') n++;
                  else tracks.splice(i, 1);
                }
                return n;
              }
              function push(active) {
                try { window.OsvynCall && window.OsvynCall.onCallState(active); } catch (e) {}
              }
              function report() {
                var active = liveCount() > 0;
                if (active !== reported) { reported = active; push(active); }
                if (active && !hb) hb = setInterval(tick, 5000);
                if (!active && hb) { clearInterval(hb); hb = null; }
              }
              function tick() {
                var active = liveCount() > 0;
                reported = active;
                push(active);
                if (!active && hb) { clearInterval(hb); hb = null; }
              }
              function watch(stream) {
                try {
                  stream.getTracks().forEach(function (t) {
                    if (tracks.indexOf(t) < 0) {
                      tracks.push(t);
                      t.addEventListener('ended', report);
                    }
                  });
                } catch (e) {}
                report();
              }
              try {
                var md = navigator.mediaDevices;
                if (md && typeof md.getUserMedia === 'function') {
                  var orig = md.getUserMedia.bind(md);
                  md.getUserMedia = function (constraints) {
                    return orig(constraints).then(function (s) { watch(s); return s; });
                  };
                }
              } catch (e) {}
            })();
            """;

    static final String WATCH_JS = """
            (function () {
              if (window.__osvynWatcher) return;
              window.__osvynWatcher = true;
              var lastSig = '';
              var scheduled = false;
              var suspended = false;
              // Smoothness (1.4.1): scans are coalesced to at most one per
              // 1.5 s. The old observer ran a full-document scan on EVERY
              // DOM mutation, and Muse mutates constantly while a reply
              // streams, so the watcher itself was a main-thread load
              // fighting the page it watches.
              // Call weight (1.4.3): while this profile is on screen the
              // watcher is suspended entirely. Its notifications are
              // suppressed in the foreground anyway (see NotifyBridge),
              // so scanning during a call was pure cost: the call page
              // mutates constantly (waveform, timers) and every scan
              // fought the call's own rendering. The native side flips
              // this flag on resume/pause; background watching, the only
              // state where notifications matter, is unchanged.
              // Stage 1 (1.4.4): suspension now disconnects the observers
              // and clears the interval for real. In 1.4.3 the flag only
              // made schedule()/scan() return early, so both observers
              // stayed connected and their callbacks kept firing on every
              // mutation of the call page for the whole call.
              var obs = null;
              var titleObs = null;
              var timer = null;
              // Periodic scan (1.7.7): the default blind re-scan is
              // 60 s for every mode (it was 15 s, with eco mode the
              // opt-in way to reach 60 s). The observer path stays as
              // is, so a visible change is still noticed quickly; what
              // got rarer is the blind re-scan, which is the battery
              // and RAM cost. __osvynSetEco stays as a callable no-op
              // so the native side can keep calling it harmlessly.
              var scanMs = 60000;
              window.__osvynSetEco = function (v) {
                scanMs = 60000;
                if (timer !== null) {
                  clearInterval(timer);
                  timer = setInterval(scan, scanMs);
                }
              };
              function startWatching() {
                if (obs) return;
                try {
                  obs = new MutationObserver(schedule);
                  obs.observe(document.documentElement, {childList: true, subtree: true});
                  var titleEl = document.querySelector('title');
                  if (titleEl) {
                    titleObs = new MutationObserver(schedule);
                    titleObs.observe(titleEl, {childList: true, characterData: true});
                  }
                } catch (e) {}
                timer = setInterval(scan, scanMs);
              }
              function stopWatching() {
                if (obs) { try { obs.disconnect(); } catch (e) {} obs = null; }
                if (titleObs) { try { titleObs.disconnect(); } catch (e) {} titleObs = null; }
                if (timer !== null) { clearInterval(timer); timer = null; }
              }
              window.__osvynSetWatcherSuspended = function (v) {
                suspended = !!v;
                if (suspended) stopWatching();
                else { startWatching(); schedule(); }
              };
              function schedule() {
                if (suspended || scheduled) return;
                scheduled = true;
                setTimeout(function () { scheduled = false; scan(); }, 1500);
              }
              function scan() {
                if (suspended) return;
                try {
                  var count = 0;
                  var m = /^\\((\\d+)\\)/.exec(document.title || '');
                  if (m) count = parseInt(m[1], 10) || 0;
                  var badges = document.querySelectorAll('[aria-label*="unread" i], [data-testid*="unread" i]');
                  var badgeTotal = 0;
                  badges.forEach(function (el) {
                    var t = (el.getAttribute('aria-label') || el.textContent || '');
                    var n = /\\d+/.exec(t);
                    badgeTotal += n ? parseInt(n[0], 10) : 1;
                  });
                  if (badgeTotal > count) count = badgeTotal;
                  var sig = count + '|' + (document.title || '');
                  if (count > 0 && sig !== lastSig) {
                    lastSig = sig;
                    window.OsvynNotify && window.OsvynNotify.onUnread(count, sig, document.title || '');
                  } else if (count === 0 && lastSig !== '') {
                    lastSig = '';
                    window.OsvynNotify && window.OsvynNotify.onAllRead();
                  }
                } catch (e) {}
              }
              startWatching();
              setTimeout(scan, 3000);
            })();
            """;

    private String sanitizeName(String name) {
        if (name == null || name.trim().isEmpty()) return "unduhan";
        String n = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return n.isEmpty() ? "unduhan" : n;
    }

    // Galeri (Master's order, 3 Dec 2026 17.21): a photo or video
    // downloaded inside the app must land in the phone Gallery
    // (the Android media collections), never only in app storage.
    // On Android 9 the public-folder write needs the storage
    // permission; a media save that arrives without it is held
    // here while the grant is asked, then completed by
    // onRequestPermissionsResult.
    private static final int KODE_IZIN_GALERI = 4711;
    private String[] galeriTertundaMeta;
    private byte[] galeriTertundaBytes;

    private boolean mediaGaleri(String mime) {
        return mime != null && (mime.startsWith("image/") || mime.startsWith("video/"));
    }

    private boolean izinGaleriKurang(String mime) {
        return mediaGaleri(mime)
                && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    /** Completes a media save held for the Gallery permission.
     *  Granted: saveDownload takes the public Gallery path.
     *  Declined: it falls back to the app folder, so the download
     *  itself never dies. Called from the existing permission
     *  result handler below. */
    private void selesaikanGaleriTertunda(boolean diberi) {
        final String[] meta = galeriTertundaMeta;
        final byte[] bytes = galeriTertundaBytes;
        galeriTertundaMeta = null;
        galeriTertundaBytes = null;
        if (meta == null || bytes == null) return;
        new Thread(() -> {
            try {
                String where = saveDownload(meta[0], meta[1], bytes);
                HubState.addDownload(BaseProfileActivity.this, meta[0], meta[1],
                        bytes.length, myProfileName);
                toastOnUi(diberi ? "Saved to " + where
                        : "Izin galeri ditolak; tersimpan di folder aplikasi: " + where);
                if ("application/pdf".equals(meta[1])) bukaPdfTersimpan(meta[0]);
            } catch (Exception e) {
                toastOnUi("Download failed: " + e.getClass().getSimpleName());
            }
        }).start();
    }

    private String saveDownload(String name, String mime, byte[] bytes) throws Exception {
        String type = (mime == null || mime.isEmpty()) ? "application/octet-stream" : mime;
        boolean foto = type.startsWith("image/");
        boolean video = type.startsWith("video/");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (foto || video) {
                Uri koleksi = foto
                        ? MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        : MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
                String rel = foto ? "Pictures/Osvyn" : "Movies/Osvyn";
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, type);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, rel);
                cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(koleksi, cv);
                if (uri == null) throw new IllegalStateException("MediaStore insert failed");
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IllegalStateException("No output stream");
                    out.write(bytes);
                }
                cv.clear();
                cv.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(uri, cv, null, null);
                return "Galeri " + rel + "/" + name;
            }
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
            cv.put(MediaStore.Downloads.MIME_TYPE, type);
            // Download folder (1.7.0): the Hub setting decides where
            // blob downloads land, no longer nailed to Downloads.
            cv.put(MediaStore.Downloads.RELATIVE_PATH, HubState.dlFolder(this));
            cv.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("MediaStore insert failed");
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("No output stream");
                out.write(bytes);
            }
            cv.clear();
            cv.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(uri, cv, null, null);
            return HubState.dlFolderLabel(this) + "/" + name;
        }
        if ((foto || video) && !izinGaleriKurang(type)) {
            // Android 9 and below, permission granted: write to the
            // public Pictures/Movies folder and scan it, so the
            // photo appears in the Gallery at once instead of
            // sitting in the app-only folder below.
            File publik = Environment.getExternalStoragePublicDirectory(
                    foto ? Environment.DIRECTORY_PICTURES : Environment.DIRECTORY_MOVIES);
            File dir = new File(publik, "Osvyn");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IllegalStateException("No gallery dir");
            }
            File f = new File(dir, name);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(bytes);
            }
            android.media.MediaScannerConnection.scanFile(this,
                    new String[]{f.getAbsolutePath()}, new String[]{type}, null);
            return "Galeri " + (foto ? "Pictures" : "Movies") + "/Osvyn/" + name;
        }
        File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) throw new IllegalStateException("No download dir");
        File f = new File(dir, name);
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(bytes);
        }
        return f.getAbsolutePath();
    }

    // PDF opening (1.7.1): DownloadManager ids whose finished file
    // should open itself in the phone's viewer, plus their listener.
    private final java.util.Set<Long> pdfBukaIds = new java.util.HashSet<>();
    private BroadcastReceiver pdfSelesai;

    /**
     * Shared download handling for the main view and popup windows
     * (1.7.0: extracted so popup downloads stop going nowhere).
     * Blob URLs go through the injected bridge; anything else goes to
     * the DownloadManager, landing in the folder picked in the Hub.
     */
    private long handleDownload(WebView src, String url, String userAgent,
                                String contentDisposition, String mimeType,
                                long contentLength) {
        String name = URLUtil.guessFileName(url, contentDisposition, mimeType);
        if (url != null && url.startsWith("blob:")) {
            // Blob downloads go through the injected bridge, the
            // same lesson the desktop build learned (its native
            // download events for blob: never finished either).
            String js = "window.__osvynUnduhUrl && window.__osvynUnduhUrl('"
                    + url.replace("'", "") + "','" + name.replace("'", "") + "')";
            src.evaluateJavascript(js, null);
            Bahasa.toast(this, "Downloading " + name, Toast.LENGTH_SHORT).show();
            return -1;
        }
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setTitle(name);
            req.setMimeType(mimeType);
            req.addRequestHeader("User-Agent", userAgent);
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) req.addRequestHeader("Cookie", cookies);
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            setDlDestination(req, name);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            long idBaru = dm == null ? -1 : dm.enqueue(req);
            Bahasa.toast(this, "Downloading " + name, Toast.LENGTH_SHORT).show();
            return idBaru;
        } catch (Exception e) {
            Bahasa.toast(this,
                    "Download failed: " + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
            return -1;
        }
    }

    // ---------- PDF opening (1.7.1) ----------
    //
    // Before 1.7.1 a PDF tap could die three silent deaths: a direct
    // .pdf navigation was handed to the WebView, which cannot render
    // PDFs and showed a blank page; a data:application/pdf link (the
    // Osvyn website's book sample is one) was thrown at ACTION_VIEW,
    // which no app can open, and the failure was swallowed; popup
    // windows had no navigation handling at all. Now every PDF is
    // saved through the normal download machinery and then opened
    // in the phone's own viewer.

    /** True when this navigation is a PDF the WebView cannot show. */
    private boolean tanganiPdf(WebView src, Uri u) {
        if (u == null) return false;
        String s = u.toString();
        if (s.startsWith("data:application/pdf") && s.contains(";base64,")) {
            simpanPdfDataUri(s);
            return true;
        }
        String path = u.getPath();
        if (path != null && path.toLowerCase().endsWith(".pdf")
                && ("http".equals(u.getScheme()) || "https".equals(u.getScheme()))) {
            long id = handleDownload(src, s,
                    src.getSettings().getUserAgentString(), null,
                    "application/pdf", -1);
            if (id >= 0) pdfBukaIds.add(id);
            return true;
        }
        return false;
    }

    /** A data: PDF carries its bytes in the URL: decode, save, open. */
    private void simpanPdfDataUri(String s) {
        int koma = s.indexOf(',');
        if (koma < 0) return;
        String b64 = s.substring(koma + 1);
        Bahasa.toast(this, "Downloading dokumen.pdf", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                String where = saveDownload("dokumen.pdf", "application/pdf", bytes);
                HubState.addDownload(BaseProfileActivity.this, "dokumen.pdf",
                        "application/pdf", bytes.length, myProfileName);
                toastOnUi("Saved to " + where);
                bukaPdfTersimpan("dokumen.pdf");
            } catch (Exception e) {
                toastOnUi("Download failed: " + e.getClass().getSimpleName());
            }
        }).start();
    }

    /** Open a saved PDF in the phone's viewer (the Hub's openDownload
     *  pattern, mirrored for profile screens). */
    private void bukaPdfTersimpan(String name) {
        runOnUiThread(() -> {
            try {
                Uri uri = null;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try (Cursor c = getContentResolver().query(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            new String[]{MediaStore.Downloads._ID},
                            MediaStore.Downloads.DISPLAY_NAME + "=?",
                            new String[]{name}, null)) {
                        if (c != null && c.moveToFirst()) {
                            uri = ContentUris.withAppendedId(
                                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0));
                        }
                    }
                }
                if (uri == null) {
                    File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    File f = dir == null ? null : new File(dir, name);
                    if (f != null && f.exists()) uri = Uri.fromFile(f);
                }
                if (uri == null) return;
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri, "application/pdf");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e) {
                Bahasa.toast(BaseProfileActivity.this,
                        "PDF saved, but no viewer could open it", Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Maps the Hub's chosen download folder to a DownloadManager destination. */
    private void setDlDestination(DownloadManager.Request req, String name) {
        switch (HubState.dlFolder(this)) {
            case "Download/Osvyn":
                req.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS, "Osvyn/" + name);
                break;
            case "Documents":
                req.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOCUMENTS, name);
                break;
            case "Pictures":
                req.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_PICTURES, name);
                break;
            case "Movies":
                req.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_MOVIES, name);
                break;
            case "Music":
                req.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_MUSIC, name);
                break;
            default:
                req.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS, name);
        }
    }

    // ---------- page error card (1.7.0) ----------

    private void showPageError(String url, String desc) {
        if (stage == null || webView == null) return;
        hidePageError();
        failedUrl = url;
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(palet.bg);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(36), dp(24), dp(36), dp(24));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        box.addView(col, clp);

        TextView title = new TextView(this);
        title.setText("This page could not be loaded");
        title.setTextColor(palet.inkBar);
        title.setTextSize(17);
        title.setTypeface(Fonts.semibold(this));
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        String host = "";
        try {
            String h = Uri.parse(url).getHost();
            if (h != null) host = h;
        } catch (Exception ignored) {
        }
        TextView sub = new TextView(this);
        sub.setText((desc == null ? "Connection problem" : desc)
                + (host.isEmpty() ? "" : "\n" + host));
        sub.setTextColor(palet.inkBar2);
        sub.setTextSize(13);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(8);
        sub.setLayoutParams(slp);
        col.addView(sub);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(20);
        row.setLayoutParams(rlp);
        col.addView(row);

        TextView retry = new TextView(this);
        retry.setText("Try again");
        retry.setTextColor(0xFFFFFFFF);
        retry.setTextSize(14);
        retry.setTypeface(Fonts.semibold(this));
        android.graphics.drawable.GradientDrawable rbg =
                new android.graphics.drawable.GradientDrawable();
        rbg.setColor(Ui.AKSEN_UTAMA);
        rbg.setCornerRadius(dp(10));
        retry.setBackground(rbg);
        retry.setPadding(dp(20), dp(11), dp(20), dp(11));
        retry.setOnClickListener(v -> {
            String u = failedUrl;
            hidePageError();
            if (webView != null && u != null) webView.loadUrl(u);
        });
        row.addView(retry);

        TextView back = new TextView(this);
        back.setText("Back to Muse");
        back.setTextColor(palet.inkBar);
        back.setTextSize(14);
        back.setTypeface(Fonts.semibold(this));
        android.graphics.drawable.GradientDrawable bbg =
                new android.graphics.drawable.GradientDrawable();
        bbg.setColor(palet.pillNormal);
        bbg.setStroke(dp(1), palet.pillNormalStroke);
        bbg.setCornerRadius(dp(10));
        back.setBackground(bbg);
        back.setPadding(dp(20), dp(11), dp(20), dp(11));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = dp(10);
        back.setLayoutParams(blp);
        back.setOnClickListener(v -> {
            hidePageError();
            if (webView != null) webView.loadUrl(ProfileStore.MUSE_URL);
        });
        row.addView(back);

        stage.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        errorBox = box;
        if (Ui.motionOk(this)) {
            box.setAlpha(0f);
            box.animate().alpha(1f).setDuration(180).setInterpolator(Ui.EASE).start();
        }
    }

    private void hidePageError() {
        if (errorBox != null && stage != null) stage.removeView(errorBox);
        errorBox = null;
    }

    /** Compact error bar pinned under a popup window, with its own retry. */
    private void showPopupError(LinearLayout box, WebView popup, String url, String desc) {
        if (box == null || popup == null) return;
        View old = box.findViewWithTag("osvyn_popup_error");
        if (old != null) box.removeView(old);
        LinearLayout bar = new LinearLayout(this);
        bar.setTag("osvyn_popup_error");
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(palet.pillNormal);
        bar.setPadding(dp(14), dp(9), dp(8), dp(9));

        TextView msg = new TextView(this);
        msg.setText("Page failed to load: " + (desc == null ? "connection problem" : desc));
        msg.setTextColor(palet.inkBar);
        msg.setTextSize(12.5f);
        msg.setMaxLines(2);
        bar.addView(msg, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView retry = new TextView(this);
        retry.setText("Try again");
        retry.setTextColor(palet.tautanBar);
        retry.setTextSize(13);
        retry.setTypeface(Fonts.semibold(this));
        retry.setPadding(dp(12), dp(6), dp(12), dp(6));
        retry.setOnClickListener(v -> {
            box.removeView(bar);
            popup.loadUrl(url);
        });
        bar.addView(retry);

        box.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void toastOnUi(String msg) {
        runOnUiThread(() -> Bahasa.toast(BaseProfileActivity.this, msg, Toast.LENGTH_LONG).show());
    }

    static final String BRIDGE_JS = """
            (function () {
              if (window.__osvynBridge) return;
              window.__osvynBridge = true;
              var BATAS = 40 * 1024 * 1024;
              var seq = 0;
              function kirim(nama, blob) {
                var pembaca = new FileReader();
                pembaca.onload = function () {
                  var hasil = String(pembaca.result || '');
                  var koma = hasil.indexOf(',');
                  var b64 = koma >= 0 ? hasil.slice(koma + 1) : '';
                  var id = 'dl' + (++seq) + '_' + Date.now();
                  var CH = 200000;
                  var total = Math.max(1, Math.ceil(b64.length / CH));
                  try {
                    window.OsvynBridge.beginBlob(id, nama, blob.type || '', total);
                    for (var i = 0; i < total; i++) {
                      window.OsvynBridge.blobChunk(id, i, b64.substring(i * CH, (i + 1) * CH));
                    }
                    window.OsvynBridge.endBlob(id);
                  } catch (e) { console.warn('osvyn bridge fail:', e); }
                };
                pembaca.readAsDataURL(blob);
              }
              function namaDari(blob, a) {
                var nama = a ? (a.getAttribute('download') || a.download || '') : '';
                if (nama) return nama;
                var peta = {'text/plain':'txt','application/pdf':'pdf','image/png':'png','image/jpeg':'jpg','image/webp':'webp','application/zip':'zip','application/json':'json','text/markdown':'md','text/csv':'csv'};
                var ekst = peta[blob.type] || (blob.type.split('/')[1] || '').split('+')[0].replace(/[^a-z0-9]/gi, '');
                return 'unduhan' + (ekst ? '.' + ekst : '');
              }
              window.__osvynUnduhUrl = function (u, nama) {
                fetch(u).then(function (r) { return r.blob(); }).then(function (b) {
                  kirim(nama || namaDari(b, null), b);
                }).catch(function () {});
              };
              var klikAsli = HTMLAnchorElement.prototype.click;
              function tangani(a, programatis) {
                var href = a.getAttribute('href') || '';
                // PDF data URIs (1.7.1): the bytes ride in the href
                // itself (the Osvyn site's book sample is one). Hand
                // them to the same chunk bridge as blobs, typed as
                // PDF, so the native side saves and opens the file.
                if (href.indexOf('data:application/pdf') === 0 && href.indexOf(';base64,') > 0) {
                  var koma = href.indexOf(',');
                  var b64 = href.slice(koma + 1);
                  var namaPdf = (a.getAttribute('download') || a.download || '') || 'dokumen.pdf';
                  try {
                    var idp = 'dl' + (++seq) + '_' + Date.now();
                    var CHp = 200000;
                    var totalp = Math.max(1, Math.ceil(b64.length / CHp));
                    window.OsvynBridge.beginBlob(idp, namaPdf, 'application/pdf', totalp);
                    for (var j = 0; j < totalp; j++) {
                      window.OsvynBridge.blobChunk(idp, j, b64.substring(j * CHp, (j + 1) * CHp));
                    }
                    window.OsvynBridge.endBlob(idp);
                  } catch (e) { console.warn('osvyn pdf fail:', e); }
                  return true;
                }
                if (href.indexOf('blob:') !== 0) return false;
                var mau = programatis || a.hasAttribute('download') || (a.download || '') !== '' || !document.contains(a);
                if (!mau) return false;
                fetch(href).then(function (r) { return r.blob(); }).then(function (blob) {
                  if (blob.size > BATAS) { klikAsli.call(a); return; }
                  kirim(namaDari(blob, a), blob);
                }).catch(function () {});
                return true;
              }
              document.addEventListener('click', function (ev) {
                var a = ev.target;
                while (a && a.tagName !== 'A') a = a.parentElement;
                if (!a) return;
                if (tangani(a, false)) { ev.preventDefault(); ev.stopImmediatePropagation(); }
              }, true);
              HTMLAnchorElement.prototype.click = function () {
                if (tangani(this, true)) return;
                return klikAsli.apply(this, arguments);
              };
            })();
            """;

    /** Desktop tab press feedback: scale to .96 and back. */
    private void pressFx(View v) {
        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(110).start())
                .start();
    }

    /** Tell the in-page watcher whether this profile is on screen.
     *  Suspended while visible (notifications are suppressed then
     *  anyway), live while backgrounded. See WATCH_JS (1.4.3). */
    private void applyWatcherSuspend() {
        if (webView == null) return;
        // Master switch (1.7.7): a watcher already running in this
        // page is suspended for real (observers disconnected, scan
        // timer cleared by the script itself) while the Hub switch
        // is off, not only while the profile is on screen.
        boolean suspended = !HubState.watchEnabled(this) || inForeground || callFrozen;
        webView.evaluateJavascript(
                "window.__osvynSetWatcherSuspended && window.__osvynSetWatcherSuspended("
                        + (suspended ? "true" : "false") + ")", null);
        applyEco();
    }

    /** Eco mode (1.5.0): pass the Hub switch into the watcher. Read
     *  fresh from the shared state on every lifecycle pass, so the
     *  switch takes effect the next time a profile is opened or
     *  backgrounded, with no restart. */
    private void applyEco() {
        if (webView == null) return;
        webView.evaluateJavascript(
                "window.__osvynSetEco && window.__osvynSetEco("
                        + (HubState.eco(this) ? "true" : "false") + ")", null);
    }

    /**
     * WebRTC media permissions: voice and video calls inside Muse.
     * WebView refuses getUserMedia unless the app both holds the matching
     * Android runtime permission and grants the request here. Before
     * 1.4.0 neither existed, so the call screen only ever showed the
     * site's "allow microphone access" notice. Flow: grant at once when
     * the runtime permissions are already held; otherwise ask Android
     * first and answer the page from onRequestPermissionsResult.
     */
    private void handleMediaPermission(PermissionRequest request) {
        boolean wantAudio = false;
        boolean wantVideo = false;
        for (String r : request.getResources()) {
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) wantAudio = true;
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) wantVideo = true;
        }
        if (!wantAudio && !wantVideo) {
            request.deny();
            return;
        }
        List<String> missing = new ArrayList<>();
        if (wantAudio && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.RECORD_AUDIO);
        }
        if (wantVideo && checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.CAMERA);
        }
        if (wantAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED
                && bluetoothCallDevicePresent()) {
            // Asked only when a Bluetooth call device is actually
            // connected, so the prompt stays contextual to the call.
            missing.add(Manifest.permission.BLUETOOTH_CONNECT);
        }
        if (missing.isEmpty()) {
            request.grant(request.getResources());
            if (wantAudio) routeCallAudio();
            return;
        }
        if (pendingMediaRequest != null) {
            // One system prompt at a time. A request arriving while the
            // prompt is up is denied; the page can ask again afterwards.
            request.deny();
            return;
        }
        pendingMediaRequest = request;
        requestPermissions(missing.toArray(new String[0]), MEDIA_PERMISSION_REQUEST);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == KODE_IZIN_GALERI) {
            boolean diberi = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            selesaikanGaleriTertunda(diberi);
            return;
        }
        if (requestCode != MEDIA_PERMISSION_REQUEST || pendingMediaRequest == null) return;
        PermissionRequest req = pendingMediaRequest;
        pendingMediaRequest = null;
        // Re-check the live permission state instead of trusting the
        // result arrays: a permission already held before the prompt is
        // not listed in them, and an interrupted prompt returns empty
        // arrays.
        boolean audioOk = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        boolean videoOk = checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
        List<String> granted = new ArrayList<>();
        for (String r : req.getResources()) {
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r) && audioOk) granted.add(r);
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r) && videoOk) granted.add(r);
        }
        if (granted.isEmpty()) {
            req.deny();
        } else {
            req.grant(granted.toArray(new String[0]));
            if (audioOk) routeCallAudio();
        }
    }

    /**
     * Bluetooth call routing (1.4.2). WebView on its own never moves a
     * call to a Bluetooth headset: the page gets the microphone, but the
     * audio stays on the phone. When a call asks for the microphone and
     * a Bluetooth call device is connected, the app selects it as the
     * communication device (Android 12+ API; classic Bluetooth SCO
     * start below that). Routing is cleared when the page reloads or
     * the profile closes, which is where a call context ends.
     */
    private boolean bluetoothCallDevicePresent() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                for (AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
                    if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) return true;
                }
                return false;
            }
            return am.isBluetoothScoAvailableOffCall();
        } catch (Exception e) {
            return false;
        }
    }

    private void routeCallAudio() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED) return;
                for (AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
                    if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                        am.setCommunicationDevice(d);
                        return;
                    }
                }
            } else if (am.isBluetoothScoAvailableOffCall()) {
                am.startBluetoothSco();
                am.setBluetoothScoOn(true);
            }
        } catch (Exception ignored) {
        }
    }

    private void clearCallAudio() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice();
            } else {
                am.setBluetoothScoOn(false);
                am.stopBluetoothSco();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && fileCallback != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    results = new Uri[n];
                    for (int i = 0; i < n; i++) results[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(results);
            fileCallback = null;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        handler.removeCallbacks(sleepRunnable);
        if (slept && webView != null) {
            slept = false;
            webView.onResume();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.postDelayed(sleepRunnable, DEEP_SLEEP_MS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bahasa.pohon(this, getWindow().getDecorView());
        // App lock gate (1.7.0): profiles ask for the PIN themselves
        // after a long backgrounding, not only Splash at cold start.
        if (!LockGate.enforceIfNeeded(this)) {
            HubState.noteLockForeground(this);
        }
        // Theme re-read (1.8.2): if the theme changed in Settings
        // while this profile sat in the back stack, repaint the
        // standing chrome from the new palette; an open directory
        // sheet closes so it reopens in the new theme instead of
        // floating stale over the recoloured app.
        int temaKini = Ui.tema(this);
        if (temaTerpasang != -1 && temaKini != temaTerpasang) {
            temaTerpasang = temaKini;
            palet = Ui.palet(this);
            segarkanWarnaKrom();
            if (sheetDialog != null && sheetDialog.isShowing()) sheetDialog.dismiss();
        }
        inForeground = true;
        // Foreground again: Call Mode no longer applies to this
        // profile, and its freeze check stops.
        handler.removeCallbacks(callCheckRunnable);
        callFrozen = false;
        if (mySlotValue > 0) {
            // Reading the profile clears its message notification.
            Notify.cancelForSlot(this, mySlotValue);
            HubState.setUnread(this, mySlotValue, 0);
            UnreadWidget.refresh(this);
            lastNotifiedSig = "";
        }
        if (webView != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false);
            }
            webView.onResume();
            applyWatcherSuspend();
        }
    }

    @Override
    protected void onPause() {
        inForeground = false;
        HubState.noteLockBackground(this);
        if (webView != null) {
            applyWatcherSuspend();
            // Deliberately NO webView.onPause() here: pausing the page
            // would pause its JavaScript and silence the message
            // watcher. Only the renderer is waived, so the page stays
            // alive to hear new messages while costing little GPU.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Yield the renderer while hidden so the profile the
                // user switched to gets full GPU and CPU.
                webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true);
            }
        }
        // Backgrounded: watch for another profile's call (Call Mode).
        handler.removeCallbacks(callCheckRunnable);
        handler.postDelayed(callCheckRunnable, 3000);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (pdfSelesai != null) {
            try {
                unregisterReceiver(pdfSelesai);
            } catch (Exception ignored) {
            }
            pdfSelesai = null;
        }
        handler.removeCallbacks(sleepRunnable);
        handler.removeCallbacks(callCheckRunnable);
        // If this profile owned the call marker, its call is over.
        CallMode.setActive(this, myProfileId, false);
        clearCallAudio();
        closePopup();
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // While the lock gate covers the screen, Back must not walk
        // the page history behind it.
        if (LockGate.isShowing(this)) return;
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
