package gr.tuc.tuclines.model.schedule;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «entity» Sailing — συγκεκριμένο δρομολόγιο. Οι μέθοδοι μετάβασης ακολουθούν το
 * Routes state machine (8β). Μια μη επιτρεπτή μετάβαση πετά IllegalStateException.
 * Οι ενέργειες entry (επιστροφές, ειδοποιήσεις) εκτελούνται από τις control κλάσεις.
 */
public class Sailing {

    /** Οι καταστάσεις της σύνθετης κατάστασης PreDeparture. */
    private static final Set<SailingStatus> PRE_DEPARTURE =
            EnumSet.of(SailingStatus.SCHEDULED, SailingStatus.CHECK_IN_OPEN, SailingStatus.CHECK_IN_CLOSED);

    /** ΠΡΟΣΘΗΚΗ (όχι στο diagram): sailingId, π.χ. "T101-20270706". */
    private final String id;
    /** Sailing 0..* — follows — 1 Route */
    private final Route route;
    /** Sailing 0..* — operates — 1 Ship */
    private Ship ship;
    /** Sailing 0..* — generates — 0..1 SailingTemplate */
    private final SailingTemplate template;

    private final LocalDateTime scheduledDeparture;
    private LocalDateTime estimatedDeparture;
    private SailingStatus status = SailingStatus.SCHEDULED;
    /** History state (H) της PreDeparture: πού επιστρέφει όταν λήξει το απαγορευτικό. */
    private SailingStatus statusBeforeDelay;

    /** Booking 0..* — made for — 1 Sailing */
    private final List<Booking> bookings = new ArrayList<>();
    /** Notification 0..* — concerns — 1 Sailing */
    private final List<Notification> notifications = new ArrayList<>();

    public Sailing(String id, Route route, Ship ship, SailingTemplate template, LocalDateTime scheduledDeparture) {
        this.id = Objects.requireNonNull(id, "id");
        this.route = Objects.requireNonNull(route, "route");
        this.ship = Objects.requireNonNull(ship, "ship");
        this.template = template;
        this.scheduledDeparture = Objects.requireNonNull(scheduledDeparture, "scheduledDeparture");
        this.estimatedDeparture = scheduledDeparture;
    }

    // ------------------------------------------------------------------
    // Μεταβάσεις (Routes state machine)
    // ------------------------------------------------------------------

    /** Scheduled → CheckInOpen, 3 ώρες πριν (FR-CHK-01). */
    public void openCheckIn() {
        require(status == SailingStatus.SCHEDULED, "openCheckIn");
        status = SailingStatus.CHECK_IN_OPEN;
    }

    /** CheckInOpen → CheckInClosed, 30' πριν (FR-CHK-03). */
    public void closeCheckIn() {
        require(status == SailingStatus.CHECK_IN_OPEN, "closeCheckIn");
        status = SailingStatus.CHECK_IN_CLOSED;
    }

    /**
     * PreDeparture → Delayed λόγω απαγορευτικού (FR-OPS-02). Αν είναι ήδη Delayed,
     * ενημερώνεται μόνο η εκτιμώμενη ώρα (παράταση απαγορευτικού).
     */
    public void delay(LocalDateTime newEstimatedDeparture) {
        Objects.requireNonNull(newEstimatedDeparture, "newEstimatedDeparture");
        if (status != SailingStatus.DELAYED) {
            require(isPreDeparture(), "delay");
            statusBeforeDelay = status;
            status = SailingStatus.DELAYED;
        }
        estimatedDeparture = newEstimatedDeparture;
    }

    /**
     * Νέα ώρα αναχώρησης. Από Delayed («sailing ban lifted [delay < 3 hours]»)
     * επιστρέφει στην κατάσταση πριν την καθυστέρηση (H). Από PreDeparture είναι η
     * αλλαγή ώρας από τον διαχειριστή (FR-ADM-07).
     */
    public void changeTime(LocalDateTime newDeparture) {
        Objects.requireNonNull(newDeparture, "newDeparture");
        require(isPreDeparture() || status == SailingStatus.DELAYED, "changeTime");
        estimatedDeparture = newDeparture;
        if (status == SailingStatus.DELAYED) {
            status = statusBeforeDelay;
            statusBeforeDelay = null;
        }
    }

    /**
     * PreDeparture ή Delayed → Cancelled: από τον διαχειριστή (FR-ADM-08), για καθυστέρηση
     * ≥ cancelDelayLimit (FR-OPS-03) ή για πρόγνωση ≥ όριο του πλοίου (FR-OPS-04).
     */
    public void cancel() {
        require(isPreDeparture() || status == SailingStatus.DELAYED, "cancel");
        status = SailingStatus.CANCELLED;
        statusBeforeDelay = null;
    }

