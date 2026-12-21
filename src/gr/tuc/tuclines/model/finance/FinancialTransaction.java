package gr.tuc.tuclines.model.finance;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;

/**
 * «entity» FinancialTransaction — οικονομική συναλλαγή. Αμετάβλητη (immutable): δεν διαγράφεται και
 * δεν τροποποιείται ποτέ. Η διόρθωση γίνεται μέσω αντιλογισμού (reversal), {@link #reverse} (NFR-09, NFR-13).
 */
public final class FinancialTransaction {

    private final TransactionType type;
    private final double amount;
    private final LocalDateTime timestamp;
    private final String reason;
    private final String providerReference;

    /** FinancialTransaction 0..* — αφορά — 0..1 Booking */
    private final Booking booking;
    /** FinancialTransaction 0..* — αφορά — 0..1 Agency */
    private final Agency agency;
    /** 0..1 — αντιλογίζει — 0..1: η συναλλαγή που αντιλογίζει η παρούσα */
    private final FinancialTransaction reverses;
    /** Η συναλλαγή που αντιλόγισε την παρούσα (ορίζεται μία φορά). */
    private FinancialTransaction reversedBy;

    /** Δημιουργεί νέα οικονομική συναλλαγή που αφορά κράτηση ή/και πρακτορείο. */
    public FinancialTransaction(TransactionType type, double amount, LocalDateTime timestamp, String reason,
                                String providerReference, Booking booking, Agency agency) {
        this(type, amount, timestamp, reason, providerReference, booking, agency, null);
    }

    private FinancialTransaction(TransactionType type, double amount, LocalDateTime timestamp, String reason,
                                 String providerReference, Booking booking, Agency agency,
                                 FinancialTransaction reverses) {
        this.type = Objects.requireNonNull(type, "type");
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp");
        if (booking == null && agency == null) {
            throw new IllegalArgumentException("The transaction must concern a booking or an agency");
        }
        if (type != TransactionType.REVERSAL && amount <= 0) {
            throw new IllegalArgumentException("The amount must be positive. For a correction use reverse()");
        }
        this.amount = amount;
        this.reason = reason;
        this.providerReference = providerReference;
        this.booking = booking;
        this.agency = agency;
        this.reverses = reverses;
        if (booking != null) {
            booking.addTransaction(this);
        }
        if (agency != null) {
            agency.addTransaction(this);
        }
    }

    /** Αντιλογισμός (reversal): νέα συναλλαγή με αντίθετο πρόσημο. Η αρχική παραμένει ως έχει. */
    public FinancialTransaction reverse(LocalDateTime now, String reason) {
        if (type == TransactionType.REVERSAL) {
            throw new IllegalStateException("A reversal cannot be reversed");
        }
        if (reversedBy != null) {
            throw new IllegalStateException("The transaction has already been reversed");
        }
        FinancialTransaction r = new FinancialTransaction(TransactionType.REVERSAL, -amount, now, reason,
                providerReference, booking, agency, this);
        reversedBy = r;
        return r;
    }

    // Getters οικονομικής συναλλαγής
    public TransactionType getType() { return type; }
    public double getAmount() { return amount; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getReason() { return reason; }
    public String getProviderReference() { return providerReference; }
    public Booking getBooking() { return booking; }
    public Agency getAgency() { return agency; }
    public FinancialTransaction getReverses() { return reverses; }
    public FinancialTransaction getReversedBy() { return reversedBy; }
}
