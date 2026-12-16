package gr.tuc.tuclines.controller.booking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.Customer;

/**
 * «control» Builder: σύνθεση κράτησης βήμα-βήμα με έλεγχο BR-03.
 */
public class BookingBuilder {

    private String code;
    private Sailing sailing;
    private Customer customer;
    private Agency agency;
    private String agencyRef;
    private SalesChannel salesChannel = SalesChannel.WEB;
    private PromoCode promoCode;
    private LocalDateTime now;

    private final List<Passenger> passengers = new ArrayList<>();
    private final Map<Passenger, Cabin> cabinAssignments = new LinkedHashMap<>();
    private final List<Vehicle> vehicles = new ArrayList<>();

    public BookingBuilder withCode(String code) {
        this.code = code;
        return this;
    }

    public BookingBuilder forSailing(Sailing sailing) {
        this.sailing = sailing;
        return this;
    }

    public BookingBuilder forCustomer(Customer customer, SalesChannel channel) {
        this.customer = customer;
        this.salesChannel = channel;
        this.agency = null;
        this.agencyRef = null;
        return this;
    }

    public BookingBuilder forAgency(Agency agency, String agencyRef) {
        this.agency = agency;
        this.agencyRef = agencyRef;
        this.salesChannel = SalesChannel.AGENCY;
        this.customer = null;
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

    public BookingBuilder addPassenger(Passenger passenger) {
        Objects.requireNonNull(passenger, "passenger");
        this.passengers.add(passenger);
        return this;
    }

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

    public Booking build() {
        if (sailing == null) {
            throw new IllegalStateException("Απαιτείται δρομολόγιο (sailing)");
        }
        if (passengers.isEmpty() || passengers.size() > BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalStateException(
                    "Η κράτηση πρέπει να έχει 1 έως " + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " επιβάτες (BR-03)");
        }

        String bookingCode = (code != null && !code.isBlank())
                ? code
                : "BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime timestamp = (now != null) ? now : LocalDateTime.now();

        Booking booking = (agency != null)
                ? Booking.forAgency(bookingCode, sailing, agency, agencyRef, timestamp)
                : Booking.forCustomer(bookingCode, sailing, customer, salesChannel, timestamp);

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
    }
}