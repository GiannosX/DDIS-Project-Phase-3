package gr.tuc.tuclines.integration.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import gr.tuc.plh302.mock.SimpleJson;
import gr.tuc.tuclines.integration.GatewayException;
import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.payment.PaymentResult.Reason;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;

/**
 * [Lab 5 — Adapter] Προσαρμόζει το PelagosPay (JSON, ποσά σε λεπτά, οδηγός §5.2) στη διεπαφή
 * {@link PaymentProvider}. Εξυπηρετεί μόνο κάρτες.
 * <ul>
 *   <li>Κάθε χρέωση και επιστροφή στέλνει Idempotency-Key: οι επαναλήψεις του NetDataManager
 *       (503, timeout, κομμένη απάντηση) παίρνουν την αρχική απάντηση, χωρίς δεύτερη χρέωση.</li>
 *   <li>Αν παρ' όλα αυτά το αποτέλεσμα μείνει άγνωστο, η χρέωση αναζητείται με την αναφορά μας
 *       ({@code pelagosFindCharges}) πριν ο πελάτης ενημερωθεί (§5.1).</li>
 *   <li>Το HTTP 402 είναι απόρριψη της κάρτας, όχι σφάλμα: δεν ξαναδοκιμάζεται.</li>
 * </ul>
 */
public class PelagosPayAdapter implements PaymentProvider {

    private final NetDataManager gateway;

    /** Δημιουργεί τον adapter πάνω στο κοινό σημείο σύνδεσης με τον server. */
    public PelagosPayAdapter(NetDataManager gateway) {
        this.gateway = Objects.requireNonNull(gateway, "gateway");
    }

    @Override
    public boolean supports(PaymentType type) {
        return type == PaymentType.CARD;
    }

    // ---------------- Χρέωση ----------------

    @Override
    public PaymentResult charge(PaymentMethod method, String cvv, double amount, String bookingCode, String paymentKey)
            throws GatewayException {
        if (method.getType() != PaymentType.CARD) {
            throw new IllegalArgumentException("PelagosPay accepts only cards");
        }
        if (method.getExpiry() == null) {
            throw new IllegalArgumentException("The card has no expiry date");
        }
        long cents = toCents(amount);
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("number", method.getDetails());
        card.put("exp_month", method.getExpiry().getMonthValue());
        card.put("exp_year", method.getExpiry().getYear());
        card.put("cvc", cvv == null ? "" : cvv);
        card.put("holder_name", method.getHolder());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", cents);
        body.put("currency", "eur");
        body.put("card", card);
        // Η αναφορά είναι το κλειδί της προσπάθειας: με αυτό βρίσκεται η χρέωση μετά από timeout.
        body.put("reference", paymentKey);
        body.put("description", "Κράτηση " + bookingCode);

        try {
            return toResult(gateway.pelagosCreateCharge(SimpleJson.write(body), paymentKey, PelagosPayAdapter::readCharge));
        } catch (GatewayException e) {
            if (e.getStatus() == 402) {
                return declined(e.getBody()); // η κάρτα απορρίφθηκε: ενημερώνουμε τον πελάτη, δεν ξαναδοκιμάζουμε
            }
            PaymentResult invalidCard = invalidCard(e);
            if (invalidCard != null) {
                return invalidCard;
            }
            if (!e.isTransient()) {
                throw e;
            }
            // Δεν ξέρουμε αν η χρέωση έγινε: την αναζητούμε με την αναφορά μας, αντί για νέα χρέωση.
            PaymentResult found = findCharge(paymentKey, cents);
            if (found != null) {
                return found;
            }
            throw e;
        }
    }

    @Override
    public PaymentResult check(String reference) throws GatewayException {
        return toResult(gateway.pelagosGetCharge(reference, PelagosPayAdapter::readCharge));
    }

    /** Η χρέωση της προσπάθειας, αν δημιουργήθηκε. null αν δεν βρέθηκε ή αν η αναζήτηση απέτυχε. */
    private PaymentResult findCharge(String paymentKey, long cents) {
        List<?> charges;
        try {
            charges = gateway.pelagosFindCharges(paymentKey, PelagosPayAdapter::readChargeList);
        } catch (GatewayException e) {
            System.err.println("[PelagosPay] Charge " + paymentKey + " not found: " + e.getMessage());
            return null;
        }
        PaymentResult failed = null;
        for (Object item : charges) {
            Map<?, ?> charge = (Map<?, ?>) item;
            if (!paymentKey.equals(charge.get("reference")) || ((Number) charge.get("amount")).longValue() != cents) {
                continue;
            }
            PaymentResult result = toResult(charge);
            if (result.getStatus() == PaymentResult.Status.APPROVED) {
                return result;
            }
            failed = result;
        }
        return failed;
    }

