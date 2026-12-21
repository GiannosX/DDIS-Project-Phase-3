package gr.tuc.tuclines.model.agency;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «entity» Agency — ταξιδιωτικό πρακτορείο (PRAKTOREIA.DAT, BR-06).
 * Το balance αντιπροσωπεύει το ποσό που οφείλει επί του παρόντος το πρακτορείο στην εταιρεία.
 */
public class Agency {

    /** ΠΡΟΣΘΗΚΗ (εκτός διαγράμματος): agencyCode, π.χ. "AEGH". Υπάρχει σε κάθε request του Agency Service. */
    private final String code;
    private String name;
    private double commissionRate;
    private double creditLimit;
    private double balance;

    /** Agency 0..1 — πραγματοποιεί — 0..* Booking */
    private final List<Booking> bookings = new ArrayList<>();
    /** Agency 0..1 — λαμβάνει — 0..* Notification */
    private final List<Notification> notifications = new ArrayList<>();
    /** Agency 0..1 — αφορά — 0..* FinancialTransaction */
    private final List<FinancialTransaction> transactions = new ArrayList<>();

    /** Constructor του πρακτορείου με αρχικοποίηση στοιχείων και ορίων πίστωσης. */

    public Agency(String code, String name, double commissionRate, double creditLimit, double balance) {
        this.code = Objects.requireNonNull(code, "code");
        this.name = Objects.requireNonNull(name, "name");
        setCommissionRate(commissionRate);
        setCreditLimit(creditLimit);
        this.balance = balance;
    }

    /** Υπολογίζει πόσο επιπλέον ποσό μπορεί να χρεωθεί το πρακτορείο (διαθέσιμη πίστωση). */
    public double availableCredit() {
        return BusinessRules.round2(creditLimit - balance);
    }

    /**
     * Χρεώνει το καθαρό ποσό (net amount) κατά την έκδοση εισιτηρίου (FR-AGN-03).
     * @return false αν υπερβαίνει τη διαθέσιμη πίστωση (το balance δεν μεταβάλλεται)
     */
    public boolean charge(double netAmount) {
        if (netAmount <= 0) {
            throw new IllegalArgumentException("The charge amount must be positive");
        }
        if (netAmount > availableCredit()) {
            return false;
        }
        balance = BusinessRules.round2(balance + netAmount);
        return true;
    }

    /** Εκκαθάριση (SETTLEMENT) ή πίστωση από ακύρωση: μειώνει την οφειλή (FR-AGN-05). */
    public void credit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("The credit amount must be positive");
        }
        balance = BusinessRules.round2(balance - amount);
    }

    /** Υπολογίζει την προμήθεια επί του ποσού μετά τις εκπτώσεις (BR-06). */
    public double calculateCommission(double amountAfterDiscounts) {
        return BusinessRules.round2(amountAfterDiscounts * commissionRate);
    }

    /** Καλείται από τον constructor της {@link Booking}. */
    public void addBooking(Booking booking) {
        if (booking.getAgency() != this) {
            throw new IllegalArgumentException("The booking belongs to another agency");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    /** Καλείται από τη μέθοδο {@link Booking#discard()}. */
    public void removeBooking(Booking booking) {
        bookings.remove(booking);
    }

    /** Προσθέτει ειδοποίηση στη λίστα ειδοποιήσεων του πρακτορείου. */
    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    /** Προσθέτει οικονομική συναλλαγή που αφορά το πρακτορείο. */
    public void addTransaction(FinancialTransaction transaction) {
        if (transaction.getAgency() != this) {
            throw new IllegalArgumentException("The transaction concerns another agency");
        }
        if (!transactions.contains(transaction)) {
            transactions.add(transaction);
        }
    }

    /** Επιστρέφει την κράτηση του πρακτορείου με το συγκεκριμένο agencyRef, ή null αν δεν υπάρχει. */
    public Booking findBooking(String agencyRef) {
        return bookings.stream().filter(b -> agencyRef.equals(b.getAgencyRef())).findFirst().orElse(null);
    }

    /** Ορίζει το ποσοστό προμήθειας (0–1) με έλεγχο εγκυρότητας. */
    public final void setCommissionRate(double commissionRate) {
        if (commissionRate < 0 || commissionRate > 1) {
            throw new IllegalArgumentException("The commission is a rate 0-1 (e.g. 0.08)");
        }
        this.commissionRate = commissionRate;
    }

    /** Ορίζει το πιστωτικό όριο εντός των επιτρεπτών ορίων (BR-06). */
    public final void setCreditLimit(double creditLimit) {
        if (creditLimit < BusinessRules.MIN_AGENCY_CREDIT_LIMIT || creditLimit > BusinessRules.MAX_AGENCY_CREDIT_LIMIT) {
            throw new IllegalArgumentException("The credit limit is 5,000-20,000 EUR (BR-06)");
        }
        this.creditLimit = creditLimit;
    }

    // Getters, setters και συλλογές του πρακτορείου
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public double getCommissionRate() { return commissionRate; }
    public double getCreditLimit() { return creditLimit; }
    public double getBalance() { return balance; }
    public List<Booking> getBookings() { return Collections.unmodifiableList(bookings); }
    public List<Notification> getNotifications() { return Collections.unmodifiableList(notifications); }
    public List<FinancialTransaction> getTransactions() { return Collections.unmodifiableList(transactions); }

    @Override
    public String toString() {
        return code + " (" + name + ")";
    }
}
