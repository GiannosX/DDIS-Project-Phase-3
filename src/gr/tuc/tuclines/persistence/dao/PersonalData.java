package gr.tuc.tuclines.persistence.dao;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts the personal data that the file DAOs write: names, emails, mobiles, identity cards,
 * plates and card numbers (NFR-08). The other fields of the files stay readable.
 * <p>
 * AES-GCM with a key that is made once and stays in {@code config/db.key}. The key must not be
 * given together with the files (it is in .gitignore). Without it they cannot be read.
 */
final class PersonalData {

    private static final File KEY_FILE = new File("config/db.key");
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private static byte[] key;

    private PersonalData() {
    }

    static String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            // The iv comes from the text itself (HMAC), so the same text gives the same result and
            // a file whose record did not change is not written again.
            byte[] iv = Arrays.copyOf(hmac(plain), IV_BYTES);
            byte[] secret = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] all = Arrays.copyOf(iv, IV_BYTES + secret.length);
            System.arraycopy(secret, 0, all, IV_BYTES, secret.length);
            return Base64.getEncoder().encodeToString(all);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt personal data", e);
        }
    }

    static String decrypt(String encrypted) {
        if (encrypted == null) {
            return null;
        }
        try {
            byte[] all = Base64.getDecoder().decode(encrypted);
            byte[] iv = Arrays.copyOf(all, IV_BYTES);
            byte[] plain = cipher(Cipher.DECRYPT_MODE, iv).doFinal(all, IV_BYTES, all.length - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("personal data of another key (config/db.key)", e);
        }
    }

    /** A name for the file of a person that does not show who it is. */
    static String fingerprint(String plain) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : Arrays.copyOf(hmac(plain), IV_BYTES)) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt personal data", e);
        }
    }

    private static byte[] hmac(String plain) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key(), "HmacSHA256"));
        return mac.doFinal(plain.getBytes(StandardCharsets.UTF_8));
    }

    private static Cipher cipher(int mode, byte[] iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(TAG_BITS, iv));
        return cipher;
    }

    private static synchronized byte[] key() {
        if (key == null) {
            try {
                if (!KEY_FILE.exists()) {
                    byte[] fresh = new byte[KEY_BYTES];
                    new SecureRandom().nextBytes(fresh);
                    Files.createDirectories(KEY_FILE.getParentFile().toPath());
                    Files.writeString(KEY_FILE.toPath(), Base64.getEncoder().encodeToString(fresh));
                }
                key = Base64.getDecoder().decode(Files.readString(KEY_FILE.toPath()).trim());
            } catch (IOException e) {
                throw new IllegalStateException("Could not read " + KEY_FILE, e);
            }
        }
        return key;
    }
}
