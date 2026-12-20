package gr.tuc.tuclines.model.users;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.notification.NotificationChannel;

/** «entity» Customer — πελάτης με λογαριασμό (FR-CUST-01..03). */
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

    /** Αποθήκευση μεθόδου πληρωμής στο προφίλ (FR-CUST-02). */
    public void addPaymentMethod(PaymentMethod method) {
        if (!method.isValid()) {
            throw new IllegalArgumentException("Μη έγκυρα στοιχεία πληρωμής");
        }
        paymentMethods.add(method);
    }

    public boolean removePaymentMethod(PaymentMethod method) {
        return paymentMethods.remove(method);
    }

    /** Οι κρατήσεις του πελάτη (FR-CUST-03). */
    public List<Booking> getBookings() {
        return Collections.unmodifiableList(bookings);
    }

    /** Καλείται από τον κατασκευαστή του Booking. */
    public void addBooking(Booking booking) {
        if (booking.getCustomer() != this) {
            throw new IllegalArgumentException("Η κράτηση ανήκει σε άλλον πελάτη");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    /** Καλείται από τον κατασκευαστή του Notification. */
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
        if (mobile == null || !mobile.replaceAll("[\\s+]", "").matches("\\d{10,15}")) {
            throw new IllegalArgumentException("Μη έγκυρο κινητό: " + mobile);
        }
        this.mobile = mobile;
    }

    public void setNotificationChannel(NotificationChannel channel) {
        this.notificationChannel = Objects.requireNonNull(channel);
    }
}
