package gr.tuc.tuclines.model.booking;

/** Booking states, as in the state machine of the Report (8b). */
public enum BookingStatus {
    HELD,
    PAID,
    CANCELLED,
    NO_SHOW,
    COMPLETED,
    EXPIRED
}
