package gr.tuc.tuclines.controller.payment;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;

/**
 * «control» [Lab 8 — Strategy] Όπως η {@code fees.FeeStrategyFactory}: επιλέγει τη στρατηγική
 * επιστροφής χρημάτων μιας κράτησης, ώστε ο PaymentController, ο AgencyRequestProcessor και η GUI
 * να μην περιέχουν if/else για τους κανόνες επιστροφής.
 */
public class RefundStrategyFactory {

    /** Επιστρέφει την κατάλληλη {@link RefundStrategy} ανάλογα με την κατάσταση ή την καθυστέρηση του δρομολογίου. */
    public static RefundStrategy getStrategyFor(Booking booking) {
        Sailing sailing = booking.getSailing();
        boolean companyFault = sailing.getStatus() == SailingStatus.CANCELLED
                || sailing.delayMinutes() >= OperatingPolicy.getInstance().getFreeCancelDelayLimit();
        if (companyFault) {
            return new FullRefundStrategy();
        }
        return new StandardRefundStrategy();
    }
}
