package gr.tuc.tuclines.model.notification;

/** Τύποι ειδοποιήσεων που αποστέλλονται σε πελάτες ή πρακτορεία. */
public enum NotificationType {
    E_TICKET,            // FR-BK-09
    CHECK_IN_REMINDER,   // FR-OPS-08
    DELAY,               // FR-OPS-06
    TIME_CHANGE,         // FR-ADM-07
    CANCELLATION,        // FR-OPS-06, FR-ADM-08
    DISRUPTION_WARNING,  // FR-OPS-05
    REFUND               // FR-PAY-02, FR-PAY-03
}
