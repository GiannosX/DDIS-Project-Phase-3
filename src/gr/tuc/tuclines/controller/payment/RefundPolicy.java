package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * «control» Strategy: υπολογισμός επιστροφής (BR-04, BR-05, FR-PAY-02..04).
 */
public class RefundPolicy {

    @FunctionalInterface
    public interface RefundStrategy {
        double calculate(Booking booking, LocalDateTime now);
    }

    /** Προεπιλεγμένη στρατηγική: οι κανόνες BR-04 / BR-05 όπως ορίζονται στο Booking. */
    public static final RefundStrategy STANDARD = Booking::calculateRefund;

    /** Πλήρης επιστροφή (100% ναύλος + τέλος 1,50€) για ακύρωση δρομολογίου από την εταιρεία. */
    public static final RefundStrategy FULL_REFUND = (booking, now) -> booking.getTotalAmount();

    private RefundStrategy strategy;

    public RefundPolicy() {
        this(STANDARD);
    }

    public RefundPolicy(RefundStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy, "strategy");
    }

    public void setStrategy(RefundStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy, "strategy");
    }

    public double calculateRefund(Booking booking, LocalDateTime now) {
        Objects.requireNonNull(booking, "booking");
        Objects.requireNonNull(now, "now");
        return strategy.calculate(booking, now);
    }
}