package gr.tuc.tuclines.model.users;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

/**
 * «entity» User (abstract) — κοινά στοιχεία των Customer, Administrator και PortEmployee.
 * Ο κωδικός πρόσβασης δεν αποθηκεύεται ποτέ σε απλό κείμενο: διατηρείται salted hash (NFR-08).
 */
public abstract class User {

    private static final SecureRandom RANDOM = new SecureRandom();

    private String fullName;
    private String email;
    /** Το πεδίο password του διαγράμματος: αποθηκεύεται στη μορφή "salt:hash". */
    private String password;

    /** Δημιουργεί χρήστη επικυρώνοντας ονοματεπώνυμο, email και κωδικό πρόσβασης. */
    protected User(String fullName, String email, String plainPassword) {
        setFullName(fullName);
        setEmail(email);
        changePassword(plainPassword);
    }

    /** Επαληθεύει αν ο δοθείς κωδικός σε απλό κείμενο αντιστοιχεί στο αποθηκευμένο salted hash. */
    public boolean checkPassword(String plainPassword) {
        if (plainPassword == null) {
            return false;
        }
        String[] parts = password.split(":", 2);
        byte[] expected = Base64.getDecoder().decode(parts[1]);
        byte[] actual = hash(Base64.getDecoder().decode(parts[0]), plainPassword);
        return MessageDigest.isEqual(expected, actual);
    }

    /** Επικυρώνει (τουλάχιστον 8 χαρακτήρες) και αποθηκεύει νέο salted SHA-256 hash κωδικού. */
    public final void changePassword(String plainPassword) {
        if (plainPassword == null || plainPassword.length() < 8) {
            throw new IllegalArgumentException("The password must have at least 8 characters");
        }
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        Base64.Encoder b64 = Base64.getEncoder();
        this.password = b64.encodeToString(salt) + ":" + b64.encodeToString(hash(salt, plainPassword));
    }

    private static byte[] hash(byte[] salt, String plainPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            return md.digest(plainPassword.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /** [Lab 7 — DAO] Χρησιμοποιείται μόνο από το FsCustomerDao: επιστρέφει το salted hash, ποτέ τον κωδικό (NFR-08). */
    public String getPasswordHash() { return password; }

    /** [Lab 7 — DAO] Χρησιμοποιείται μόνο από το FsCustomerDao: επαναφέρει το hash όπως αποθηκεύτηκε. */
    public void restorePasswordHash(String passwordHash) {
        this.password = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    // Getters και setters
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }

    public final void setFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("A full name is required");
        }
        this.fullName = fullName;
    }

    public final void setEmail(String email) {
        Objects.requireNonNull(email, "email");
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Invalid email: " + email);
        }
        this.email = email.toLowerCase();
    }

    @Override
    public String toString() {
        return fullName + " <" + email + ">";
    }
}
