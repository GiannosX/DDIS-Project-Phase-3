package gr.tuc.tuclines.model.finance;

import java.util.Objects;

/**
 * «entity» PaymentMethod — αποθηκευμένος τρόπος πληρωμής (FR-CUST-02).
 * Ένα πραγματικό σύστημα δεν διατηρεί τον αριθμό κάρτας: διατηρεί ένα token του παρόχου.
 * Εδώ το {@code details} είναι αριθμός κάρτας (CARD) ή κινητό/λογαριασμός IRIS.
 */
public class PaymentMethod {

    private final PaymentType type;
    private final String details;

    /** Constructor τρόπου πληρωμής με κανονικοποίηση των στοιχείων. */
    public PaymentMethod(PaymentType type, String details) {
        this.type = Objects.requireNonNull(type, "type");
        this.details = details == null ? "" : details.replaceAll("[\\s-]", "");
    }

    /** Ελέγχει την εγκυρότητα του τρόπου πληρωμής (αλγόριθμος Luhn για κάρτα, μη κενό για IRIS). */
    public boolean isValid() {
        if (type == PaymentType.CARD) {
            return details.matches("\\d{13,19}") && luhn(details);
        }
        return !details.isBlank();
    }

    /** Για εμφάνιση: μόνο τα 4 τελευταία ψηφία. */
    public String masked() {
        if (type == PaymentType.CARD && details.length() >= 4) {
            return "**** " + details.substring(details.length() - 4);
        }
        return details;
    }

    /** Έλεγχος ψηφίου ελέγχου με τον αλγόριθμο Luhn. */
    private static boolean luhn(String digits) {
        int sum = 0;
        boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }

    // Getters
    public PaymentType getType() { return type; }
    public String getDetails() { return details; }

    @Override
    public String toString() {
        return type + " " + masked();
    }
}
