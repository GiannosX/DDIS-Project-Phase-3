package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «control» [Lab 8 — Strategy] Like {@code fees.FeeStrategy}: how much is refunded when a
 * booking is cancelled (BR-04, BR-05, FR-PAY-02..04). The {@link RefundStrategyFactory} chooses it.
 * <p>
 * The refund rules exist only in the two strategies. The PaymentController uses them for a whole
 * booking, and the AgencyRequestProcessor also for single tickets (partial CANCEL, FR-AGN-04).
 */
public interface RefundStrategy {

    /** The refunded part of {@code fare} (after discounts, without the fee), for a cancellation at {@code now}. */
    double refundFare(Booking booking, double fare, LocalDateTime now);

    /** The refunded part of {@code fee}. */
    double refundFee(double fee);

    /**
     * The refund of the whole booking. Only the tickets that are not cancelled yet count, so a
     * ticket is never refunded twice. A booking that was never paid has nothing to refund.
     */
    default double calculateRefund(Booking booking, LocalDateTime now) {
        if (booking.getStatus() != BookingStatus.PAID) {
            return 0.0;
        }
        double fees = booking.activeFees();
        double fare = booking.activeAmount() - fees;
        return BusinessRules.round2(refundFare(booking, fare, now) + refundFee(fees));
    }
}
