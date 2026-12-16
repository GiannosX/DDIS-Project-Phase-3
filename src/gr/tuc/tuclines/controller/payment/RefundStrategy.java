package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * «control» [Lab 8 — Strategy] Like {@code fees.FeeStrategy}: how much is refunded when a
 * booking is cancelled (BR-04, BR-05, FR-PAY-02..04). The {@link RefundStrategyFactory} chooses it.
 */
public interface RefundStrategy {
    double calculateRefund(Booking booking, LocalDateTime now);
}
