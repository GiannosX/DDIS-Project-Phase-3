package gr.tuc.tuclines.model.notification;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.Customer;

/**
 * «entity» Notification — notification to a customer or an agency about a sailing.
 * Keeps the channel and the exact text for the message history (FR-OPS-07).
 * The actual sending (SMS/Email/In-app) is done by NotificationService (control).
 */
public class Notification {

    private final NotificationType type;
    private final NotificationChannel channel;
    private final String text;
    private LocalDateTime sentAt;

    /** Notification 0..* — concerns — 1 Sailing */
    private final Sailing sailing;
    /** Customer 0..1 — receives — 0..* Notification */
    private final Customer customer;
    /** Agency 0..1 — receives — 0..* Notification */
    private final Agency agency;

    private Notification(NotificationType type, NotificationChannel channel, String text,
                         Sailing sailing, Customer customer, Agency agency) {
        this.type = Objects.requireNonNull(type, "type");
        this.channel = Objects.requireNonNull(channel, "channel");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("A notification needs a text");
        }
        this.text = text;
        this.sailing = Objects.requireNonNull(sailing, "sailing");
        this.customer = customer;
        this.agency = agency;
        sailing.addNotification(this);
        if (customer != null) {
            customer.addNotification(this);
        }
        if (agency != null) {
            agency.addNotification(this);
        }
    }

    /** To a customer, on the channel the customer chose. */
    public static Notification toCustomer(NotificationType type, Customer customer, Sailing sailing, String text) {
        Objects.requireNonNull(customer, "customer");
        return new Notification(type, customer.getNotificationChannel(), text, sailing, customer, null);
    }

    /** To an agency (FR-OPS-09). */
    public static Notification toAgency(NotificationType type, Agency agency, Sailing sailing, String text) {
        Objects.requireNonNull(agency, "agency");
        return new Notification(type, NotificationChannel.EMAIL, text, sailing, null, agency);
    }

    /** [Lab 7 — DAO] Used only by the file DAOs: a notification of the history, as it was stored (FR-OPS-07). */
    public static Notification restore(NotificationType type, NotificationChannel channel, String text,
                                       Sailing sailing, Customer customer, Agency agency, LocalDateTime sentAt) {
        Notification n = new Notification(type, channel, text, sailing, customer, agency);
        n.sentAt = sentAt;
        return n;
    }

    /** Records the time it was sent. A notification is sent once. */
    public void send(LocalDateTime now) {
        if (sentAt != null) {
            throw new IllegalStateException("The notification has already been sent");
        }
        sentAt = Objects.requireNonNull(now, "now");
    }

    public boolean isSent() { return sentAt != null; }
    public NotificationType getType() { return type; }
    public NotificationChannel getChannel() { return channel; }
    public String getText() { return text; }
    public LocalDateTime getSentAt() { return sentAt; }
    public Sailing getSailing() { return sailing; }
    public Customer getCustomer() { return customer; }
    public Agency getAgency() { return agency; }
}
