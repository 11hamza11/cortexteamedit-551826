package com.cortex.cortexteamedit5518;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class CryptoVault {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final String VERIFY_KEY_HASH = "e8b494a3cb2994d628123c45c32c8d4ff2832423d8d83059aa63e1f45cc54d11";
    private static final String APP_SALT = "cx_official_master_v7_salt_9f3a";
    private static final String KEY_SCOPE = "CORTEX_OFFICIAL_MASTER_V7";

    private CryptoVault() {}

    @SuppressLint("HardwareIds")
    public static String getDeviceCode(Context ctx) {
        try {
            String aid = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ANDROID_ID);
            if (aid == null || aid.isEmpty()) aid = "FALLBACK_ID";
            android.content.SharedPreferences idPrefs = ctx.getSharedPreferences("cx_dev_nonce", Context.MODE_PRIVATE);
            String installNonce = idPrefs.getString("n", null);
            if (installNonce == null || installNonce.isEmpty()) {
                byte[] rnd = new byte[16];
                new java.security.SecureRandom().nextBytes(rnd);
                installNonce = toHex(rnd);
                idPrefs.edit().putString("n", installNonce).apply();
            }
            String raw = aid + "|" + Build.BRAND + "|" + Build.MODEL + "|" + Build.HARDWARE + "|" + Build.BOARD + "|" + ctx.getPackageName() + "|" + installNonce + "|" + APP_SALT;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            for (int r = 0; r < 3; r++) h = md.digest(h);
            StringBuilder sb = new StringBuilder(14);
            for (int i = 0; i < 12; i++) {
                if (i == 4 || i == 8) sb.append('-');
                sb.append(ALPHABET.charAt((h[i] & 0xFF) % 32));
            }
            return sb.toString();
        } catch (Exception e) {
            return "ERR0-0000-0000";
        }
    }

    private static byte[] deriveWrapKey(String deviceCode, String pkg, String expiry) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] h = md.digest(("CX-WRAP-V2|" + deviceCode + "|" + pkg + "|" + expiry + "|" + APP_SALT).getBytes(StandardCharsets.UTF_8));
        for (int i = 0; i < 2000; i++) {
            byte[] suffix = ("|" + i + "|" + deviceCode).getBytes(StandardCharsets.UTF_8);
            byte[] comb = new byte[h.length + suffix.length];
            System.arraycopy(h, 0, comb, 0, h.length);
            System.arraycopy(suffix, 0, comb, h.length, suffix.length);
            h = md.digest(comb);
        }
        return h;
    }

    private static byte[] sha256(byte[] data) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(data);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b & 0xFF));
        return sb.toString();
    }

    private static byte[] hmacSha256(byte[] key, byte[] msg) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(msg);
    }

    private static String computeVerifyHash(byte[] kBytes) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update("CX-VERIFY-V2|".getBytes(StandardCharsets.UTF_8));
        md.update(kBytes);
        md.update(("|" + APP_SALT).getBytes(StandardCharsets.UTF_8));
        return toHex(md.digest());
    }

    private static final long BUILD_EPOCH_UTC = 1797232902896L;
    private static final long SYRIA_DST_GRACE_MS = 5400000L; // 90 min UTC tolerance for Syria DST / timezone edge cases
    private static final String TRIAL_LIMIT_TYPE = "unlimited";
    private static final long TRIAL_LIMIT_VALUE = 3L;

    private static byte[] deriveVaultStateKey(Context ctx) throws Exception {
        String hw = android.provider.Settings.Secure.getString(ctx.getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
        if (hw == null) hw = "hw";
        return sha256(("CX-VSTATE-V9|" + hw + "|" + APP_SALT + "|" + KEY_SCOPE).getBytes(StandardCharsets.UTF_8));
    }

    private static String signVaultState(Context ctx, long maxUtc, String burned, String actCid, long actEnd, long trStart, long trOpens) throws Exception {
        String payload = maxUtc + "|" + burned + "|" + actCid + "|" + actEnd + "|" + trStart + "|" + trOpens;
        return toHex(hmacSha256(deriveVaultStateKey(ctx), payload.getBytes(StandardCharsets.UTF_8)));
    }

    // Military-Grade Syria/DST/Travel-Safe Monotonic UTC ClockGuard (Zero background threads, <1ms)
    public static long getVerifiedUtcNow(Context ctx) throws Exception {
        long nowUtc = System.currentTimeMillis();
        if (nowUtc < (BUILD_EPOCH_UTC - 86400000L)) {
            throw new SecurityException("تاريخ الهاتف قديم وغير صحيح! اضبط التاريخ والوقت الصحيح للمتابعة.");
        }
        android.content.SharedPreferences p = ctx.getSharedPreferences("cx_clock_guard", Context.MODE_PRIVATE);
        long maxUtc = p.getLong("v_max_utc", 0L);
        String burned = p.getString("v_burned", "");
        String actCid = p.getString("v_act_cid", "");
        long actEnd = p.getLong("v_act_end", 0L);
        long trStart = p.getLong("v_tr_start", 0L);
        long trOpens = p.getLong("v_tr_opens", 0L);
        String sig = p.getString("v_sig", "");

        android.content.SharedPreferences mPrefs = ctx.getSharedPreferences("cx_ui_metrics", Context.MODE_PRIVATE);
        long mMaxUtc = mPrefs.getLong("m_u", 0L);
        String mBurned = mPrefs.getString("m_b", "");
        String mSig = mPrefs.getString("m_sig", "");
        if (mMaxUtc > 0L) {
            String expMSig = toHex(hmacSha256(deriveVaultStateKey(ctx), ("M|" + mMaxUtc + "|" + mBurned).getBytes(StandardCharsets.UTF_8)));
            if (!MessageDigest.isEqual(expMSig.getBytes(StandardCharsets.UTF_8), mSig.getBytes(StandardCharsets.UTF_8))) {
                throw new SecurityException("تم رصد تعديل غير مصرح به في النسخة الاحتياطية لسجل الحماية!");
            }
            if (maxUtc == 0L) {
                throw new SecurityException("تم رصد محاولة حذف سجل الحماية وإعادة التصفير!");
            }
        }
        if (maxUtc > 0L) {
            String expSig = signVaultState(ctx, maxUtc, burned, actCid, actEnd, trStart, trOpens);
            if (!MessageDigest.isEqual(expSig.getBytes(StandardCharsets.UTF_8), sig.getBytes(StandardCharsets.UTF_8))) {
                throw new SecurityException("تم رصد تعديل غير مصرح به في سجل الحماية!");
            }
            long guardMax = Math.max(maxUtc, mMaxUtc);
            if (nowUtc < (guardMax - SYRIA_DST_GRACE_MS)) {
                throw new SecurityException("تم رصد إرجاع ساعة الهاتف للخلف! أعد ضبط الوقت الصحيح للمتابعة.");
            }

        }
        // Monotonic elapsed-time safeguard within boot session
        long lastEl = p.getLong("v_last_el", 0L);
        long curEl = android.os.SystemClock.elapsedRealtime();
        long effectiveUtc = Math.max(nowUtc, maxUtc);
        if (lastEl > 0L && curEl > lastEl && maxUtc > 0L) {
            effectiveUtc = Math.max(effectiveUtc, maxUtc + (curEl - lastEl));
        }
        if (effectiveUtc > maxUtc) {
            String newSig = signVaultState(ctx, effectiveUtc, burned, actCid, actEnd, trStart, trOpens);
            p.edit().putLong("v_max_utc", effectiveUtc).putLong("v_last_el", curEl).putString("v_sig", newSig).apply();
            String newMSig = toHex(hmacSha256(deriveVaultStateKey(ctx), ("M|" + effectiveUtc + "|" + burned).getBytes(StandardCharsets.UTF_8)));
            mPrefs.edit().putLong("m_u", effectiveUtc).putString("m_b", burned).putString("m_sig", newMSig).apply();
        }
        return effectiveUtc;
    }

    public static boolean checkBuiltInTrialAllowed(Context ctx) {
        if ("unlimited".equals(TRIAL_LIMIT_TYPE)) return true;
        try {
            long nowUtc = getVerifiedUtcNow(ctx);
            android.content.SharedPreferences p = ctx.getSharedPreferences("cx_clock_guard", Context.MODE_PRIVATE);
            long maxUtc = Math.max(nowUtc, p.getLong("v_max_utc", 0L));
            String burned = p.getString("v_burned", "");
            String actCid = p.getString("v_act_cid", "");
            long actEnd = p.getLong("v_act_end", 0L);
            long trStart = p.getLong("v_tr_start", 0L);
            long trOpens = p.getLong("v_tr_opens", 0L);
            if (trStart == 0L) trStart = nowUtc;
            trOpens++;
            String newSig = signVaultState(ctx, maxUtc, burned, actCid, actEnd, trStart, trOpens);
            p.edit().putLong("v_max_utc", maxUtc).putLong("v_tr_start", trStart).putLong("v_tr_opens", trOpens).putString("v_sig", newSig).apply();
            if ("opens".equals(TRIAL_LIMIT_TYPE)) return trOpens <= TRIAL_LIMIT_VALUE;
            if ("hours".equals(TRIAL_LIMIT_TYPE)) return (nowUtc - trStart) <= (TRIAL_LIMIT_VALUE * 3600000L);
            if ("days".equals(TRIAL_LIMIT_TYPE)) return (nowUtc - trStart) <= (TRIAL_LIMIT_VALUE * 86400000L);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static long parseUtcStamp(String s, boolean endOfDayIf8) throws Exception {
        SimpleDateFormat sdf;
        if (s != null && s.length() == 12) {
            sdf = new SimpleDateFormat("yyyyMMddHHmm", Locale.US);
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            Date d = sdf.parse(s);
            if (d == null) throw new IllegalArgumentException("تاريخ غير صالح.");
            return d.getTime();
        } else if (s != null && s.length() == 8) {
            sdf = new SimpleDateFormat("yyyyMMdd", Locale.US);
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            Date d = sdf.parse(s);
            if (d == null) throw new IllegalArgumentException("تاريخ غير صالح.");
            return d.getTime() + (endOfDayIf8 ? 86399000L : 0L);
        }
        throw new IllegalArgumentException("صيغة التاريخ في الرمز غير صالحة.");
    }

    private static byte[] deriveUniversalWrapKey(String seed) throws Exception {
        byte[] st = sha256(seed.getBytes(StandardCharsets.UTF_8));
        byte[] sb = APP_SALT.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < 2000; i++) {
            byte[] comb = new byte[st.length + sb.length];
            System.arraycopy(st, 0, comb, 0, st.length);
            System.arraycopy(sb, 0, comb, st.length, sb.length);
            st = sha256(comb);
        }
        return st;
    }

    public static byte[] verifyAndDecryptBytes(Context ctx, String token) throws Exception {
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalArgumentException("الرجاء إدخال رمز التفعيل.");
        }
        String cleanToken = token.trim().replaceAll("\\s+", "");
        String[] parts = cleanToken.split("\\.");
        String kind = parts.length > 0 ? parts[0] : "";
        long nowUtc = getVerifiedUtcNow(ctx);
        android.content.SharedPreferences clkPrefs = ctx.getSharedPreferences("cx_clock_guard", Context.MODE_PRIVATE);
        String pkg = KEY_SCOPE;

        byte[] wrapKey;
        byte[] wrapped;
        String macMsg;
        String macB64;

        if ("CX2".equals(kind) && parts.length == 4) {
            String expiry = parts[1];
            String wrappedB64 = parts[2];
            macB64 = parts[3];
            if (!"LIFETIME".equals(expiry)) {
                long expUtc = parseUtcStamp(expiry, true);
                if (nowUtc > expUtc) {
                    throw new IllegalArgumentException("انتهت صلاحية اشتراكك — تواصل معنا للتجديد.");
                }
                long remDays = Math.max(0L, (expUtc - nowUtc) / 86400000L);
                clkPrefs.edit().putLong("rem_days", remDays).putString("exp_str", expiry).apply();
            } else {
                clkPrefs.edit().putLong("rem_days", -1L).putString("exp_str", "LIFETIME").apply();
            }
            String deviceCode = getDeviceCode(ctx);
            wrapped = Base64.decode(wrappedB64, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            wrapKey = deriveWrapKey(deviceCode, pkg, expiry);
            macMsg = "CX2|" + deviceCode + "|" + pkg + "|" + expiry + "|" + wrappedB64;
        } else if ("CX3U".equals(kind) && parts.length == 5) {
            String cid = parts[1];
            String durHStr = parts[2];
            String wrappedB64 = parts[3];
            macB64 = parts[4];
            long durH = Long.parseLong(durHStr);
            if (durH < 1L || durH > 87600L) throw new SecurityException("مدة التجربة غير صالحة.");
            wrapped = Base64.decode(wrappedB64, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            wrapKey = deriveUniversalWrapKey("CX3U|" + pkg + "|" + cid + "|" + durHStr + "|" + APP_SALT);
            macMsg = "CX3U|" + pkg + "|" + cid + "|" + durHStr + "|" + wrappedB64;
        } else if ("CX3W".equals(kind) && parts.length == 5) {
            String sUtcStr = parts[1];
            String eUtcStr = parts[2];
            String wrappedB64 = parts[3];
            macB64 = parts[4];
            long sUtc = parseUtcStamp(sUtcStr, false);
            long eUtc = parseUtcStamp(eUtcStr, true);
            if (nowUtc < sUtc) throw new IllegalArgumentException("لم يبدأ وقت هذا الكود بعد!");
            if (nowUtc > eUtc) throw new IllegalArgumentException("انتهت الصلاحية الزمنية لهذا الكود.");
            long remDays = Math.max(0L, (eUtc - nowUtc) / 86400000L);
            clkPrefs.edit().putLong("rem_days", remDays).putString("exp_str", eUtcStr).apply();
            wrapped = Base64.decode(wrappedB64, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            wrapKey = deriveUniversalWrapKey("CX3W|" + pkg + "|" + sUtcStr + "|" + eUtcStr + "|" + APP_SALT);
            macMsg = "CX3W|" + pkg + "|" + sUtcStr + "|" + eUtcStr + "|" + wrappedB64;
        } else {
            throw new IllegalArgumentException("صيغة رمز التفعيل غير صحيحة (يجب أن يبدأ بـ CX2 أو CX3U أو CX3W).");
        }

        if (wrapped.length != 32) {
            throw new SecurityException("رمز التفعيل تالف.");
        }
        byte[] aesKey = new byte[32];
        for (int i = 0; i < 32; i++) {
            aesKey[i] = (byte) (wrapped[i] ^ wrapKey[i]);
        }

        if (!VERIFY_KEY_HASH.equals(computeVerifyHash(aesKey))) {
            Arrays.fill(wrapKey, (byte) 0);
            Arrays.fill(aesKey, (byte) 0);
            throw new SecurityException("رمز التفعيل غير صالح أو مخصص لجهاز آخر!");
        }

        byte[] expectedMac = Arrays.copyOfRange(hmacSha256(aesKey, macMsg.getBytes(StandardCharsets.UTF_8)), 0, 16);
        byte[] givenMac = Base64.decode(macB64, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        if (!MessageDigest.isEqual(expectedMac, givenMac)) {
            Arrays.fill(wrapKey, (byte) 0);
            Arrays.fill(aesKey, (byte) 0);
            throw new SecurityException("توقيع رمز التفعيل غير صالح!");
        }

        // Enforce One-Shot Burn for CX3U Universal Trial codes (bound to Hardware ID + HMAC-signed vault!)
        if ("CX3U".equals(kind)) {
            String cid = parts[1];
            long durH = Long.parseLong(parts[2]);
            String hw = android.provider.Settings.Secure.getString(ctx.getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
            if (hw == null) hw = "hw";
            String burnId = toHex(sha256((hw + "|" + pkg + "|" + cid).getBytes(StandardCharsets.UTF_8))).substring(0, 16);
            long maxUtc = Math.max(nowUtc, clkPrefs.getLong("v_max_utc", 0L));
            String burned = clkPrefs.getString("v_burned", "");
            String actCid = clkPrefs.getString("v_act_cid", "");
            long actEnd = clkPrefs.getLong("v_act_end", 0L);
            long trStart = clkPrefs.getLong("v_tr_start", 0L);
            long trOpens = clkPrefs.getLong("v_tr_opens", 0L);
            if (("," + burned + ",").contains("," + burnId + ",")) {
                Arrays.fill(wrapKey, (byte) 0);
                Arrays.fill(aesKey, (byte) 0);
                throw new SecurityException("تم استخدام كود التجربة هذا مسبقاً على جهازك ولا يمكن إعادة استخدامه أبداً!");
            }
            if (burnId.equals(actCid) && actEnd > 0L) {
                if (nowUtc > actEnd) {
                    String newBurned = burned.isEmpty() ? burnId : (burned + "," + burnId);
                    String newSig = signVaultState(ctx, maxUtc, newBurned, "", 0L, trStart, trOpens);
                    clkPrefs.edit().putString("v_burned", newBurned).putString("v_act_cid", "").putLong("v_act_end", 0L).putString("v_sig", newSig).apply();
                    String mSigB = toHex(hmacSha256(deriveVaultStateKey(ctx), ("M|" + maxUtc + "|" + newBurned).getBytes(StandardCharsets.UTF_8)));
                    ctx.getSharedPreferences("cx_ui_metrics", Context.MODE_PRIVATE).edit().putLong("m_u", maxUtc).putString("m_b", newBurned).putString("m_sig", mSigB).apply();
                    Arrays.fill(wrapKey, (byte) 0);
                    Arrays.fill(aesKey, (byte) 0);
                    throw new SecurityException("انتهت مدة كود التجربة وتم حرقه نهائياً على هذا الجهاز!");
                }
                long remDays = Math.max(0L, (actEnd - nowUtc) / 86400000L);
                clkPrefs.edit().putLong("rem_days", remDays).putString("exp_str", "TRIAL_" + durH + "H").apply();
            } else {
                // First time activation of this CX3U code on this device -> lock its end time & burn any previous active trial!
                String newBurned = burned;
                if (!actCid.isEmpty() && !("," + newBurned + ",").contains("," + actCid + ",")) {
                    newBurned = newBurned.isEmpty() ? actCid : (newBurned + "," + actCid);
                }
                long newEnd = nowUtc + (durH * 3600000L);
                String newSig = signVaultState(ctx, maxUtc, newBurned, burnId, newEnd, trStart, trOpens);
                clkPrefs.edit().putLong("v_max_utc", maxUtc).putString("v_burned", newBurned).putString("v_act_cid", burnId).putLong("v_act_end", newEnd).putString("v_sig", newSig).putLong("rem_days", Math.max(0L, durH / 24L)).apply();
                String mSigB = toHex(hmacSha256(deriveVaultStateKey(ctx), ("M|" + maxUtc + "|" + newBurned).getBytes(StandardCharsets.UTF_8)));
                    ctx.getSharedPreferences("cx_ui_metrics", Context.MODE_PRIVATE).edit().putLong("m_u", maxUtc).putString("m_b", newBurned).putString("m_sig", mSigB).apply();
            }
        }

        // Read encrypted obfuscated payload: [16-byte IV || ciphertext || 32-byte HMAC-SHA256]
        InputStream is = ctx.getAssets().open("m_5f86e3.bin");
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
        is.close();
        byte[] encAll = bos.toByteArray();
        if (encAll.length < 64) throw new SecurityException("ملف التطبيق المشفر تالف.");

        int macOffset = encAll.length - 32;
        byte[] ivAndCipher = Arrays.copyOfRange(encAll, 0, macOffset);
        byte[] fileMac = Arrays.copyOfRange(encAll, macOffset, encAll.length);
        if (!MessageDigest.isEqual(hmacSha256(aesKey, ivAndCipher), fileMac)) {
            throw new SecurityException("فشل التحقق من سلامة ملف التطبيق المشفر!");
        }

        byte[] iv = Arrays.copyOfRange(ivAndCipher, 0, 16);
        byte[] cipherBytes = Arrays.copyOfRange(ivAndCipher, 16, ivAndCipher.length);

        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new IvParameterSpec(iv));
            return cipher.doFinal(cipherBytes);
        } finally {
            Arrays.fill(wrapKey, (byte) 0);
            Arrays.fill(aesKey, (byte) 0);
        }
    }
}
