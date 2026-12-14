package gr.tuc.tuclines.model.finance;

import java.util.Objects;

/**
 * «entity» PaymentMethod — stored payment method (FR-CUST-02).
 * A real system does not keep the card number: it keeps a token of the provider.
 * Here {@code details} is a card number (CARD) or an IRIS mobile/account.
 */
public class PaymentMethod {

    private final PaymentType type;
    private final String details;

    public PaymentMethod(PaymentType type, String details) {
        this.type = Objects.requireNonNull(type, "type");
        this.details = details == null ? "" : details.replaceAll("[\\s-]", "");
    }

    public boolean isValid() {
        if (type == PaymentType.CARD) {
            return details.matches("\\d{13,19}") && luhn(details);
        }
        return !details.isBlank();
    }

    /** For display: only the last 4 digits. */
    public String masked() {
        if (type == PaymentType.CARD && details.length() >= 4) {
            return "**** " + details.substring(details.length() - 4);
        }
        return details;
    }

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

    public PaymentType getType() { return type; }
    public String getDetails() { return details; }

    @Override
    public String toString() {
        return type + " " + masked();
    }
}
