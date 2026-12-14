package gr.tuc.tuclines.controller.notification;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.schedule.Sailing;

/** «control» Creates notifications and sends them on the receiver's channel (FR-OPS-06..09). */
public class NotificationService {

    // STUB (role 1, for ScheduleController): role 5 owns this class and writes the real bodies.
    // Keep the two signatures, because ScheduleController calls them.

    /** Notifies the customer of one booking. */
    public void notify(NotificationType type, Booking booking, String text) {
        System.out.println("[stub notify] " + type + " " + booking.getCode() + ": " + text);
    }

    /** Notifies every agency that has a booking on the sailing. */
    public void notifyAgencies(NotificationType type, Sailing sailing, String text) {
        System.out.println("[stub notifyAgencies] " + type + " " + sailing.getId() + ": " + text);
    }

    // TODO (role 5)
}
