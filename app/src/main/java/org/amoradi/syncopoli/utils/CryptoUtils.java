package org.amoradi.syncopoli.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class CryptoUtils {
    private static final String PREF_NAME = "syncopoli_keystore_prefs";
    private static final String KEY_PRIVATE_KEY_DATA = "encrypted_private_key_data";

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "syncopoli_private_key_master";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    private static SecretKey getOrCreateKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }

    private static String encryptBytes(byte[] plainBytes) throws GeneralSecurityException, IOException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());

        byte[] iv = cipher.getIV();
        byte[] cipherText = cipher.doFinal(plainBytes);

        ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherText.length);
        buffer.put(iv);
        buffer.put(cipherText);
        return Base64.encodeToString(buffer.array(), Base64.NO_WRAP);
    }

    private static byte[] decryptBytes(String encoded) throws GeneralSecurityException, IOException {
        byte[] combined = Base64.decode(encoded, Base64.NO_WRAP);
        if (combined.length <= IV_LENGTH_BYTES) {
            throw new GeneralSecurityException("Dato cifrato non valido");
        }

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        GCMParameterSpec spec = new GCMParameterSpec(
                TAG_LENGTH_BITS, combined, 0, IV_LENGTH_BYTES);
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), spec);

        return cipher.doFinal(combined, IV_LENGTH_BYTES, combined.length - IV_LENGTH_BYTES);
    }

    public static void saveEncryptedPrivateKey(Context context, InputStream inputStream) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[4096];
        int nRead;
        while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, nRead);
        }
        byte[] keyBytes = buffer.toByteArray();
        try {
            if (keyBytes.length == 0) {
                throw new IllegalArgumentException("La chiave privata è vuota");
            }
            String encrypted = encryptBytes(keyBytes);
            getPreferences(context).edit().putString(KEY_PRIVATE_KEY_DATA, encrypted).apply();
        } finally {
            Arrays.fill(keyBytes, (byte) 0);
            Arrays.fill(data, (byte) 0);
        }
    }

    public static File getDecryptedPrivateKeyFile(Context context) throws Exception {
        String encrypted = getPreferences(context).getString(KEY_PRIVATE_KEY_DATA, null);
        if (encrypted == null || encrypted.isEmpty()) {
            return null;
        }

        byte[] keyBytes = decryptBytes(encrypted);
        if (keyBytes.length == 0) {
            return null;
        }

        File tempDecryptedFile = File.createTempFile("key_dec_", ".pem", context.getCacheDir());
        tempDecryptedFile.setReadable(false, false);
        tempDecryptedFile.setWritable(false, false);
        tempDecryptedFile.setReadable(true, true);
        tempDecryptedFile.setWritable(true, true);

        try (FileOutputStream fos = new FileOutputStream(tempDecryptedFile)) {
            fos.write(keyBytes);
        } finally {
            Arrays.fill(keyBytes, (byte) 0);
        }

        return tempDecryptedFile;
    }

    public static boolean hasPrivateKey(Context context) {
        try {
            String encrypted = getPreferences(context).getString(KEY_PRIVATE_KEY_DATA, null);
            return encrypted != null && !encrypted.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }
}
