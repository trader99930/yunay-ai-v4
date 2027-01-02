package com.jarvis.assistant.voice;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * AndroidKeyStore AES-256-GCM encrypted SharedPreferences helper for API keys & tokens
 * (Gemini, YouTube, GitHub) without external library bloat.
 */
public final class SecurePrefsHelper {
    private static final String TAG = "SecurePrefsHelper";
    private static final String KEY_ALIAS = "yunay_master_aes_key";
    private static final String SECURE_PREFS = "yunay_secure_prefs";
    private static final String ENC_PREFIX = "ENCv1:";

    private SecurePrefsHelper() {}

    public static String encryptString(String plain) {
        if (plain == null || plain.trim().isEmpty()) return "";
        String trimmed = plain.trim();
        if (trimmed.startsWith(ENC_PREFIX)) return trimmed;
        try {
            SecretKey sk = getOrCreateKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, sk);
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(trimmed.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            return ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP);
        } catch (Throwable t) {
            Log.e(TAG, "encryptString failed", t);
            return trimmed;
        }
    }

    public static String decryptString(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        if (!raw.startsWith(ENC_PREFIX)) return raw;
        try {
            byte[] combined = Base64.decode(raw.substring(ENC_PREFIX.length()), Base64.DEFAULT);
            if (combined.length > 12) {
                SecretKey sk = getOrCreateKey();
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, sk, new GCMParameterSpec(128, combined, 0, 12));
                byte[] pt = cipher.doFinal(combined, 12, combined.length - 12);
                return new String(pt, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            Log.e(TAG, "decryptString failed", t);
        }
        return "";
    }

    public static void putSecret(Context ctx, String key, String value) {
        if (ctx == null || key == null) return;
        SharedPreferences sp = ctx.getSharedPreferences(SECURE_PREFS, Context.MODE_PRIVATE);
        if (value == null || value.isEmpty()) {
            sp.edit().remove(key).apply();
            return;
        }
        try {
            SecretKey sk = getOrCreateKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, sk);
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            sp.edit().putString(key, ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)).apply();
        } catch (Throwable t) {
            Log.e(TAG, "putSecret failed", t);
        }
    }

    public static String getSecret(Context ctx, String key, String legacyPrefsName, String legacyKey) {
        if (ctx == null || key == null) return "";
        SharedPreferences sp = ctx.getSharedPreferences(SECURE_PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(key, "");
        if (raw != null && raw.startsWith(ENC_PREFIX)) {
            try {
                byte[] combined = Base64.decode(raw.substring(ENC_PREFIX.length()), Base64.DEFAULT);
                if (combined.length > 12) {
                    SecretKey sk = getOrCreateKey();
                    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    cipher.init(Cipher.DECRYPT_MODE, sk, new GCMParameterSpec(128, combined, 0, 12));
                    byte[] pt = cipher.doFinal(combined, 12, combined.length - 12);
                    return new String(pt, StandardCharsets.UTF_8);
                }
            } catch (Throwable t) {
                Log.e(TAG, "getSecret decrypt failed", t);
            }
        }
        // Migrate legacy plaintext preference if present
        if (legacyPrefsName != null && legacyKey != null) {
            SharedPreferences legacy = ctx.getSharedPreferences(legacyPrefsName, Context.MODE_PRIVATE);
            String legVal = legacy.getString(legacyKey, "");
            if (legVal != null && !legVal.trim().isEmpty()) {
                putSecret(ctx, key, legVal.trim());
                legacy.edit().remove(legacyKey).apply();
                return legVal.trim();
            }
        }
        return "";
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }
        if (Build.VERSION.SDK_INT >= 23) {
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
            )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            return kg.generateKey();
        }
        throw new IllegalStateException("AndroidKeyStore AES requires API 23+");
    }
}
