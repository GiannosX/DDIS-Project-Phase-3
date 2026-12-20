package gr.tuc.tuclines.model.booking;

/** Καταστάσεις κράτησης, όπως στο state machine της Αναφοράς (8β). */
public enum BookingStatus {
    HELD,
    PAID,
    CANCELLED,
    NO_SHOW,
    COMPLETED,
    EXPIRED
}
