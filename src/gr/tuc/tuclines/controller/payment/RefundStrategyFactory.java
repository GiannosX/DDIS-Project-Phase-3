package gr.tuc.tuclines.controller.payment;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;

/**
 * «control» [Lab 8 — Strategy] Like {@code fees.FeeStrategyFactory}: chooses the refund strategy
 * of a booking, so the PaymentController, the AgencyRequestProcessor and the GUI have no if/else
 * on the refund rules.
 */
public class RefundStrategyFactory {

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
