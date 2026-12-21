package gr.tuc.tuclines.integration.payment;

import gr.tuc.tuclines.integration.GatewayException;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;

/**
 * Πάροχος πληρωμών (Κάρτα / IRIS): η διεπαφή του συστήματος, όχι του κάθε παρόχου (οδηγός §5).
 * Νέος πάροχος ή νέος τρόπος πληρωμής = νέα υλοποίηση, χωρίς αλλαγές στο υπόλοιπο σύστημα (NFR-11).
 * <p>
 * Υλοποιήσεις: {@link PelagosPayAdapter} (JSON, κάρτες), {@link ErmisGateAdapter} (XML, κάρτες και IRIS),
 * {@link PaymentRouter} (διαλέγει πάροχο ανά τρόπο πληρωμής) και {@link FakePaymentProvider} (tests).
 */
public interface PaymentProvider {

    /** Αν ο πάροχος εξυπηρετεί αυτόν τον τρόπο πληρωμής. */
    boolean supports(PaymentType type);

    /**
     * Χρεώνει το ποσό. Κάρτα: {@code APPROVED} ή {@code DECLINED} αμέσως. IRIS: {@code PENDING}, και το
     * αποτέλεσμα έρχεται από τους ελέγχους του {@link #check}.
     *
     * @param method      ο τρόπος πληρωμής
     * @param cvv         το CVV της κάρτας (δεν αποθηκεύεται)· null για IRIS
     * @param amount      το ποσό σε ευρώ
     * @param bookingCode ο κωδικός της κράτησης, για την περιγραφή της συναλλαγής
     * @param paymentKey  μοναδικό κλειδί της προσπάθειας· η ίδια τιμή σε επανάληψη δεν χρεώνει δεύτερη φορά
     * @throws GatewayException όταν το αποτέλεσμα είναι άγνωστο: ο πάροχος δεν απάντησε και η χρέωση δεν βρέθηκε
     */
    PaymentResult charge(PaymentMethod method, String cvv, double amount, String bookingCode, String paymentKey)
            throws GatewayException;

    /**
     * Ένας έλεγχος της κατάστασης μιας πληρωμής (polling για IRIS).
     *
     * @throws GatewayException άγνωστη κατάσταση: ξανά στον επόμενο έλεγχο (δεν σημαίνει απόρριψη)
     */
    PaymentResult check(String reference) throws GatewayException;

    /**
     * Επιστρέφει χρήματα στο μέσο της αρχικής πληρωμής (κάρτα ή λογαριασμό IRIS).
     *
     * @param reference η αναφορά της αρχικής χρέωσης
     * @param refundKey μοναδικό κλειδί της επιστροφής· η ίδια τιμή σε επανάληψη δεν επιστρέφει δεύτερη φορά
     * @return η αναφορά της επιστροφής στον πάροχο
     */
    String refund(String reference, double amount, String refundKey, String reason) throws GatewayException;
}
