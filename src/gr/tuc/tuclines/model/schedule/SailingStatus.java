package gr.tuc.tuclines.model.schedule;

/** Καταστάσεις δρομολογίου, όπως στο state machine της αναφοράς (8b). */
public enum SailingStatus {
    SCHEDULED,
    CHECK_IN_OPEN,
    CHECK_IN_CLOSED,
    DEPARTED,
    COMPLETED,
    DELAYED,
    CANCELLED
}
