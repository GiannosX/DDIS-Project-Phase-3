package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 8 — Strategy] Sailing cancelled by the company, or delay of at least freeCancelDelayLimit
 * (BR-05, FR-PAY-03, FR-PAY-04): 100% of the fare and the fee.
 */
public class FullRefundStrategy implements RefundStrategy {

    @Override
    public double refundFare(Booking booking, double fare, LocalDateTime now) {
        return fare;
    }

    @Override
    public double refundFee(double fee) {
        return fee;
    }
}
