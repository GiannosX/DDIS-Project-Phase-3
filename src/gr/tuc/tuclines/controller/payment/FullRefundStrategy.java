package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 8 — Strategy] Sailing cancelled by the company, or delay of at least freeCancelDelayLimit
 * (BR-05, FR-PAY-03): 100% of the fare and the fee of every ticket that is not cancelled yet.
 */
public class FullRefundStrategy implements RefundStrategy {

    @Override
    public double calculateRefund(Booking booking, LocalDateTime now) {
        return booking.activeAmount();
    }
}
