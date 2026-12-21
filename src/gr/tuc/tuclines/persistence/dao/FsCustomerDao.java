package gr.tuc.tuclines.persistence.dao;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.users.Customer;

/**
 * [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: ένας πελάτης, οι αποθηκευμένες
 * μέθοδοι πληρωμής του και το ιστορικό μηνυμάτων. Τα προσωπικά δεδομένα (PII) κρυπτογραφούνται,
 * ο κωδικός πρόσβασης είναι ήδη salted hash (NFR-08) και το όνομα αρχείου δεν αποκαλύπτει το email.
 */
public class FsCustomerDao extends FsDao<Customer> implements CustomerDAO {

    /** DAO δρομολογίων για τη σύνδεση των ειδοποιήσεων κατά τη φόρτωση. */
    private final SailingDAO sailingDAO;

    /** Δημιουργεί το DAO πελατών με τον φάκελο αποθήκευσης και το {@link SailingDAO}. */
    public FsCustomerDao(FsFolder<Customer> folder, SailingDAO sailingDAO) {
        super(folder);
        this.sailingDAO = sailingDAO;
    }

    @Override
    public List<Customer> loadCustomers() {
        return loadAll();
    }

    @Override
    public Customer loadCustomer(String email) {
        return load(email.toLowerCase());   // Η κλάση Customer διατηρεί το email σε πεζούς χαρακτήρες
    }

    @Override
    public boolean storeCustomer(Customer customer) {
        return store(customer);
    }

    @Override
    public boolean deleteCustomer(String email) {
        return delete(email.toLowerCase());
    }

    @Override
    protected String entity() {
        return "Customer";
    }

    @Override
    protected String keyOf(Customer customer) {
        return customer.getEmail();
    }

    @Override
    protected String fileName(String email) {
        return PersonalData.fingerprint(email) + ".json";
    }

    @Override
    protected Map<String, Object> marshal(Customer c) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", PersonalData.fingerprint(c.getEmail()));
        f.put("fullName", PersonalData.encrypt(c.getFullName()));
        f.put("email", PersonalData.encrypt(c.getEmail()));
        f.put("mobile", PersonalData.encrypt(c.getMobile()));
        f.put("passwordHash", c.getPasswordHash());
        f.put("notificationChannel", c.getNotificationChannel().name());
        List<Object> methods = new ArrayList<Object>();
        for (PaymentMethod m : c.getPaymentMethods()) {
            Map<String, Object> method = new LinkedHashMap<String, Object>();
            method.put("type", m.getType().name());
            method.put("details", PersonalData.encrypt(m.getDetails()));
            method.put("holder", PersonalData.encrypt(m.getHolder()));
            method.put("expiry", m.getExpiry() == null ? null : m.getExpiry().toString());
            methods.add(method);
        }
        f.put("paymentMethods", methods);
        f.put("notifications", FsHistory.marshalNotifications(c.getNotifications()));
        return f;
    }

    @Override
    protected Customer unMarshal(Map<String, Object> f) {
        String hash = text(f, "passwordHash");
        // Ο constructor ζητά κωδικό πρόσβασης· το πραγματικό hash τον αντικαθιστά στην επόμενη γραμμή
        Customer customer = new Customer(PersonalData.decrypt(text(f, "fullName")),
                PersonalData.decrypt(text(f, "email")), hash, PersonalData.decrypt(text(f, "mobile")),
                NotificationChannel.valueOf(text(f, "notificationChannel")));
        customer.restorePasswordHash(hash);
        for (Map<String, Object> method : list(f, "paymentMethods")) {
            // Τα αρχεία της Φάσης ΙΙ δεν έχουν κάτοχο και λήξη: η κάρτα φορτώνεται χωρίς αυτά.
            String expiry = text(method, "expiry");
            customer.addPaymentMethod(new PaymentMethod(PaymentType.valueOf(text(method, "type")),
                    PersonalData.decrypt(text(method, "details")), PersonalData.decrypt(text(method, "holder")),
                    expiry == null ? null : YearMonth.parse(expiry)));
        }
        FsHistory.unMarshalNotifications(list(f, "notifications"), sailingDAO, customer, null);
        return customer;
    }
}
