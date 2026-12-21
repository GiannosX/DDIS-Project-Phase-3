package gr.tuc.tuclines.controller.payment;

import java.time.Duration;
import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * [Lab 8 — Strategy] Ακύρωση από τον πελάτη ή το πρακτορείο (BR-04): 90% του ναύλου
 * για περισσότερες από 7 ημέρες πριν, 50% από 7 ημέρες έως 24 ώρες, 0% αργότερα. Το τέλος δεν επιστρέφεται.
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

    /** Υπολογίζει το ποσοστό επιστροφής ανάλογα με τον υπολειπόμενο χρόνο έως την αναχώρηση. */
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
