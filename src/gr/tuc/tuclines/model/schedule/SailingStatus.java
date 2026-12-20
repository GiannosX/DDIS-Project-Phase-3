package gr.tuc.tuclines.model.schedule;

/** Καταστάσεις δρομολογίου, όπως στο state machine της Αναφοράς (8β). */
public enum SailingStatus {
    SCHEDULED,
    CHECK_IN_OPEN,
    CHECK_IN_CLOSED,
    DEPARTED,
    COMPLETED,
    DELAYED,
    CANCELLED
}
