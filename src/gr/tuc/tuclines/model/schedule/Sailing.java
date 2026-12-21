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
 * «entity» Sailing — ένα συγκεκριμένο δρομολόγιο. Οι μέθοδοι μετάβασης ακολουθούν το
 * state machine των Δρομολογίων (8b). Μετάβαση που δεν επιτρέπεται προκαλεί IllegalStateException.
 * Οι ενέργειες εισόδου (επιστροφές χρημάτων, ειδοποιήσεις) εκτελούνται από τις control κλάσεις.
 */
public class Sailing {

    /** Οι καταστάσεις της σύνθετης κατάστασης PreDeparture. */
    private static final Set<SailingStatus> PRE_DEPARTURE =
            EnumSet.of(SailingStatus.SCHEDULED, SailingStatus.CHECK_IN_OPEN, SailingStatus.CHECK_IN_CLOSED);

    /** ΠΡΟΣΘΗΚΗ (δεν υπάρχει στο διάγραμμα): sailingId, π.χ. "T101-20270706". */
    private final String id;
    /** Συσχέτιση: Sailing 0..* — ακολουθεί — 1 Route */
    private final Route route;
    /** Συσχέτιση: Sailing 0..* — εκτελείται με — 1 Ship */
    private Ship ship;
    /** Συσχέτιση: Sailing 0..* — παράγεται από — 0..1 SailingTemplate */
    private final SailingTemplate template;

    private final LocalDateTime scheduledDeparture;
    private LocalDateTime estimatedDeparture;
    private SailingStatus status = SailingStatus.SCHEDULED;
    /** Κατάσταση ιστορικού (H) της PreDeparture: πού επιστρέφει όταν λήξει το απαγορευτικό. */
    private SailingStatus statusBeforeDelay;

    /** Συσχέτιση: Booking 0..* — αφορά — 1 Sailing */
    private final List<Booking> bookings = new ArrayList<>();
    /** Συσχέτιση: Notification 0..* — αφορά — 1 Sailing */
    private final List<Notification> notifications = new ArrayList<>();

    /** Δημιουργεί δρομολόγιο με αναγνωριστικό, γραμμή, πλοίο, πρότυπο (προαιρετικό) και προγραμματισμένη αναχώρηση. */
    public Sailing(String id, Route route, Ship ship, SailingTemplate template, LocalDateTime scheduledDeparture) {
        this.id = Objects.requireNonNull(id, "id");
        this.route = Objects.requireNonNull(route, "route");
        this.ship = Objects.requireNonNull(ship, "ship");
        this.template = template;
        this.scheduledDeparture = Objects.requireNonNull(scheduledDeparture, "scheduledDeparture");
        this.estimatedDeparture = scheduledDeparture;
    }

    // ------------------------------------------------------------------
    // Μεταβάσεις κατάστασης (state machine Δρομολογίων)
    // ------------------------------------------------------------------

    /** Scheduled -> CheckInOpen, 3 ώρες πριν από τον απόπλου (FR-CHK-01). */
    public void openCheckIn() {
        require(status == SailingStatus.SCHEDULED, "openCheckIn");
        status = SailingStatus.CHECK_IN_OPEN;
    }

    /** CheckInOpen -> CheckInClosed, 30 λεπτά πριν από τον απόπλου (FR-CHK-03). */
    public void closeCheckIn() {
        require(status == SailingStatus.CHECK_IN_OPEN, "closeCheckIn");
        status = SailingStatus.CHECK_IN_CLOSED;
    }

    /**
     * PreDeparture -> Delayed λόγω απαγορευτικού απόπλου (FR-OPS-02). Αν είναι ήδη Delayed,
     * ενημερώνεται μόνο η εκτιμώμενη ώρα αναχώρησης (το απαγορευτικό παρατάθηκε).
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
     * Νέα ώρα αναχώρησης όταν αρθεί το απαγορευτικό: από Delayed («άρση απαγορευτικού
     * [καθυστέρηση < 3 ώρες]») επιστρέφει στην κατάσταση πριν από την καθυστέρηση (H). Καλείται
     * μόνο από την πολιτική καιρού· ο διαχειριστής χρησιμοποιεί τη μέθοδο {@link #reschedule(LocalDateTime)}.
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
     * Αλλαγή ώρας από τον διαχειριστή (FR-ADM-07). Η κατάσταση δεν αλλάζει: ένα Delayed
     * δρομολόγιο παραμένει Delayed, διότι μόνο η λήξη του απαγορευτικού την αίρει.
     */
    public void reschedule(LocalDateTime newDeparture) {
        Objects.requireNonNull(newDeparture, "newDeparture");
        require(isPreDeparture() || status == SailingStatus.DELAYED, "reschedule");
        estimatedDeparture = newDeparture;
    }

    /**
     * PreDeparture ή Delayed -> Cancelled: από τον διαχειριστή (FR-ADM-08), για καθυστέρηση
     * >= cancelDelayLimit (FR-OPS-03) ή για πρόγνωση >= από το όριο του πλοίου (FR-OPS-04).
     */
    public void cancel() {
        require(isPreDeparture() || status == SailingStatus.DELAYED, "cancel");
        status = SailingStatus.CANCELLED;
        statusBeforeDelay = null;
    }

    /** CheckInClosed -> Departed, όταν έρθει η ώρα αναχώρησης. */
    public void depart() {
        require(status == SailingStatus.CHECK_IN_CLOSED, "depart");
        status = SailingStatus.DEPARTED;
    }

