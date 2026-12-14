package gr.tuc.tuclines.model.schedule;

/** Sailing states, as in the state machine of the Report (8b). */
public enum SailingStatus {
    SCHEDULED,
    CHECK_IN_OPEN,
    CHECK_IN_CLOSED,
    DEPARTED,
    COMPLETED,
    DELAYED,
    CANCELLED
}
