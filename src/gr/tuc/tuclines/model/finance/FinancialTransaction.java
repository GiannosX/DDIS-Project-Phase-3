package gr.tuc.tuclines.model.finance;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;

/**
 * «entity» FinancialTransaction — οικονομική κίνηση. Αμετάβλητη: δεν διαγράφεται και δεν
 * αλλάζει ποτέ. Η διόρθωση γίνεται με αντιλογισμό, {@link #reverse} (NFR-09, NFR-13).
 */
public final class FinancialTransaction {

    private final TransactionType type;
    private final double amount;
    private final LocalDateTime timestamp;
    private final String reason;
    private final String providerReference;

    /** FinancialTransaction 0..* — concerns — 0..1 Booking */
    private final Booking booking;
    /** FinancialTransaction 0..* — concerns — 0..1 Agency */
    private final Agency agency;
    /** 0..1 — reverses — 0..1: η κίνηση που αντιλογίζει αυτή */
    private final FinancialTransaction reverses;
    /** Η κίνηση που αντιλόγισε αυτή (ορίζεται μία φορά). */
    private FinancialTransaction reversedBy;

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
            throw new IllegalArgumentException("Η κίνηση πρέπει να αφορά κράτηση ή πρακτορείο");
        }
        if (type != TransactionType.REVERSAL && amount <= 0) {
            throw new IllegalArgumentException("Το ποσό πρέπει να είναι θετικό. Για διόρθωση χρησιμοποιήστε reverse()");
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

    /** Αντιλογισμός: νέα κίνηση με αντίθετο πρόσημο. Η αρχική μένει ως έχει. */
    public FinancialTransaction reverse(LocalDateTime now, String reason) {
        if (type == TransactionType.REVERSAL) {
            throw new IllegalStateException("Δεν αντιλογίζεται αντιλογισμός");
        }
        if (reversedBy != null) {
            throw new IllegalStateException("Η κίνηση έχει ήδη αντιλογιστεί");
        }
        FinancialTransaction r = new FinancialTransaction(TransactionType.REVERSAL, -amount, now, reason,
                providerReference, booking, agency, this);
        reversedBy = r;
        return r;
    }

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
