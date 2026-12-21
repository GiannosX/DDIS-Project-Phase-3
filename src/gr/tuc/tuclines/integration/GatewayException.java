package gr.tuc.tuclines.integration;

/**
 * Αποτυχία μιας εξωτερικής υπηρεσίας (Agency Service, καιρός, πάροχοι πληρωμών, παλιό πρόγραμμα),
 * μετά από όλες τις προσπάθειες ή σε μη επαναλήψιμο σφάλμα (4xx).
 * <p>
 * Είναι ξεχωριστή κλάση και όχι μέρος του {@link NetDataManager}: οι διεπαφές WeatherService,
 * AgencyService και PaymentProvider τη δηλώνουν χωρίς να εξαρτώνται από το σημείο σύνδεσης
 * με τον server ή από τη βιβλιοθήκη του μαθήματος.
 */
public class GatewayException extends Exception {

    private static final long serialVersionUID = 1L;

    /** Κωδικός HTTP, -1 όταν δεν υπήρξε απάντηση, 200 όταν η απάντηση ήταν άκυρη. */
    private final int status;
    private final boolean isTransient;
    /** Το σώμα της απάντησης του server (π.χ. {"detail": "..."} ή {"error": {...}}), ή null. */
    private final String body;

    /** Δημιουργεί εξαίρεση με μήνυμα, HTTP status, ένδειξη transient και αιτία, χωρίς σώμα απάντησης. */
    public GatewayException(String message, int status, boolean isTransient, Throwable cause) {
        this(message, status, isTransient, null, cause);
    }

    /** Δημιουργεί εξαίρεση με μήνυμα, HTTP status, ένδειξη transient, σώμα απάντησης και αιτία. */
    public GatewayException(String message, int status, boolean isTransient, String body, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.isTransient = isTransient;
        this.body = body;
    }

    public int getStatus() { return status; }

    /** true: δοκιμάστε ξανά σε επόμενο βήμα. false: λάθος στο δικό μας αίτημα. */
    public boolean isTransient() { return isTransient; }

    /** Το σώμα της απάντησης του server, ή null. */
    public String getBody() { return body; }
}
