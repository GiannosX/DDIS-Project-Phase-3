package gr.tuc.tuclines.controller.payment;

import java.time.Duration;
import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * [Lab 8 — Strategy] Cancellation by the customer or the agency (BR-04): 90% of the fare more
 * than 7 days before, 50% from 7 days to 24 hours, 0% after. The fee is not refunded.
 */
public class StandardRefundStrategy implements RefundStrategy {

    @Override
    public double refundFare(Booking booking, double fare, LocalDateTime now) {
        return BusinessRules.round2(fare * rate(Duration.between(now, booking.getSailing().getEstimatedDeparture())));
    }

    @Override
    public double refundFee(double fee) {
        return 0.0;
    }

    private static double rate(Duration untilDeparture) {
        if (untilDeparture.compareTo(Duration.ofDays(7)) > 0) {
            return BusinessRules.REFUND_MORE_THAN_7_DAYS;
        }
        if (untilDeparture.compareTo(Duration.ofHours(24)) >= 0) {
            return BusinessRules.REFUND_7_DAYS_TO_24_HOURS;
        }
        return BusinessRules.REFUND_LESS_THAN_24_HOURS;
    }
}
