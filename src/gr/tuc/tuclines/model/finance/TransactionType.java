package gr.tuc.tuclines.model.finance;

/** Kind of financial transaction (payment ledger, FR-REP-05). */
public enum TransactionType {
    PAYMENT,            // customer payment
    REFUND,             // refund to a customer
    AGENCY_CHARGE,      // agency charge when a ticket is issued (ISSUE)
    AGENCY_SETTLEMENT,  // agency settlement (SETTLEMENT)
    COMMISSION,         // agency commission
    REVERSAL            // reversal (NFR-09)
}
