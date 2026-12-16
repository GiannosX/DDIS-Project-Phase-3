package gr.tuc.tuclines.controller.booking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * «control» [Lab 9 — Builder] Like {@code task.TaskBuilder}: collects the parts of a booking
 * step by step and makes it at the end with {@link #build()}. Every concrete builder knows which
 * kind of booking it makes: {@link CustomerBookingBuilder} (web / ticket office) and
 * {@link AgencyBookingBuilder} (agency RESERVE). The Director is the controller that knows which
 * booking it wants: {@link BookingController#createBooking} and the AgencyRequestProcessor.
 * <p>
 * The build is all or nothing: if one part is rejected (BR-03, FR-BK-08), the booking is
 * discarded and holds no seats.
 */
public abstract class BookingBuilder {

    protected String code;
    protected Sailing sailing;
    protected PromoCode promoCode;
    protected LocalDateTime now;
    protected final List<Passenger> passengers = new ArrayList<>();
    protected final Map<Passenger, Cabin> cabinAssignments = new LinkedHashMap<>();
    protected final List<Vehicle> vehicles = new ArrayList<>();

    public BookingBuilder withCode(String code) {
        this.code = code;
        return this;          // returns the builder itself
    }

    public BookingBuilder forSailing(Sailing sailing) {
        this.sailing = sailing;
        return this;
    }

    public BookingBuilder withPromoCode(PromoCode promoCode) {
        this.promoCode = promoCode;
        return this;
    }

    public BookingBuilder createdAt(LocalDateTime now) {
        this.now = now;
        return this;
    }

    /** Adds ONE passenger at the end of the list. */
    public BookingBuilder addPassenger(Passenger passenger) {
        Objects.requireNonNull(passenger, "passenger");
        this.passengers.add(passenger);
        return this;
    }

    /** Adds a passenger who stays in the cabin {@code cabin} (null: no cabin yet). */
    public BookingBuilder addPassenger(Passenger passenger, Cabin cabin) {
        addPassenger(passenger);
        if (cabin != null) {
            this.cabinAssignments.put(passenger, cabin);
        }
        return this;
    }

    public BookingBuilder addVehicle(Vehicle vehicle) {
        Objects.requireNonNull(vehicle, "vehicle");
        this.vehicles.add(vehicle);
        return this;
    }

    /** Makes the booking. Every concrete builder knows which kind. */
    public abstract Booking build();

    /**
     * Common last step of {@link #build()}: adds the parts to the new booking. If a part is
     * rejected, the booking is discarded (it leaves the sailing and holds no seats) and the
     * exception goes to the caller.
     */
    protected Booking addParts(Booking booking) {
        try {
            if (promoCode != null) {
                booking.setPromoCode(promoCode);
            }
            for (Passenger p : passengers) {
                booking.addPassenger(p);
            }
            for (Map.Entry<Passenger, Cabin> entry : cabinAssignments.entrySet()) {
                entry.getKey().assignCabin(entry.getValue());
            }
            for (Vehicle v : vehicles) {
                booking.addVehicle(v);
            }
            booking.calculateTotal();
            return booking;
        } catch (RuntimeException e) {
            booking.discard();
            throw e;
        }
    }

    protected void requireSailing() {
        if (sailing == null) {
            throw new IllegalStateException("Απαιτείται δρομολόγιο (sailing)");
        }
    }

    protected String bookingCode() {
        return (code != null && !code.isBlank())
                ? code
                : "BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    protected LocalDateTime timestamp() {
        return (now != null) ? now : LocalDateTime.now();
    }
}
