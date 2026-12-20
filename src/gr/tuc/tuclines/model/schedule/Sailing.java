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
 * «entity» Sailing — one specific sailing. The transition methods follow the
 * Routes state machine (8b). A transition that is not allowed throws IllegalStateException.
 * The entry actions (refunds, notifications) are done by the control classes.
 */
public class Sailing {

    /** The states of the composite state PreDeparture. */
    private static final Set<SailingStatus> PRE_DEPARTURE =
            EnumSet.of(SailingStatus.SCHEDULED, SailingStatus.CHECK_IN_OPEN, SailingStatus.CHECK_IN_CLOSED);

    /** ADDITION (not in the diagram): sailingId, e.g. "T101-20270706". */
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
    /** History state (H) of PreDeparture: where it returns when the ban ends. */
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
    // Transitions (Routes state machine)
    // ------------------------------------------------------------------

    /** Scheduled -> CheckInOpen, 3 hours before (FR-CHK-01). */
    public void openCheckIn() {
        require(status == SailingStatus.SCHEDULED, "openCheckIn");
        status = SailingStatus.CHECK_IN_OPEN;
    }

    /** CheckInOpen -> CheckInClosed, 30 minutes before (FR-CHK-03). */
    public void closeCheckIn() {
        require(status == SailingStatus.CHECK_IN_OPEN, "closeCheckIn");
        status = SailingStatus.CHECK_IN_CLOSED;
    }

    /**
     * PreDeparture -> Delayed because of a ban (FR-OPS-02). If it is already Delayed,
     * only the estimated time is updated (the ban was extended).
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
     * New departure time when the sailing ban is lifted: from Delayed ("sailing ban lifted
     * [delay < 3 hours]") it returns to the state before the delay (H). Only the weather
     * policy calls it; the administrator uses {@link #reschedule(LocalDateTime)}.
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
     * Time change by the administrator (FR-ADM-07). The state does not change: a Delayed
     * sailing stays Delayed, because only the end of the ban lifts it.
     */
    public void reschedule(LocalDateTime newDeparture) {
        Objects.requireNonNull(newDeparture, "newDeparture");
        require(isPreDeparture() || status == SailingStatus.DELAYED, "reschedule");
        estimatedDeparture = newDeparture;
    }

    /**
     * PreDeparture or Delayed -> Cancelled: by the administrator (FR-ADM-08), for a delay
     * >= cancelDelayLimit (FR-OPS-03) or for a forecast >= the limit of the ship (FR-OPS-04).
     */
    public void cancel() {
        require(isPreDeparture() || status == SailingStatus.DELAYED, "cancel");
        status = SailingStatus.CANCELLED;
        statusBeforeDelay = null;
    }

    /** CheckInClosed -> Departed, when the departure time comes. */
    public void depart() {
        require(status == SailingStatus.CHECK_IN_CLOSED, "depart");
        status = SailingStatus.DEPARTED;
    }

    /** Departed -> Completed, on arrival. */
    public void complete() {
        require(status == SailingStatus.DEPARTED, "complete");
        status = SailingStatus.COMPLETED;
    }

    /** Changes the ship only if the bookings fit (FR-ADM-02, BR-07). */
    public boolean changeShip(Ship newShip) {
        Objects.requireNonNull(newShip, "newShip");
        if (!(isPreDeparture() || status == SailingStatus.DELAYED) || !newShip.fitsBookings(this)) {
            return false;
        }
        ship = newShip;
        return true;
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    public boolean isPreDeparture() {
        return PRE_DEPARTURE.contains(status);
    }

    /** Free units of the category (seats, or cabins for CABIN_2/CABIN_4). */
    public int availableSeats(SeatCategory category) {
        return ship.capacity(category) - bookedUnits(category);
    }

    public int availableSpaces(VehicleType type) {
        return ship.capacity(type) - bookedUnits(type);
    }

    /** Units held by the Held/Paid bookings (one shared stock for all channels). */
    public int bookedUnits(SeatCategory category) {
        return bookings.stream().filter(Booking::holdsCapacity).mapToInt(b -> b.unitsOf(category)).sum();
    }

    public int bookedUnits(VehicleType type) {
        return bookings.stream().filter(Booking::holdsCapacity).mapToInt(b -> b.unitsOf(type)).sum();
    }

    /** Minutes of delay compared to the original time (0 if there is no delay). */
    public int delayMinutes() {
        return (int) Math.max(0, Duration.between(scheduledDeparture, estimatedDeparture).toMinutes());
    }

    /**
     * Are sales open at time {@code now}? They close 30 minutes before for passengers
     * and 1 hour before for vehicles (FR-CHK-03, FR-CHK-04).
     */
    public boolean salesOpen(LocalDateTime now, boolean withVehicle) {
        boolean statusAllows = status == SailingStatus.SCHEDULED || status == SailingStatus.CHECK_IN_OPEN;
        int closeMinutes = withVehicle
                ? BusinessRules.VEHICLE_SALES_CLOSE_MINUTES
                : BusinessRules.PASSENGER_SALES_CLOSE_MINUTES;
        return statusAllows && now.isBefore(estimatedDeparture.minusMinutes(closeMinutes));
    }

    // ------------------------------------------------------------------
    // Associations: called by the Booking / Notification constructors
    // ------------------------------------------------------------------

    public void addBooking(Booking booking) {
        if (booking.getSailing() != this) {
            throw new IllegalArgumentException("The booking concerns another sailing");
        }
        if (!bookings.contains(booking)) {
            bookings.add(booking);
        }
    }

    /** Called by {@link Booking#discard()}. */
    public void removeBooking(Booking booking) {
        bookings.remove(booking);
    }

    public void addNotification(Notification notification) {
        if (!notifications.contains(notification)) {
            notifications.add(notification);
        }
    }

    /**
     * [Lab 7 — DAO] Used only by the FsSailingDao: gives back the stored state to a sailing that
     * was just made again from its file. It is not a transition of the state machine.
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
