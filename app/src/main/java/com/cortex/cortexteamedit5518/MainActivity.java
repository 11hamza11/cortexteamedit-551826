package com.cortex.cortexteamedit5518;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView webView;
    private ValueCallback<Uri[]> fileUploadCallback;
    private static final int FILE_CHOOSER_REQ = 1001;
    private static final String PREF_NAME = "cx_vault_store";
    private static final String PREF_KEY = "cx_license_token";
    private static final String TG_HANDLE = "CortX_Team";
    private static final boolean HAS_TRIAL = false;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            java.util.ArrayList<String> reqs = new java.util.ArrayList<>();
            
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) reqs.add("android.permission.POST_NOTIFICATIONS");
            if (!reqs.isEmpty()) requestPermissions(reqs.toArray(new String[0]), 2002);
        }
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            NotifyHelper.showWelcomeOnce(this, "أهلاً بك في فريق Cortex ! 🎉", "تم تثبيت التطبيق بنجاح — موفق برحلتك بالفريق 💖");
        }

        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        );

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0b1120"));
        android.widget.FrameLayout rootBox = new android.widget.FrameLayout(this);
        rootBox.addView(webView, new android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        final android.widget.LinearLayout splashOverlay = new android.widget.LinearLayout(this);
        splashOverlay.setOrientation(android.widget.LinearLayout.VERTICAL);
        splashOverlay.setGravity(android.view.Gravity.CENTER);
        splashOverlay.setBackgroundColor(Color.parseColor("#0b1120"));
        float dens = getResources().getDisplayMetrics().density;
        android.widget.ImageView logoImg = new android.widget.ImageView(this);
        logoImg.setImageResource(R.mipmap.ic_launcher);
        int logoPx = (int) (112 * dens);
        android.widget.LinearLayout.LayoutParams lpLogo = new android.widget.LinearLayout.LayoutParams(logoPx, logoPx);
        lpLogo.bottomMargin = (int) (18 * dens);
        splashOverlay.addView(logoImg, lpLogo);
        android.widget.TextView titleTv = new android.widget.TextView(this);
        titleTv.setText(getString(R.string.app_name));
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(22f);
        titleTv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titleTv.setGravity(android.view.Gravity.CENTER);
        splashOverlay.addView(titleTv);
        rootBox.addView(splashOverlay, new android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(rootBox);
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            splashOverlay.animate().alpha(0f).setDuration(350).withEndAction(() -> rootBox.removeView(splashOverlay)).start();
        }, 2000);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, android.webkit.WebResourceRequest request) {
                android.webkit.WebResourceResponse r = serveVfsRequest(request);
                return r != null ? r : super.shouldInterceptRequest(view, request);
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                String url = (request != null && request.getUrl() != null) ? request.getUrl().toString() : null;
                return handleExternalUrl(url);
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleExternalUrl(url);
            }
            private boolean handleExternalUrl(String url) {
                if (url != null && (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("tg://") || url.startsWith("mailto:") || url.startsWith("tel:") || url.startsWith("whatsapp:"))) {
                    if (!url.startsWith("https://app.local/")) {
                        openExternalInBrowser(url);
                        return true;
                    }
                }
                return false;
            }
        });
        webView.setDownloadListener((url, ua, cd, mime, len) -> {
            if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) openExternalInBrowser(url);
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final android.webkit.PermissionRequest request) {
                runOnUiThread(() -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        request.grant(request.getResources());
                    }
                });
            }
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView.HitTestResult hit = view.getHitTestResult();
                String url = hit != null ? hit.getExtra() : null;
                if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                    openExternalInBrowser(url);
                }
                return false;
            }
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (fileUploadCallback != null) fileUploadCallback.onReceiveValue(null);
                fileUploadCallback = filePathCallback;
                try {
                    startActivityForResult(fileChooserParams.createIntent(), FILE_CHOOSER_REQ);
                } catch (Exception e) {
                    Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                    fallback.addCategory(Intent.CATEGORY_OPENABLE);
                    fallback.setType("*/*");
                    startActivityForResult(Intent.createChooser(fallback, "اختر ملفاً"), FILE_CHOOSER_REQ);
                }
                return true;
            }
        });
        IntegrityGuard.harden(this);
        webView.addJavascriptInterface(new VaultBridge(), "VaultBridge");
        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

        // 1. Check saved verified license -> decrypt obfuscated payload directly in RAM
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String savedToken = prefs.getString(PREF_KEY, null);
        if (savedToken != null) {
            try {
                byte[] decryptedBytes = CryptoVault.verifyAndDecryptBytes(this, savedToken);
                loadPayloadBytes(decryptedBytes);
                return;
            } catch (Exception ex) {
                prefs.edit().remove(PREF_KEY).apply();
                if (ex.getMessage() != null && !ex.getMessage().isEmpty()) {
                    Toast.makeText(this, ex.getMessage(), Toast.LENGTH_LONG).show();
                }
                loadEncryptedLockScreen();
                return;
            }
        }

        // 2. Unpaid user: show encrypted Trial if enabled, else encrypted Lock Screen
        if (HAS_TRIAL && CryptoVault.checkBuiltInTrialAllowed(this)) {
            try {
                loadPayloadBytes(IntegrityGuard.decryptBundledBytes(this, "t_a0bead.idx"));
            } catch (Exception e) {
                loadEncryptedLockScreen();
            }
        } else {
            loadEncryptedLockScreen();
        }
    }

    private void openExternalInBrowser(String url) {
        runOnUiThread(() -> {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "تعذر فتح الرابط في المتصفح", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private class AndroidBridge {
        @JavascriptInterface
        public String saveBase64File(String filename, String mimeType, String base64Data) {
            try {
                byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                String safeName = (filename == null || filename.trim().isEmpty())
                    ? "download.bin"
                    : filename.replaceAll("[^a-zA-Z0-9._-]", "_");
                String mime = (mimeType == null || mimeType.isEmpty()) ? "application/octet-stream" : mimeType;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
                    cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                    cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver resolver = getContentResolver();
                    Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        try (OutputStream os = resolver.openOutputStream(uri)) {
                            if (os != null) os.write(bytes);
                        }
                    }
                } else {
                    File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    if (dir == null) dir = getFilesDir();
                    if (!dir.exists()) dir.mkdirs();
                    File out = new File(dir, safeName);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(bytes);
                    }
                }
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "تم حفظ الملف في التنزيلات: " + safeName, Toast.LENGTH_LONG).show());
                return "OK";
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "تعذر الحفظ: " + e.getMessage(), Toast.LENGTH_LONG).show());
                return "ERR";
            }
        }

        @JavascriptInterface
        public void openInChrome(String url) {
            if (url != null && !url.isEmpty()) openExternalInBrowser(url);
        }

        @JavascriptInterface
        public void notify(String title, String body) {
            NotifyHelper.show(MainActivity.this, title, body);
        }

        @JavascriptInterface
        public void notifyRich(String title, String body, String style, String colorHex) {
            NotifyHelper.showRich(MainActivity.this, title, body, style, colorHex);
        }

        @JavascriptInterface
        public void notifyById(String id) {
            NotifyHelper.showById(MainActivity.this, id);
        }

        @JavascriptInterface
        public void scheduleNotification(String title, String body, int delayMinutes) {
            NotifyHelper.scheduleOnce(MainActivity.this, title, body, delayMinutes);
        }

        @JavascriptInterface
        public void schedulePeriodicNotification(String title, String body, int intervalHours) {
            NotifyHelper.schedulePeriodic(MainActivity.this, title, body, intervalHours);
        }

        @JavascriptInterface
        public long getRemainingDays() {
            return getSharedPreferences("cx_clock_guard", MODE_PRIVATE).getLong("rem_days", -1L);
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(() -> {
                try {
                    android.print.PrintManager pm = (android.print.PrintManager) getSystemService(android.content.Context.PRINT_SERVICE);
                    if (pm != null && webView != null) {
                        String jobName = getString(R.string.app_name) + " Document";
                        pm.print(jobName, webView.createPrintDocumentAdapter(jobName), new android.print.PrintAttributes.Builder().build());
                    }
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "تعذر فتح الطباعة", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private final java.util.HashMap<String, byte[]> vfsMap = new java.util.HashMap<>();
    private String vfsEntry = "index.html";
    private int vfsNavSeq = 0;

    private static String guessMime(String path) {
        String p = path == null ? "" : path.toLowerCase(java.util.Locale.ROOT);
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".js") || p.endsWith(".mjs")) return "application/javascript";
        if (p.endsWith(".json")) return "application/json";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".gif")) return "image/gif";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".ico")) return "image/x-icon";
        if (p.endsWith(".mp3")) return "audio/mpeg";
        if (p.endsWith(".wav")) return "audio/wav";
        if (p.endsWith(".ogg")) return "audio/ogg";
        if (p.endsWith(".m4a")) return "audio/mp4";
        if (p.endsWith(".mp4")) return "video/mp4";
        if (p.endsWith(".webm")) return "video/webm";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".woff")) return "font/woff";
        if (p.endsWith(".ttf")) return "font/ttf";
        if (p.endsWith(".otf")) return "font/otf";
        if (p.endsWith(".wasm")) return "application/wasm";
        if (p.endsWith(".avif")) return "image/avif";
        if (p.endsWith(".glb")) return "model/gltf-binary";
        if (p.endsWith(".gltf")) return "model/gltf+json";
        if (p.endsWith(".pdf")) return "application/pdf";
        if (p.endsWith(".txt") || p.endsWith(".xml")) return "text/plain";
        return "application/octet-stream";
    }

    private void loadPayloadBytes(byte[] raw) {
        synchronized (vfsMap) {
            vfsMap.clear();
            vfsEntry = "index.html";
            if (raw != null && raw.length >= 10 && raw[0] == 0x43 && raw[1] == 0x58 && raw[2] == 0x56 && raw[3] == 0x31) {
                int pos = 4;
                int eLen = ((raw[pos] & 0xFF) << 8) | (raw[pos + 1] & 0xFF);
                pos += 2;
                vfsEntry = new String(raw, pos, eLen, java.nio.charset.StandardCharsets.UTF_8);
                pos += eLen;
                int count = ((raw[pos] & 0xFF) << 24) | ((raw[pos + 1] & 0xFF) << 16) | ((raw[pos + 2] & 0xFF) << 8) | (raw[pos + 3] & 0xFF);
                pos += 4;
                for (int i = 0; i < count && pos + 2 <= raw.length; i++) {
                    int pLen = ((raw[pos] & 0xFF) << 8) | (raw[pos + 1] & 0xFF);
                    pos += 2;
                    String rel = new String(raw, pos, pLen, java.nio.charset.StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
                    pos += pLen;
                    int dLen = ((raw[pos] & 0xFF) << 24) | ((raw[pos + 1] & 0xFF) << 16) | ((raw[pos + 2] & 0xFF) << 8) | (raw[pos + 3] & 0xFF);
                    pos += 4;
                    byte[] data = java.util.Arrays.copyOfRange(raw, pos, Math.min(raw.length, pos + dLen));
                    pos += dLen;
                    vfsMap.put(rel, data);
                }
                java.util.Arrays.fill(raw, (byte) 0);
            } else {
                vfsMap.put("index.html", raw != null ? raw : new byte[0]);
            }
        }
        vfsNavSeq++;
        webView.loadUrl("https://app.local/" + vfsEntry + "?v=" + vfsNavSeq);
    }

    private android.webkit.WebResourceResponse serveVfsRequest(android.webkit.WebResourceRequest req) {
        Uri uri = req != null ? req.getUrl() : null;
        if (uri == null || !"app.local".equalsIgnoreCase(uri.getHost())) return null;
        String path = uri.getPath();
        if (path == null) path = "";
        while (path.startsWith("/")) path = path.substring(1);
        if (path.isEmpty()) path = vfsEntry;
        byte[] data;
        synchronized (vfsMap) {
            data = vfsMap.get(path.toLowerCase(java.util.Locale.ROOT));
            if (data == null && path.endsWith("/")) data = vfsMap.get((path + "index.html").toLowerCase(java.util.Locale.ROOT));
        }
        if (data == null) return null;
        String mime = guessMime(path);
        String enc = (mime.startsWith("text/") || mime.contains("javascript") || mime.contains("json") || mime.contains("svg")) ? "UTF-8" : null;
        java.util.Map<String, String> reqHdrs = req.getRequestHeaders();
        String rangeHdr = reqHdrs != null ? reqHdrs.get("Range") : null;
        if (rangeHdr == null && reqHdrs != null) rangeHdr = reqHdrs.get("range");
        if (rangeHdr != null && rangeHdr.startsWith("bytes=") && data.length > 0) {
            try {
                String[] parts = rangeHdr.substring(6).split("-", -1);
                int start = parts[0].isEmpty() ? 0 : Integer.parseInt(parts[0]);
                int end = (parts.length > 1 && !parts[1].isEmpty()) ? Math.min(data.length - 1, Integer.parseInt(parts[1])) : (data.length - 1);
                if (start >= 0 && start <= end && end < data.length) {
                    int len = end - start + 1;
                    java.util.HashMap<String, String> h = new java.util.HashMap<>();
                    h.put("Accept-Ranges", "bytes");
                    h.put("Content-Range", "bytes " + start + "-" + end + "/" + data.length);
                    h.put("Content-Length", String.valueOf(len));
                    return new android.webkit.WebResourceResponse(mime, enc, 206, "Partial Content", h, new java.io.ByteArrayInputStream(data, start, len));
                }
            } catch (Throwable ignored) {}
        }
        java.util.HashMap<String, String> h = new java.util.HashMap<>();
        h.put("Accept-Ranges", "bytes");
        h.put("Content-Length", String.valueOf(data.length));
        return new android.webkit.WebResourceResponse(mime, enc, 200, "OK", h, new java.io.ByteArrayInputStream(data));
    }

    private void loadEncryptedLockScreen() {
        try {
            loadPayloadBytes(IntegrityGuard.decryptBundledBytes(this, "k_fec977.dat"));
        } catch (Exception e) {
            webView.loadData("<h3>Lock screen error</h3>", "text/html", "UTF-8");
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.clearCache(true);
            webView.clearHistory();
        }
        super.onDestroy();
    }

    private class VaultBridge {
        @JavascriptInterface
        public String getDeviceCode() {
            return CryptoVault.getDeviceCode(MainActivity.this);
        }

        @JavascriptInterface
        public void copyDeviceCode() {
            String code = CryptoVault.getDeviceCode(MainActivity.this);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("DeviceCode", code));
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "تم نسخ كود الجهاز: " + code, Toast.LENGTH_SHORT).show());
        }

        @JavascriptInterface
        public String pasteClipboard() {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(MainActivity.this);
                return cs != null ? cs.toString() : "";
            }
            return "";
        }

        @JavascriptInterface
        public void openTelegram() {
            String code = CryptoVault.getDeviceCode(MainActivity.this);
            String msg = Uri.encode("مرحباً، أرغب بتفعيل تطبيق " + getString(R.string.app_name) + "\nكود جهازي: " + code);
            openExternalInBrowser("https://t.me/" + TG_HANDLE + "?text=" + msg);
        }

        @JavascriptInterface
        public void openActivation() {
            runOnUiThread(() -> loadEncryptedLockScreen());
        }

        @JavascriptInterface
        public void openTrial() {
            if (HAS_TRIAL && CryptoVault.checkBuiltInTrialAllowed(MainActivity.this)) {
                runOnUiThread(() -> {
                    try {
                        loadPayloadBytes(IntegrityGuard.decryptBundledBytes(MainActivity.this, "t_a0bead.idx"));
                    } catch (Exception ignored) {}
                });
            } else if (HAS_TRIAL) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "انتهت مدة النسخة التجريبية — يرجى التفعيل للمتابعة.", Toast.LENGTH_LONG).show());
            }
        }

        @JavascriptInterface
        public String activate(String code) {
            SharedPreferences p = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
            long lockUntil = p.getLong("cx_lock_until", 0L);
            long now = System.currentTimeMillis();
            if (now < lockUntil) {
                long secs = Math.max(1L, (lockUntil - now) / 1000L);
                return "محاولات خاطئة كثيرة — انتظر " + secs + " ثانية.";
            }
            try {
                byte[] decryptedBytes = CryptoVault.verifyAndDecryptBytes(MainActivity.this, code);
                p.edit().putString(PREF_KEY, code.trim()).putInt("cx_fails", 0).putLong("cx_lock_until", 0L).apply();
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "تم التفعيل بنجاح! مرحباً بالنسخة الكاملة 🎉", Toast.LENGTH_SHORT).show();
                    loadPayloadBytes(decryptedBytes);
                });
                return "OK";
            } catch (Exception e) {
                int fails = p.getInt("cx_fails", 0) + 1;
                SharedPreferences.Editor ed = p.edit().putInt("cx_fails", fails);
                if (fails >= 5) {
                    ed.putLong("cx_lock_until", now + 30000L).putInt("cx_fails", 0);
                }
                ed.apply();
                return e.getMessage() != null ? e.getMessage() : "رمز التفعيل غير صالح.";
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQ) {
            if (fileUploadCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && data != null) {
                    if (data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                        int cnt = data.getClipData().getItemCount();
                        results = new Uri[cnt];
                        for (int i = 0; i < cnt; i++) results[i] = data.getClipData().getItemAt(i).getUri();
                    } else if (data.getData() != null) {
                        results = new Uri[]{ data.getData() };
                    } else {
                        results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                    }
                }
                fileUploadCallback.onReceiveValue(results);
                fileUploadCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 2002 && (Build.VERSION.SDK_INT < 33 || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED)) {
            NotifyHelper.showWelcomeOnce(this, "أهلاً بك في فريق Cortex ! 🎉", "تم تثبيت التطبيق بنجاح — موفق برحلتك بالفريق 💖");
        }
    }
}