    /** Departed -> Completed, κατά την άφιξη. */
    public void complete() {
        require(status == SailingStatus.DEPARTED, "complete");
        status = SailingStatus.COMPLETED;
    }

    /** Αλλάζει το πλοίο μόνο αν χωρούν οι υπάρχουσες κρατήσεις (FR-ADM-02, BR-07). */
    public boolean changeShip(Ship newShip) {
        Objects.requireNonNull(newShip, "newShip");
        if (!(isPreDeparture() || status == SailingStatus.DELAYED) || !newShip.fitsBookings(this)) {
            return false;
        }
        ship = newShip;
        return true;
    }

    // ------------------------------------------------------------------
    // Ερωτήματα διαθεσιμότητας και κατάστασης (Queries)
    // ------------------------------------------------------------------

    /** Επιστρέφει true αν το δρομολόγιο βρίσκεται σε κατάσταση PreDeparture. */
    public boolean isPreDeparture() {
        return PRE_DEPARTURE.contains(status);
    }

    /** Ελεύθερες μονάδες της κατηγορίας (θέσεις, ή καμπίνες για CABIN_2/CABIN_4). */
    public int availableSeats(SeatCategory category) {
        return ship.capacity(category) - bookedUnits(category);
    }

    /** Ελεύθερες θέσεις γκαράζ για τον συγκεκριμένο τύπο οχήματος. */
    public int availableSpaces(VehicleType type) {
        return ship.capacity(type) - bookedUnits(type);
    }

    /** Μονάδες που δεσμεύονται από κρατήσεις Held/Paid (ένα κοινό απόθεμα για όλα τα κανάλια). */
    public int bookedUnits(SeatCategory category) {
        return bookings.stream().filter(Booking::holdsCapacity).mapToInt(b -> b.unitsOf(category)).sum();
    }

    /** Θέσεις οχημάτων που δεσμεύονται από κρατήσεις Held/Paid. */
    public int bookedUnits(VehicleType type) {
        return bookings.stream().filter(Booking::holdsCapacity).mapToInt(b -> b.unitsOf(type)).sum();
    }

    /** Λεπτά καθυστέρησης σε σχέση με την αρχική ώρα (0 αν δεν υπάρχει καθυστέρηση). */
    public int delayMinutes() {
        return (int) Math.max(0, Duration.between(scheduledDeparture, estimatedDeparture).toMinutes());
    }

    /**
     * Είναι ανοιχτές οι πωλήσεις τη χρονική στιγμή {@code now}; Κλείνουν 30 λεπτά πριν
     * για επιβάτες και 1 ώρα πριν για οχήματα (FR-CHK-03, FR-CHK-04).
     */
    public boolean salesOpen(LocalDateTime now, boolean withVehicle) {
        boolean statusAllows = status == SailingStatus.SCHEDULED || status == SailingStatus.CHECK_IN_OPEN;
        int closeMinutes = withVehicle
                ? BusinessRules.VEHICLE_SALES_CLOSE_MINUTES
                : BusinessRules.PASSENGER_SALES_CLOSE_MINUTES;
        return statusAllows && now.isBefore(estimatedDeparture.minusMinutes(closeMinutes));
    }

    // ------------------------------------------------------------------
    // Συσχετίσεις: καλούνται από τους constructors των Booking / Notification
    // ------------------------------------------------------------------

    /** Συσχετίζει μια κράτηση με το δρομολόγιο. */
    public void addBooking(Booking booking) {
        if (booking.getSailing() != this) {
            throw new IllegalArgumentException("The booking concerns another sailing");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    /** Καλείται από τη μέθοδο {@link Booking#discard()}. */
    public void removeBooking(Booking booking) {
        bookings.remove(booking);
    }

    /** Καταχωρίζει μια ειδοποίηση στη λίστα ειδοποιήσεων του δρομολογίου. */
    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    /**
     * [Lab 7 — DAO] Χρησιμοποιείται μόνο από το FsSailingDao: επαναφέρει την αποθηκευμένη κατάσταση σε ένα δρομολόγιο
     * που μόλις ανακατασκευάστηκε από το αρχείο του. Δεν αποτελεί μετάβαση του state machine.
     */
    public void restore(SailingStatus status, LocalDateTime estimatedDeparture, SailingStatus statusBeforeDelay) {
        this.status = Objects.requireNonNull(status, "status");
        this.estimatedDeparture = Objects.requireNonNull(estimatedDeparture, "estimatedDeparture");
        this.statusBeforeDelay = statusBeforeDelay;
    }

    private void require(boolean allowed, String transition) {
        if (!allowed) {
            throw new IllegalStateException("Transition " + transition + "() not allowed from " + status + " (" + id + ")");
        }
    }

    // Getters
    public String getId() { return id; }
    public Route getRoute() { return route; }
    public Ship getShip() { return ship; }
    public SailingTemplate getTemplate() { return template; }
    public LocalDateTime getScheduledDeparture() { return scheduledDeparture; }
    public LocalDateTime getEstimatedDeparture() { return estimatedDeparture; }
    public LocalDateTime getEstimatedArrival() { return estimatedDeparture.plusMinutes(route.getDurationMinutes()); }
    public SailingStatus getStatus() { return status; }
    public SailingStatus getStatusBeforeDelay() { return statusBeforeDelay; }
    public List<Booking> getBookings() { return Collections.unmodifiableList(bookings); }
    public List<Notification> getNotifications() { return Collections.unmodifiableList(notifications); }

    @Override
    public String toString() {
        return id + " " + route + " " + estimatedDeparture + " [" + status + "]";
    }
}
