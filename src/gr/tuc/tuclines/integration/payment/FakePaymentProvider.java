package gr.tuc.tuclines.integration.payment;

import java.util.UUID;

import gr.tuc.tuclines.model.finance.PaymentMethod;

/** Προσομοιωμένος πάροχος: εγκρίνει κάθε έγκυρη μέθοδο. */
public class FakePaymentProvider implements PaymentProvider {

    // ---- Υλοποίηση PaymentProvider ----

    @Override
    public String charge(PaymentMethod method, double amount, String bookingCode) {
        return method.isValid() && amount > 0 ? "PAY-" + UUID.randomUUID() : null;
    }

    @Override
    public String refund(PaymentMethod method, double amount, String bookingCode) {
        return amount > 0 ? "REF-" + UUID.randomUUID() : null;
    }
}
