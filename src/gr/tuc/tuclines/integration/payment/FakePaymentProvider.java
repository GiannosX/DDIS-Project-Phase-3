package gr.tuc.tuclines.integration.payment;

import java.util.UUID;

import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;

/** Προσομοιωμένος πάροχος για τα tests: εγκρίνει αμέσως κάθε έγκυρη μέθοδο, χωρίς server. */
public class FakePaymentProvider implements PaymentProvider {

    // ---- Υλοποίηση PaymentProvider ----

    @Override
    public boolean supports(PaymentType type) {
        return true;
    }

    @Override
    public PaymentResult charge(PaymentMethod method, String cvv, double amount, String bookingCode, String paymentKey) {
        if (!method.isValid() || amount <= 0) {
            return PaymentResult.declined(null, PaymentResult.Reason.INVALID_DETAILS, "invalid method or amount");
        }
        return PaymentResult.approved("PAY-" + UUID.randomUUID());
    }

    @Override
    public PaymentResult check(String reference) {
        return PaymentResult.approved(reference);
    }

    @Override
    public String refund(String reference, double amount, String refundKey, String reason) {
        return "REF-" + UUID.randomUUID();
    }
}
