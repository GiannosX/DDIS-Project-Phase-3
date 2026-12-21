package gr.tuc.tuclines.model.booking;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.Season;

/** «entity» Vehicle — όχημα μιας κράτησης με ακριβώς έναν οδηγό (FR-BK-07, BR-03). */
public class Vehicle {

    private final VehicleType type;
    private final String licensePlate;
    private boolean boarded;

    /** Vehicle 0..1 — οδηγείται από — 1 Passenger */
    private final Passenger driver;
    /** Booking 1 ◆— περιλαμβάνει — 0..* Vehicle */
    private Booking booking;

    /** Constructor οχήματος που ελέγχει την πινακίδα και συσχετίζει τον οδηγό. */
    public Vehicle(VehicleType type, String licensePlate, Passenger driver) {
        if (licensePlate == null || licensePlate.isBlank()) {
            throw new IllegalArgumentException("A plate number is required");
        }
        this.type = Objects.requireNonNull(type, "type");
        this.licensePlate = licensePlate;
        this.driver = Objects.requireNonNull(driver, "driver (BR-03)");
        driver.setDrivenVehicle(this);
    }

    /** Ναύλος οχήματος. Δεν εφαρμόζονται εκπτώσεις στα οχήματα (BR-01). */
    public double calculateFare() {
        Sailing sailing = requireBooking().getSailing();
        Season season = Season.of(sailing.getScheduledDeparture().toLocalDate());
        return sailing.getRoute().findFare(FareCategory.of(type), season).getPrice();
    }

    /** Check-in οχήματος: κλείνει 1 ώρα πριν την αναχώρηση (FR-CHK-04). */
    public void checkIn(LocalDateTime now) {
        Booking b = requireBooking();
        Sailing s = b.getSailing();
        if (b.getStatus() != BookingStatus.PAID) {
            throw new IllegalStateException("Booking " + b.getCode() + " is not paid");
        }
        if (s.getStatus() != SailingStatus.CHECK_IN_OPEN
                || !now.isBefore(s.getEstimatedDeparture().minusMinutes(BusinessRules.VEHICLE_SALES_CLOSE_MINUTES))) {
            throw new IllegalStateException("Vehicle check-in has closed");
        }
        boarded = true;
    }

    /** [Lab 7 — DAO] Χρησιμοποιείται μόνο από το FsBookingDao: επαναφέρει την κατάσταση επιβίβασης όπως αποθηκεύτηκε. */
    public void restore(boolean boarded) {
        this.boarded = boarded;
    }

    void attachTo(Booking booking) {
        if (this.booking != null && this.booking != booking) {
            throw new IllegalStateException("The vehicle already belongs to another booking");
        }
        this.booking = booking;
    }

    /** Καλείται από το {@link Booking#clearContents()}: το όχημα δεν ανήκει πλέον στην κράτηση. */
    void detach() {
        this.booking = null;
    }

    private Booking requireBooking() {
        if (booking == null) {
            throw new IllegalStateException("The vehicle has not been added to a booking");
        }
        return booking;
    }

    // Getters οχήματος
    public VehicleType getType() { return type; }
    public String getLicensePlate() { return licensePlate; }
    public boolean isBoarded() { return boarded; }
    public Passenger getDriver() { return driver; }
    public Booking getBooking() { return booking; }

    @Override
    public String toString() {
        return type + " " + licensePlate;
    }
}
