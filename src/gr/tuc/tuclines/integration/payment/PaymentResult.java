package gr.tuc.tuclines.integration.payment;

import java.util.Objects;

/**
 * Το αποτέλεσμα μιας χρέωσης ή ενός ελέγχου κατάστασης, στη γλώσσα του συστήματος και όχι του
 * κάθε παρόχου: ο adapter μεταφράζει το "succeeded" / 402 του PelagosPay και το
 * EGKRITHIKE / APORRIFTHIKE / ELIXE / EKKREMEI του ErmisGate σε {@link Status} και {@link Reason}.
 * Αμετάβλητο (immutable).
 */
public final class PaymentResult {

    /** Η κατάσταση της πληρωμής. */
    public enum Status {
        /** Τα χρήματα χρεώθηκαν. */
        APPROVED,
        /** Η πληρωμή απορρίφθηκε ή έληξε: δεν χρεώθηκε τίποτα. */
        DECLINED,
        /** IRIS: περιμένει τον πελάτη στην εφαρμογή της τράπεζάς του (§5.4). */
        PENDING
    }

    /** Ο λόγος μιας απόρριψης. Το μήνυμα προς τον πελάτη διαφέρει ανάλογα με αυτόν. */
    public enum Reason {
        NONE,
        INSUFFICIENT_FUNDS,
        EXPIRED_CARD,
        BANK_DECLINED,
        CUSTOMER_DECLINED,
        NO_RESPONSE,
        INVALID_DETAILS,
        OTHER
    }

    private final Status status;
    private final String reference;
    private final Reason reason;
    private final String providerMessage;

    private PaymentResult(Status status, String reference, Reason reason, String providerMessage) {
        this.status = Objects.requireNonNull(status, "status");
        this.reference = reference;
        this.reason = reason == null ? Reason.NONE : reason;
        this.providerMessage = providerMessage;
    }

    /** Εγκεκριμένη χρέωση με την αναφορά του παρόχου. */
    public static PaymentResult approved(String reference) {
        return new PaymentResult(Status.APPROVED, Objects.requireNonNull(reference, "reference"), Reason.NONE, null);
    }

    /** Πληρωμή σε εκκρεμότητα, με την αναφορά για τους ελέγχους κατάστασης. */
    public static PaymentResult pending(String reference) {
        return new PaymentResult(Status.PENDING, Objects.requireNonNull(reference, "reference"), Reason.NONE, null);
    }

    /** Απόρριψη. Η αναφορά μπορεί να είναι null (ο πάροχος δεν δημιούργησε συναλλαγή). */
    public static PaymentResult declined(String reference, Reason reason, String providerMessage) {
        return new PaymentResult(Status.DECLINED, reference, reason, providerMessage);
    }

    /** Το ίδιο αποτέλεσμα με άλλη αναφορά (π.χ. με το πρόθεμα του παρόχου). */
    PaymentResult withReference(String newReference) {
        return new PaymentResult(status, newReference, reason, providerMessage);
    }

    public Status getStatus() { return status; }
    public String getReference() { return reference; }
    public Reason getReason() { return reason; }
    /** Το κείμενο του παρόχου (για το log), ή null. */
    public String getProviderMessage() { return providerMessage; }

    /** true όταν η κατάσταση δεν θα αλλάξει πια (εγκρίθηκε ή απορρίφθηκε). */
    public boolean isFinal() {
        return status != Status.PENDING;
    }

    @Override
    public String toString() {
        return status + (reason == Reason.NONE ? "" : " " + reason) + (reference == null ? "" : " " + reference);
    }
}
