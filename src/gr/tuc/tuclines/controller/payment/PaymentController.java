package gr.tuc.tuclines.controller.payment;

import gr.tuc.tuclines.model.schedule.Sailing;

/** «control» Charges and refunds through the PaymentProvider (FR-PAY-01..04). */
public class PaymentController {

    // STUB (role 1, for ScheduleController): role 4 owns this class and writes the real body.
    // Keep the signature, because ScheduleController calls it.

    /**
     * The company cancelled the sailing (FR-ADM-08): full refund and booking.cancel()
     * for every active booking of the sailing.
     */
    public void refundAll(Sailing sailing) {
        System.out.println("[stub refundAll] " + sailing.getId());
    }

    // TODO (role 4)
}
