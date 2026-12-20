package gr.tuc.tuclines.model.finance;

/** Είδος οικονομικής κίνησης (καθολικό πληρωμών, FR-REP-05). */
public enum TransactionType {
    PAYMENT,            // πληρωμή πελάτη
    REFUND,             // επιστροφή σε πελάτη
    AGENCY_CHARGE,      // χρέωση πρακτορείου κατά την έκδοση (ISSUE)
    AGENCY_SETTLEMENT,  // εξόφληση πρακτορείου (SETTLEMENT)
    COMMISSION,         // προμήθεια πρακτορείου
    REVERSAL            // αντιλογισμός (NFR-09)
}