    /** CheckInClosed → Departed, όταν φτάσει η ώρα αναχώρησης. */
    public void depart() {
        require(status == SailingStatus.CHECK_IN_CLOSED, "depart");
        status = SailingStatus.DEPARTED;
    }

    /** Departed → Completed, με την άφιξη. */
    public void complete() {
        require(status == SailingStatus.DEPARTED, "complete");
        status = SailingStatus.COMPLETED;
    }

    /** Αλλαγή πλοίου μόνο αν χωρούν οι κρατήσεις (FR-ADM-02, BR-07). */
    public boolean changeShip(Ship newShip) {
        Objects.requireNonNull(newShip, "newShip");
        if (!(isPreDeparture() || status == SailingStatus.DELAYED) || !newShip.fitsBookings(this)) {
            return false;
        }
        ship = newShip;
        return true;
    }

    // ------------------------------------------------------------------
    // Ερωτήματα
    // ------------------------------------------------------------------

    public boolean isPreDeparture() {
        return PRE_DEPARTURE.contains(status);
    }

    /** Ελεύθερες μονάδες της κατηγορίας (θέσεις, ή καμπίνες για CABIN_2/CABIN_4). */
    public int availableSeats(SeatCategory category) {
        return ship.capacity(category) - bookedUnits(category);
    }

    public int availableSpaces(VehicleType type) {
        return ship.capacity(type) - bookedUnits(type);
    }

    /** Μονάδες που κρατούν οι κρατήσεις Held/Paid (κοινό απόθεμα για όλα τα κανάλια). */
    public int bookedUnits(SeatCategory category) {
        return bookings.stream().filter(Booking::holdsCapacity).mapToInt(b -> b.unitsOf(category)).sum();
    }

    public int bookedUnits(VehicleType type) {
        return bookings.stream().filter(Booking::holdsCapacity).mapToInt(b -> b.unitsOf(type)).sum();
    }

    /** Λεπτά καθυστέρησης σε σχέση με την αρχική ώρα (0 αν δεν υπάρχει καθυστέρηση). */
    public int delayMinutes() {
        return (int) Math.max(0, Duration.between(scheduledDeparture, estimatedDeparture).toMinutes());
    }

    /**
     * Είναι ανοιχτές οι πωλήσεις τη στιγμή {@code now}; Κλείνουν 30' πριν για επιβάτες
     * και 1 ώρα πριν για οχήματα (FR-CHK-03, FR-CHK-04).
     */
    public boolean salesOpen(LocalDateTime now, boolean withVehicle) {
        boolean statusAllows = status == SailingStatus.SCHEDULED || status == SailingStatus.CHECK_IN_OPEN;
        int closeMinutes = withVehicle
                ? BusinessRules.VEHICLE_SALES_CLOSE_MINUTES
                : BusinessRules.PASSENGER_SALES_CLOSE_MINUTES;
        return statusAllows && now.isBefore(estimatedDeparture.minusMinutes(closeMinutes));
    }

    // ------------------------------------------------------------------
    // Συσχετίσεις: καλούνται από τους κατασκευαστές Booking / Notification
    // ------------------------------------------------------------------

    public void addBooking(Booking booking) {
        if (booking.getSailing() != this) {
            throw new IllegalArgumentException("Η κράτηση αφορά άλλο δρομολόγιο");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    private void require(boolean allowed, String transition) {
        if (!allowed) {
            throw new IllegalStateException("Μη επιτρεπτή μετάβαση " + transition + "() από " + status + " (" + id + ")");
        }
    }

    public String getId() { return id; }
    public Route getRoute() { return route; }
    public Ship getShip() { return ship; }
    public SailingTemplate getTemplate() { return template; }
    public LocalDateTime getScheduledDeparture() { return scheduledDeparture; }
    public LocalDateTime getEstimatedDeparture() { return estimatedDeparture; }
    public LocalDateTime getEstimatedArrival() { return estimatedDeparture.plusMinutes(route.getDurationMinutes()); }
    public SailingStatus getStatus() { return status; }
    public List<Booking> getBookings() { return Collections.unmodifiableList(bookings); }
    public List<Notification> getNotifications() { return Collections.unmodifiableList(notifications); }

    @Override
    public String toString() {
        return id + " " + route + " " + estimatedDeparture + " [" + status + "]";
    }
}
