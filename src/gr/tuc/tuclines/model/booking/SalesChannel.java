package gr.tuc.tuclines.model.booking;

/**
 * Κανάλι πώλησης. Για το postSalesEvents ο οδηγός δείχνει την τιμή "WEB".
 * Επιβεβαιώστε στο /docs του server την ακριβή τιμή για το εκδοτήριο.
 */
public enum SalesChannel {
    WEB,             // ιστότοπος
    BOOKING_OFFICE,  // εκδοτήριο
    AGENCY           // πρακτορείο (δεν δηλώνεται στο postSalesEvents)
}