    // ---------------- Επιστροφή χρημάτων ----------------

    @Override
    public String refund(String reference, double amount, String refundKey, String reason) throws GatewayException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("charge", reference);
        body.put("amount", toCents(amount));
        body.put("reason", reason);
        Map<String, Object> refund = gateway.pelagosCreateRefund(SimpleJson.write(body), refundKey, PelagosPayAdapter::readRefund);
        String id = (String) refund.get("id");
        if (!"succeeded".equals(refund.get("status"))) {
            throw new GatewayException("PelagosPay refund " + id + " is " + refund.get("status"), 200, false, null);
        }
        return id;
    }

    // ---------------- Ανάγνωση και έλεγχος των απαντήσεων ----------------

    /** Μία χρέωση. Κομμένο ή ελλιπές σώμα: IllegalArgumentException, οπότε η κλήση ξαναγίνεται. */
    private static Map<String, Object> readCharge(String body) {
        Map<String, Object> charge = SimpleJson.parseObject(body);
        requireText(charge, "id");
        requireText(charge, "status");
        if (!(charge.get("amount") instanceof Long)) {
            throw new IllegalArgumentException("Charge without amount");
        }
        return charge;
    }

    private static List<?> readChargeList(String body) {
        Object data = SimpleJson.parseObject(body).get("data");
        if (!(data instanceof List<?>)) {
            throw new IllegalArgumentException("Charge list without data");
        }
        for (Object item : (List<?>) data) {
            if (!(item instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("Invalid charge in the list");
            }
            readCharge(SimpleJson.write(item));
        }
        return (List<?>) data;
    }

    private static Map<String, Object> readRefund(String body) {
        Map<String, Object> refund = SimpleJson.parseObject(body);
        requireText(refund, "id");
        requireText(refund, "status");
        return refund;
    }

    private static void requireText(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof String) || ((String) value).isBlank()) {
            throw new IllegalArgumentException("Missing field: " + key);
        }
    }

    /** "succeeded" → APPROVED, "failed" → DECLINED με τον λόγο του failure_code. */
    private static PaymentResult toResult(Map<?, ?> charge) {
        String id = (String) charge.get("id");
        String status = (String) charge.get("status");
        if ("succeeded".equals(status)) {
            return PaymentResult.approved(id);
        }
        if ("pending".equals(status)) {
            return PaymentResult.pending(id);
        }
        return PaymentResult.declined(id, reasonOf(charge.get("failure_code")),
                String.valueOf(charge.get("failure_message")));
    }

    /** Απόρριψη (HTTP 402), με σώμα {"error": {"type": "card_error", "code", "message", "charge"}}. */
    private static PaymentResult declined(String body) {
        try {
            Map<?, ?> error = (Map<?, ?>) SimpleJson.parseObject(body).get("error");
            Object charge = error.get("charge");
            return PaymentResult.declined(charge instanceof String ? (String) charge : null,
                    reasonOf(error.get("code")), String.valueOf(error.get("message")));
        } catch (RuntimeException e) {
            return PaymentResult.declined(null, Reason.BANK_DECLINED, "HTTP 402");
        }
    }

    /** HTTP 400 με λάθος στοιχεία κάρτας (invalid_number, invalid_expiry, invalid_cvc). Αλλιώς null. */
    private static PaymentResult invalidCard(GatewayException e) {
        if (e.getStatus() != 400 || e.getBody() == null) {
            return null;
        }
        try {
            Map<?, ?> error = (Map<?, ?>) SimpleJson.parseObject(e.getBody()).get("error");
            if ("card_error".equals(error.get("type")) || reasonOf(error.get("code")) == Reason.INVALID_DETAILS) {
                return PaymentResult.declined(null, Reason.INVALID_DETAILS, String.valueOf(error.get("message")));
            }
        } catch (RuntimeException ignored) {
            // όχι σφάλμα κάρτας: το χειρίζεται ο καλών
        }
        return null;
    }

    private static Reason reasonOf(Object code) {
        if (code == null) {
            return Reason.OTHER;
        }
        switch (code.toString()) {
            case "insufficient_funds":
                return Reason.INSUFFICIENT_FUNDS;
            case "expired_card":
                return Reason.EXPIRED_CARD;
            case "card_declined":
                return Reason.BANK_DECLINED;
            case "invalid_number":
            case "invalid_expiry":
            case "invalid_cvc":
                return Reason.INVALID_DETAILS;
            default:
                return Reason.OTHER;
        }
    }

    /** Ευρώ σε ακέραια λεπτά (125,50 € → 12550). */
    static long toCents(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }
}
