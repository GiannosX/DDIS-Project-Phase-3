package gr.tuc.tuclines.model.booking;

/**
 * Κανάλι πώλησης. Για το postSalesEvents ο οδηγός αναφέρει την τιμή "WEB".
 * Ελέγξτε την ακριβή τιμή για το εκδοτήριο στα /docs του εξυπηρετητή.
 */
public enum SalesChannel {
    WEB,             // ιστότοπος
    BOOKING_OFFICE,  // εκδοτήριο εισιτηρίων
    AGENCY           // πρακτορείο (δεν δηλώνεται στο postSalesEvents)
}
