package gr.tuc.tuclines.model.booking;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.Season;

/** «entity» Vehicle — όχημα κράτησης με ακριβώς έναν οδηγό (FR-BK-07, BR-03). */
public class Vehicle {

    private final VehicleType type;
    private final String licensePlate;
    private boolean boarded;

    /** Vehicle 0..1 — driven by — 1 Passenger */
    private final Passenger driver;
    /** Booking 1 ◆— includes — 0..* Vehicle */
    private Booking booking;

    public Vehicle(VehicleType type, String licensePlate, Passenger driver) {
        if (licensePlate == null || licensePlate.isBlank()) {
            throw new IllegalArgumentException("Απαιτείται αριθμός πινακίδας");
        }
        this.type = Objects.requireNonNull(type, "type");
        this.licensePlate = licensePlate;
        this.driver = Objects.requireNonNull(driver, "driver (BR-03)");
        driver.setDrivenVehicle(this);
    }

    /** Ναύλος οχήματος. Οι εκπτώσεις δεν ισχύουν για οχήματα (BR-01). */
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
            throw new IllegalStateException("Η κράτηση " + b.getCode() + " δεν είναι πληρωμένη");
        }
        if (s.getStatus() != SailingStatus.CHECK_IN_OPEN
                || !now.isBefore(s.getEstimatedDeparture().minusMinutes(BusinessRules.VEHICLE_SALES_CLOSE_MINUTES))) {
            throw new IllegalStateException("Το check-in οχημάτων έχει κλείσει");
        }
        boarded = true;
    }

    void attachTo(Booking booking) {
        if (this.booking != null && this.booking != booking) {
            throw new IllegalStateException("Το όχημα ανήκει ήδη σε άλλη κράτηση");
        }
        this.booking = booking;
    }

    private Booking requireBooking() {
        if (booking == null) {
            throw new IllegalStateException("Το όχημα δεν έχει προστεθεί σε κράτηση");
        }
        return booking;
    }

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
