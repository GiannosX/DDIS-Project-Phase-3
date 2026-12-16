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
 * «entity» Agency — travel agency (PRAKTOREIA.DAT, BR-06).
 * The balance is what the agency currently owes the company.
 */
public class Agency {

    /** ADDITION (not in the diagram): agencyCode, e.g. "AEGH". It is in every request of the Agency Service. */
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

    /** How much more the agency can be charged. */
    public double availableCredit() {
        return BusinessRules.round2(creditLimit - balance);
    }

    /**
     * Charges the net amount when a ticket is issued (FR-AGN-03).
     * @return false if it exceeds the available credit (the balance does not change)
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

    /** Settlement (SETTLEMENT) or credit from a cancellation: lowers the debt (FR-AGN-05). */
    public void credit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("The credit amount must be positive");
        }
        balance = BusinessRules.round2(balance - amount);
    }

    /** Commission on the amount after discounts (BR-06). */
    public double calculateCommission(double amountAfterDiscounts) {
        return BusinessRules.round2(amountAfterDiscounts * commissionRate);
    }

    /** Called by the Booking constructor. */
    public void addBooking(Booking booking) {
        if (booking.getAgency() != this) {
            throw new IllegalArgumentException("The booking belongs to another agency");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    /** Called by {@link Booking#discard()}. */
    public void removeBooking(Booking booking) {
        bookings.remove(booking);
    }

    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    public void addTransaction(FinancialTransaction transaction) {
        if (transaction.getAgency() != this) {
            throw new IllegalArgumentException("The transaction concerns another agency");
        }
        if (!transactions.contains(transaction)) {
            transactions.add(transaction);
        }
    }

    /** The booking with this agencyRef of the agency, or null. */
    public Booking findBooking(String agencyRef) {
        return bookings.stream().filter(b -> agencyRef.equals(b.getAgencyRef())).findFirst().orElse(null);
    }

    public final void setCommissionRate(double commissionRate) {
        if (commissionRate < 0 || commissionRate > 1) {
            throw new IllegalArgumentException("The commission is a rate 0-1 (e.g. 0.08)");
        }
        this.commissionRate = commissionRate;
    }

    public final void setCreditLimit(double creditLimit) {
        if (creditLimit < BusinessRules.MIN_AGENCY_CREDIT_LIMIT || creditLimit > BusinessRules.MAX_AGENCY_CREDIT_LIMIT) {
            throw new IllegalArgumentException("The credit limit is 5,000-20,000 EUR (BR-06)");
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
