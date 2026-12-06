package gr.tuc.tuclines.model.booking;

/**
 * Sales channel. For postSalesEvents the guide shows the value "WEB".
 * Check the exact value for the ticket office in the /docs of the server.
 */
public enum SalesChannel {
    WEB,             // web site
    BOOKING_OFFICE,  // ticket office
    AGENCY           // agency (not declared in postSalesEvents)
}
