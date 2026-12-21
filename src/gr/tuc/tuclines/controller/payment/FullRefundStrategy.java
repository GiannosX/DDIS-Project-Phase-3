package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 8 — Strategy] Ακύρωση δρομολογίου από την εταιρεία ή καθυστέρηση τουλάχιστον
 * ίση με το freeCancelDelayLimit (BR-05, FR-PAY-03, FR-PAY-04): επιστρέφεται το 100% του ναύλου και του τέλους.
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
