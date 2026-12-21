package gr.tuc.tuclines.model.users;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.notification.NotificationChannel;

/** «entity» Customer — εγγεγραμμένος πελάτης με λογαριασμό (FR-CUST-01..03). */
public class Customer extends User {

    private String mobile;
    private NotificationChannel notificationChannel;

    /** Συσχέτιση: Customer 1 ◆— αποθηκεύει — 0..* PaymentMethod */
    private final List<PaymentMethod> paymentMethods = new ArrayList<>();
    /** Συσχέτιση: Customer 0..1 — πραγματοποιεί — 0..* Booking */
    private final List<Booking> bookings = new ArrayList<>();
    /** Συσχέτιση: Customer 0..1 — λαμβάνει — 0..* Notification */
    private final List<Notification> notifications = new ArrayList<>();

    /** Δημιουργεί πελάτη με στοιχεία επικοινωνίας και προτιμώμενο κανάλι ειδοποιήσεων. */
    public Customer(String fullName, String email, String plainPassword,
                    String mobile, NotificationChannel notificationChannel) {
        super(fullName, email, plainPassword);
        setMobile(mobile);
        this.notificationChannel = Objects.requireNonNull(notificationChannel, "notificationChannel");
    }

    /** Αποθηκεύει μια μέθοδο πληρωμής στο προφίλ του πελάτη (FR-CUST-02). */
    public void addPaymentMethod(PaymentMethod method) {
        if (!method.isValid()) {
            throw new IllegalArgumentException("Invalid payment details");
        }
        paymentMethods.add(method);
    }

    /** Αφαιρεί μια αποθηκευμένη μέθοδο πληρωμής από το προφίλ. */
    public boolean removePaymentMethod(PaymentMethod method) {
        return paymentMethods.remove(method);
    }

    /** Επιστρέφει τις κρατήσεις του πελάτη (FR-CUST-03). */
    public List<Booking> getBookings() {
        return Collections.unmodifiableList(bookings);
    }

    /** Καλείται από τον constructor της {@link Booking}. */
    public void addBooking(Booking booking) {
        if (booking.getCustomer() != this) {
            throw new IllegalArgumentException("The booking belongs to another customer");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    /** Καλείται από τη μέθοδο {@link Booking#discard()}. */
    public void removeBooking(Booking booking) {
        bookings.remove(booking);
    }

    /** Καλείται από τον constructor της {@link Notification}. */
    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    // Getters
    public String getMobile() { return mobile; }
    public NotificationChannel getNotificationChannel() { return notificationChannel; }
    public List<PaymentMethod> getPaymentMethods() { return Collections.unmodifiableList(paymentMethods); }
    public List<Notification> getNotifications() { return Collections.unmodifiableList(notifications); }

    /** Ορίζει και επικυρώνει τον αριθμό κινητού τηλεφώνου. */
    public final void setMobile(String mobile) {
        // ΠΡΟΣΘΗΚΗ (NFR-10, δεν υπάρχει στο διάγραμμα κλάσεων): επιτρέπεται κενό κινητό, για τους 4 παλαιούς πελάτες του PELATES.DAT που δεν διαθέτουν.
        // Η εγγραφή (FR-CUST-01) εξακολουθεί να απαιτεί αριθμό κινητού.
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