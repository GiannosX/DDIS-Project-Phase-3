package gr.tuc.tuclines.controller.booking;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «control» [Lab 9 — Builder] ConcreteBuilder, αντίστοιχος του {@code task.ProcessTaskBuilder}: κατασκευάζει
 * την κράτηση ενός RESERVE πρακτορείου. Δεσμεύει ποσότητες ανά κατηγορία χωρίς επιβάτες· οι
 * επιβάτες προστίθενται αργότερα με το ISSUE (FR-AGN-02, BR-06).
 * Καλέστε πρώτα τις {@link #forAgency} και {@link #reserve}: οι setters της {@link BookingBuilder}
 * επιστρέφουν τον βασικό τύπο.
 */
public class AgencyBookingBuilder extends BookingBuilder {

    private Agency agency;
    private String agencyRef;
    private final List<Map.Entry<SeatCategory, Integer>> seats = new ArrayList<>();
    private final Map<VehicleType, Integer> vehicleSpaces = new EnumMap<>(VehicleType.class);

    /** Ορίζει το πρακτορείο και τον κωδικό αναφοράς (agencyRef) της κράτησης. */
    public AgencyBookingBuilder forAgency(Agency agency, String agencyRef) {
        this.agency = agency;
        this.agencyRef = agencyRef;
        return this;
    }

    /** Δεσμεύει {@code quantity} μονάδες κατηγορίας διαμονής (κάθε καμπίνα μετρά ως 1 μονάδα). */
    public AgencyBookingBuilder reserve(SeatCategory category, int quantity) {
        seats.add(Map.entry(category, quantity));
        return this;
    }

    /** Δεσμεύει {@code quantity} θέσεις ενός τύπου οχήματος. */
    public AgencyBookingBuilder reserve(VehicleType type, int quantity) {
        vehicleSpaces.merge(type, quantity, Integer::sum);
        return this;
    }

    /** Δημιουργεί την HELD κράτηση πρακτορείου, ή την απορρίπτει αν αποτύχει κάποια δέσμευση. */
    @Override
    public Booking build() {
        requireSailing();
        if (passengers.size() > BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalStateException(
                    "At most " + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " passengers per booking (BR-03)");
        }
        if (passengers.isEmpty() && seats.isEmpty() && vehicleSpaces.isEmpty()) {
            throw new IllegalStateException("A RESERVE needs at least one accommodation item");
        }
        Booking booking = Booking.forAgency(bookingCode(), sailing, agency, agencyRef, timestamp());
        try {
            for (Map.Entry<SeatCategory, Integer> e : seats) {
                booking.reserve(e.getKey(), e.getValue());
            }
            for (Map.Entry<VehicleType, Integer> e : vehicleSpaces.entrySet()) {
                booking.reserve(e.getKey(), e.getValue());
            }
        } catch (RuntimeException e) {
            booking.discard();
            throw e;
        }
        return addParts(booking);
    }
}
