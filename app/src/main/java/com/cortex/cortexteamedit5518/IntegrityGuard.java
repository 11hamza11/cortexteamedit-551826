/*
 * Proprietary & Confidential Software — Copyright (c) @CortX_Team.
 * Unauthorized reverse engineering, decompilation, tampering, or redistribution is strictly prohibited.
 */
package com.cortex.cortexteamedit5518;

import android.app.Activity;
import android.content.Context;
import android.os.Debug;
import android.webkit.WebView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class IntegrityGuard {
    private static final int M = 59;
    private static final int[] K_PART = new int[]{229,67,89,41,30,80,16,158,161,12,179,40,118,70,57,91,140,82,198,22,69,108,186,199,186,169,63,91,162,231,39,129};
    private static final String EXPECTED_SIG_HASH = "__CX_APK_SIG_SHA256__";

    private IntegrityGuard() {}

    public static void harden(Activity act) {
        try {
            WebView.setWebContentsDebuggingEnabled(false);
            if (true) {
                if (!verifyApkSignature(act)) {
                    act.finishAffinity();
                    System.exit(0);
                }
            }
            if (false) {
                boolean isDbgFlag = true && ((act.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0);
                if (isDbgFlag || Debug.isDebuggerConnected() || Debug.waitingForDebugger() || detectHooks(act)) {
                    act.finishAffinity();
                    System.exit(0);
                }
            }
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("deprecation")
    private static boolean verifyApkSignature(Activity act) {
        try {
            if (EXPECTED_SIG_HASH == null || EXPECTED_SIG_HASH.startsWith("__") || EXPECTED_SIG_HASH.length() != 64) {
                return true;
            }
            android.content.pm.PackageManager pm = act.getPackageManager();
            android.content.pm.Signature[] sigs = null;
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                android.content.pm.PackageInfo pi = pm.getPackageInfo(act.getPackageName(), android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo != null) {
                    sigs = pi.signingInfo.hasMultipleSigners() ? pi.signingInfo.getApkContentsSigners() : pi.signingInfo.getSigningCertificateHistory();
                }
            } else {
                android.content.pm.PackageInfo pi = pm.getPackageInfo(act.getPackageName(), android.content.pm.PackageManager.GET_SIGNATURES);
                sigs = pi.signatures;
            }
            if (sigs == null || sigs.length == 0) return false;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (android.content.pm.Signature s : sigs) {
                byte[] d = md.digest(s.toByteArray());
                StringBuilder sb = new StringBuilder(64);
                for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b & 0xFF));
                if (EXPECTED_SIG_HASH.equalsIgnoreCase(sb.toString())) return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean detectHooks(Activity act) {
        try {
            String[] badClasses = new String[]{"de.robv.android.xposed.XposedBridge", "com.saurik.substrate.MS$2"};
            for (String cls : badClasses) {
                try { Class.forName(cls); return true; } catch (ClassNotFoundException ignored) {}
            }
            String[] badPaths = new String[]{"/data/local/tmp/frida-server", "/data/local/tmp/re.frida.server"};
            for (String p : badPaths) {
                if (new File(p).exists()) return true;
            }
            // Detect Virtual/Parallel Space cloners via anomalous data directory path
            String dataDir = act.getFilesDir().getAbsolutePath();
            String pkg = act.getPackageName();
            if (dataDir.contains("virtual") || dataDir.contains("parallel") || dataDir.contains("dual") || !dataDir.contains(pkg)) {
                return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static byte[] decryptBundledBytes(Context ctx, String assetName) throws Exception {
        byte[] aesKey = new byte[K_PART.length];
        for (int i = 0; i < K_PART.length; i++) {
            aesKey[i] = (byte) ((K_PART[i] ^ ((M + i * 31) & 0xFF)) & 0xFF);
        }
        InputStream is = ctx.getAssets().open(assetName);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
        is.close();
        byte[] encAll = bos.toByteArray();
        int macOffset = encAll.length - 32;
        byte[] ivAndCipher = Arrays.copyOfRange(encAll, 0, macOffset);
        byte[] fileMac = Arrays.copyOfRange(encAll, macOffset, encAll.length);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(aesKey, "HmacSHA256"));
        if (!MessageDigest.isEqual(mac.doFinal(ivAndCipher), fileMac)) {
            throw new SecurityException("Tampered payload");
        }
        byte[] iv = Arrays.copyOfRange(ivAndCipher, 0, 16);
        byte[] cipherBytes = Arrays.copyOfRange(ivAndCipher, 16, ivAndCipher.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new IvParameterSpec(iv));
            return cipher.doFinal(cipherBytes);
        } finally {
            Arrays.fill(aesKey, (byte) 0);
        }
    }

    public static String decryptBundledAsset(Context ctx, String assetName) throws Exception {
        byte[] raw = decryptBundledBytes(ctx, assetName);
        try {
            return new String(raw, StandardCharsets.UTF_8);
        } finally {
            Arrays.fill(raw, (byte) 0);
        }
    }
}
