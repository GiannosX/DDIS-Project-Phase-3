package gr.tuc.tuclines.model.finance;

/** Είδος οικονομικής συναλλαγής (καθολικό πληρωμών, FR-REP-05). */
public enum TransactionType {
    PAYMENT,            // πληρωμή πελάτη
    REFUND,             // επιστροφή χρημάτων σε πελάτη
    AGENCY_CHARGE,      // χρέωση πρακτορείου κατά την έκδοση εισιτηρίου (ISSUE)
    AGENCY_SETTLEMENT,  // εκκαθάριση/εξόφληση πρακτορείου (SETTLEMENT)
    COMMISSION,         // προμήθεια πρακτορείου
    REVERSAL            // αντιλογισμός (NFR-09)
}
