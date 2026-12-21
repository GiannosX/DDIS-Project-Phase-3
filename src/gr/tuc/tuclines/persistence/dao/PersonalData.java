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
 * Κρυπτογραφεί τα προσωπικά δεδομένα που γράφουν τα file DAOs: ονόματα, emails, κινητά τηλέφωνα,
 * ταυτότητες, πινακίδες και αριθμούς καρτών (NFR-08). Τα υπόλοιπα πεδία των αρχείων παραμένουν αναγνώσιμα.
 * <p>
 * Χρησιμοποιεί AES-GCM με ένα κλειδί που δημιουργείται μία φορά και παραμένει στο {@code config/db.key}.
 * Το κλειδί δεν πρέπει να διανέμεται μαζί με τα αρχεία (βρίσκεται στο .gitignore). Χωρίς αυτό δεν μπορούν να διαβαστούν.
 */
final class PersonalData {

    // Διαδρομή αρχείου κλειδιού και παράμετροι κρυπτογράφησης AES-GCM
    private static final File KEY_FILE = new File("config/db.key");
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    /** Προσωρινή μνήμη (cache) του συμμετρικού κλειδιού. */
    private static byte[] key;

    /** Βοηθητική κλάση — δεν επιτρέπεται η δημιουργία αντικειμένων. */
    private PersonalData() {
    }

    /** Κρυπτογραφεί μια συμβολοσειρά προσωπικών δεδομένων με AES-GCM. */
    static String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            // Το IV προέρχεται από το ίδιο το κείμενο (HMAC), ώστε το ίδιο κείμενο να δίνει το ίδιο αποτέλεσμα
            // και να μην ξαναγράφεται ένα αρχείο του οποίου η εγγραφή δεν άλλαξε.
            byte[] iv = Arrays.copyOf(hmac(plain), IV_BYTES);
            byte[] secret = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] all = Arrays.copyOf(iv, IV_BYTES + secret.length);
            System.arraycopy(secret, 0, all, IV_BYTES, secret.length);
            return Base64.getEncoder().encodeToString(all);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt personal data", e);
        }
    }

    /** Αποκρυπτογραφεί μια κρυπτογραφημένη συμβολοσειρά προσωπικών δεδομένων. */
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

    /** Δημιουργεί ένα ανώνυμο όνομα αρχείου (fingerprint) για ένα άτομο, χωρίς να αποκαλύπτεται η ταυτότητά του. */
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

    /** Υπολογίζει το HMAC-SHA256 του κειμένου για ντετερμινιστικό IV και fingerprint. */
    private static byte[] hmac(String plain) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key(), "HmacSHA256"));
        return mac.doFinal(plain.getBytes(StandardCharsets.UTF_8));
    }

    /** Αρχικοποιεί το AES/GCM/NoPadding cipher για κρυπτογράφηση ή αποκρυπτογράφηση. */
    private static Cipher cipher(int mode, byte[] iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(TAG_BITS, iv));
        return cipher;
    }

    /** Φορτώνει το συμμετρικό κλειδί από το {@code config/db.key} ή το δημιουργεί αν δεν υπάρχει. */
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
