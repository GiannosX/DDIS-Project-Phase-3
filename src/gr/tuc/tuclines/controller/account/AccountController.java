package gr.tuc.tuclines.controller.account;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.persistence.dao.CustomerDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * «control» Εγγραφή, σύνδεση, προφίλ, μέθοδοι πληρωμής (FR-CUST-01..03).
 */
public class AccountController {

    private final CustomerDAO customerDAO;
    private Customer currentCustomer;

    public AccountController(DAOFactory daoFactory) {
        this.customerDAO = Objects.requireNonNull(daoFactory, "daoFactory").getCustomerDAO();
    }

    /** FR-CUST-01: Δημιουργία νέου λογαριασμού πελάτη. */
    public Customer register(String fullName, String email, String plainPassword,
                             String mobile, NotificationChannel channel) {
        String normalizedEmail = Objects.requireNonNull(email, "email").trim().toLowerCase();
        if (findByEmail(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException("Το email χρησιμοποιείται ήδη σε άλλον λογαριασμό");
        }
        Customer customer = new Customer(fullName, normalizedEmail, plainPassword, mobile, channel);
        customerDAO.storeCustomer(customer);
        this.currentCustomer = customer;
        return customer;
    }

    /** FR-CUST-01, NFR-08: Σύνδεση πελάτη. Επιστρέφει Optional.empty() αν τα στοιχεία είναι λάθος. */
    public Optional<Customer> login(String email, String plainPassword) {
        if (email == null || plainPassword == null) {
            return Optional.empty();
        }
        Optional<Customer> found = findByEmail(email.trim().toLowerCase());
        if (found.isPresent() && found.get().checkPassword(plainPassword)) {
            this.currentCustomer = found.get();
            return found;
        }
        return Optional.empty();
    }

    public void logout() {
        this.currentCustomer = null;
    }

    public Customer getCurrentCustomer() {
        return currentCustomer;
    }

    /** FR-CUST-02: Αποθήκευση μεθόδου πληρωμής (Κάρτα / IRIS) στο προφίλ του πελάτη. */
    public void addPaymentMethod(Customer customer, PaymentMethod method) {
        requireAccess(customer);
        customer.addPaymentMethod(method);
        customerDAO.storeCustomer(customer);
    }

    public boolean removePaymentMethod(Customer customer, PaymentMethod method) {
        requireAccess(customer);
        boolean removed = customer.removePaymentMethod(method);
        if (removed) {
            customerDAO.storeCustomer(customer);
        }
        return removed;
    }

    /** Ενημέρωση στοιχείων προφίλ πελάτη. */
    public void updateProfile(Customer customer, String fullName, String mobile, NotificationChannel channel) {
        requireAccess(customer);
        customer.setFullName(fullName);
        customer.setMobile(mobile);
        customer.setNotificationChannel(channel);
        customerDAO.storeCustomer(customer);
    }

    /** FR-CUST-03: Προβολή κρατήσεων του πελάτη. */
    public List<Booking> getMyBookings(Customer customer) {
        requireAccess(customer);
        return customer.getBookings();
    }

    public Optional<Customer> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String normalized = email.trim().toLowerCase();
        Optional<Customer> direct = Optional.ofNullable(customerDAO.loadCustomer(normalized));
        if (direct.isPresent()) {
            return direct;
        }
        return customerDAO.loadCustomers().stream()
                .filter(c -> c.getEmail().equalsIgnoreCase(normalized))
                .findFirst();
    }

    /** NFR-08: Ο πελάτης βλέπει και τροποποιεί μόνο τα δικά του στοιχεία. */
    private void requireAccess(Customer customer) {
        Objects.requireNonNull(customer, "customer");
        if (currentCustomer != null && !currentCustomer.getEmail().equals(customer.getEmail())) {
            throw new SecurityException("Δεν επιτρέπεται πρόσβαση σε στοιχεία άλλου πελάτη");
        }
    }
}