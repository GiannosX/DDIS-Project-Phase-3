package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 8 — Strategy] Cancellation by the customer (BR-04): 90% of the fare more than 7 days
 * before, 50% from 7 days to 24 hours, 0% after. The fee is not refunded.
 */
public class StandardRefundStrategy implements RefundStrategy {

    @Override
    public double calculateRefund(Booking booking, LocalDateTime now) {
        return booking.calculateRefund(now);
    }
}
