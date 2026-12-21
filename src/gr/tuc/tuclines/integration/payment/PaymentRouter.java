package gr.tuc.tuclines.integration.payment;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import gr.tuc.tuclines.integration.GatewayException;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;

/**
 * Ο {@link PaymentProvider} που βλέπει ο PaymentController: κάθε χρέωση πηγαίνει στον πάροχο του
 * τρόπου πληρωμής της (π.χ. κάρτα → PelagosPay, IRIS → ErmisGate), και κάθε έλεγχος ή επιστροφή
 * στον πάροχο που έκανε την αρχική χρέωση. Γι' αυτό η αναφορά που επιστρέφει έχει το όνομα του
 * παρόχου μπροστά ("PELAGOS:ch_9a1b…", "ERMIS:EG2348…") και αποθηκεύεται έτσι στο καθολικό.
 * <p>
 * Νέος πάροχος = νέος adapter και μία κλήση {@link #route} στην εκκίνηση (NFR-11).
 */
public class PaymentRouter implements PaymentProvider {

    private static final char SEPARATOR = ':';

    private final Map<PaymentType, String> routes = new EnumMap<>(PaymentType.class);
    private final Map<String, PaymentProvider> providers = new LinkedHashMap<>();

    /** Οι πληρωμές αυτού του τρόπου γίνονται στον πάροχο με αυτό το όνομα. */
    public PaymentRouter route(PaymentType type, String name, PaymentProvider provider) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(provider, "provider");
        if (name == null || name.isBlank() || name.indexOf(SEPARATOR) >= 0) {
            throw new IllegalArgumentException("Invalid provider name: " + name);
        }
        if (!provider.supports(type)) {
            throw new IllegalArgumentException(name + " does not support " + type);
        }
        PaymentProvider previous = providers.putIfAbsent(name, provider);
        if (previous != null && previous != provider) {
            throw new IllegalArgumentException("Another provider is named " + name);
        }
        routes.put(type, name);
        return this;
    }

    @Override
    public boolean supports(PaymentType type) {
        return routes.containsKey(type);
    }

    @Override
    public PaymentResult charge(PaymentMethod method, String cvv, double amount, String bookingCode, String paymentKey)
            throws GatewayException {
        String name = routes.get(method.getType());
        if (name == null) {
            throw new IllegalArgumentException("No payment provider for " + method.getType());
        }
        PaymentResult result = providers.get(name).charge(method, cvv, amount, bookingCode, paymentKey);
        return result.getReference() == null ? result : result.withReference(name + SEPARATOR + result.getReference());
    }

    @Override
    public PaymentResult check(String reference) throws GatewayException {
        int at = split(reference);
        PaymentResult result = providerOf(reference, at).check(reference.substring(at + 1));
        return result.withReference(reference);
    }

    @Override
    public String refund(String reference, double amount, String refundKey, String reason) throws GatewayException {
        int at = split(reference);
        String name = reference.substring(0, at);
        return name + SEPARATOR + providerOf(reference, at).refund(reference.substring(at + 1), amount, refundKey, reason);
    }

    private static int split(String reference) {
        int at = reference == null ? -1 : reference.indexOf(SEPARATOR);
        if (at <= 0) {
            throw new IllegalStateException("The payment " + reference + " was not made through a known provider");
        }
        return at;
    }

    private PaymentProvider providerOf(String reference, int at) {
        PaymentProvider provider = providers.get(reference.substring(0, at));
        if (provider == null) {
            throw new IllegalStateException("The payment " + reference + " was not made through a known provider");
        }
        return provider;
    }
}
