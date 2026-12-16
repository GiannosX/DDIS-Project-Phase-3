package gr.tuc.tuclines.model.users;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.notification.NotificationChannel;

/** «entity» Customer — a customer with an account (FR-CUST-01..03). */
public class Customer extends User {

    private String mobile;
    private NotificationChannel notificationChannel;

    /** Customer 1 ◆— stores — 0..* PaymentMethod */
    private final List<PaymentMethod> paymentMethods = new ArrayList<>();
    /** Customer 0..1 — makes — 0..* Booking */
    private final List<Booking> bookings = new ArrayList<>();
    /** Customer 0..1 — receives — 0..* Notification */
    private final List<Notification> notifications = new ArrayList<>();

    public Customer(String fullName, String email, String plainPassword,
                    String mobile, NotificationChannel notificationChannel) {
        super(fullName, email, plainPassword);
        setMobile(mobile);
        this.notificationChannel = Objects.requireNonNull(notificationChannel, "notificationChannel");
    }

    /** Stores a payment method in the profile (FR-CUST-02). */
    public void addPaymentMethod(PaymentMethod method) {
        if (!method.isValid()) {
            throw new IllegalArgumentException("Invalid payment details");
        }
        paymentMethods.add(method);
    }

    public boolean removePaymentMethod(PaymentMethod method) {
        return paymentMethods.remove(method);
    }

    /** The customer's bookings (FR-CUST-03). */
    public List<Booking> getBookings() {
        return Collections.unmodifiableList(bookings);
    }

    /** Called by the Booking constructor. */
    public void addBooking(Booking booking) {
        if (booking.getCustomer() != this) {
            throw new IllegalArgumentException("The booking belongs to another customer");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    /** Called by {@link Booking#discard()}. */
    public void removeBooking(Booking booking) {
        bookings.remove(booking);
    }

    /** Called by the Notification constructor. */
    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    public String getMobile() { return mobile; }
    public NotificationChannel getNotificationChannel() { return notificationChannel; }
    public List<PaymentMethod> getPaymentMethods() { return Collections.unmodifiableList(paymentMethods); }
    public List<Notification> getNotifications() { return Collections.unmodifiableList(notifications); }

    public final void setMobile(String mobile) {
        // ADDITION (NFR-10, not in the class diagram): empty mobile allowed, for the 4 legacy customers of PELATES.DAT without one.
        // Registration (FR-CUST-01) must still ask for a mobile.
        if (mobile == null || mobile.isEmpty()) {
            this.mobile = null;
            return;
        }
        if (!mobile.replaceAll("[\\s+]", "").matches("\\d{10,15}")) {
            throw new IllegalArgumentException("Invalid mobile: " + mobile);
        }
        this.mobile = mobile;
    }

    public void setNotificationChannel(NotificationChannel channel) {
        this.notificationChannel = Objects.requireNonNull(channel);
    }
}