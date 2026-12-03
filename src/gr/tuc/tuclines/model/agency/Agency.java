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
 * Το balance είναι η τρέχουσα οφειλή του πρακτορείου προς την εταιρεία.
 */
public class Agency {

    /** ΠΡΟΣΘΗΚΗ (όχι στο diagram): agencyCode, π.χ. "AEGH". Υπάρχει σε κάθε αίτημα του Agency Service. */
    private final String code;
    private String name;
    private double commissionRate;
    private double creditLimit;
    private double balance;

    /** Agency 0..1 — makes — 0..* Booking */
    private final List<Booking> bookings = new ArrayList<>();
    /** Agency 0..1 — receives — 0..* Notification */
    private final List<Notification> notifications = new ArrayList<>();
    /** Agency 0..1 — concerns — 0..* FinancialTransaction */
    private final List<FinancialTransaction> transactions = new ArrayList<>();

    public Agency(String code, String name, double commissionRate, double creditLimit, double balance) {
        this.code = Objects.requireNonNull(code, "code");
        this.name = Objects.requireNonNull(name, "name");
        setCommissionRate(commissionRate);
        setCreditLimit(creditLimit);
        this.balance = balance;
    }

    /** Πόσο μπορεί ακόμη να χρεωθεί το πρακτορείο. */
    public double availableCredit() {
        return BusinessRules.round2(creditLimit - balance);
    }

    /**
     * Χρέωση του καθαρού ποσού κατά την έκδοση (FR-AGN-03).
     * @return false αν ξεπερνά το διαθέσιμο πιστωτικό όριο (το υπόλοιπο δεν αλλάζει)
     */
    public boolean charge(double netAmount) {
        if (netAmount <= 0) {
            throw new IllegalArgumentException("Το ποσό χρέωσης πρέπει να είναι θετικό");
        }
        if (netAmount > availableCredit()) {
            return false;
        }
        balance = BusinessRules.round2(balance + netAmount);
        return true;
    }

    /** Εξόφληση (SETTLEMENT) ή πίστωση από ακύρωση: μειώνει την οφειλή (FR-AGN-05). */
    public void credit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Το ποσό πίστωσης πρέπει να είναι θετικό");
        }
        balance = BusinessRules.round2(balance - amount);
    }

    /** Προμήθεια επί του ποσού μετά τις εκπτώσεις (BR-06). */
    public double calculateCommission(double amountAfterDiscounts) {
        return BusinessRules.round2(amountAfterDiscounts * commissionRate);
    }

    /** Καλείται από τον κατασκευαστή του Booking. */
    public void addBooking(Booking booking) {
        if (booking.getAgency() != this) {
            throw new IllegalArgumentException("Η κράτηση ανήκει σε άλλο πρακτορείο");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    public void addTransaction(FinancialTransaction transaction) {
        if (transaction.getAgency() != this) {
            throw new IllegalArgumentException("Η κίνηση αφορά άλλο πρακτορείο");
        }
        if (!transactions.contains(transaction)) {
            transactions.add(transaction);
        }
    }

    /** Η κράτηση με το agencyRef του πρακτορείου, ή null. */
    public Booking findBooking(String agencyRef) {
        return bookings.stream().filter(b -> agencyRef.equals(b.getAgencyRef())).findFirst().orElse(null);
    }

    public final void setCommissionRate(double commissionRate) {
        if (commissionRate < 0 || commissionRate > 1) {
            throw new IllegalArgumentException("Η προμήθεια είναι ποσοστό 0–1 (π.χ. 0.08)");
        }
        this.commissionRate = commissionRate;
    }

    public final void setCreditLimit(double creditLimit) {
        if (creditLimit < BusinessRules.MIN_AGENCY_CREDIT_LIMIT || creditLimit > BusinessRules.MAX_AGENCY_CREDIT_LIMIT) {
            throw new IllegalArgumentException("Το όριο πίστωσης είναι 5.000–20.000 € (BR-06)");
        }
        this.creditLimit = creditLimit;
    }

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
