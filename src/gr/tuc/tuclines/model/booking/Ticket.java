package gr.tuc.tuclines.model.booking;

import java.util.Objects;

import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «entity» Ticket — e-ticket of a passenger or a vehicle (FR-BK-09).
 * [Lab 6 — Factory] Like {@code lab.tuclines.model.Ticket}: every category is a subclass
 * (DeckTicket, SeatTicket, CabinTicket, VehicleTicket, MotoTicket, TruckTicket), and only the
 * {@link TicketFactory} chooses which one. The price comes from the fare table of the route.
 */
public abstract class Ticket {

    private final String number;
    private double fare;
    private double discount;
    private double fee;
    private TicketStatus status = TicketStatus.ISSUED;

    /** Ticket 0..1 — issued for — 0..1 Passenger (or Vehicle, never both). */
    private final Passenger passenger;
    private final Vehicle vehicle;

    private Ticket(String number, double fare, double discount, double fee, Passenger passenger, Vehicle vehicle) {
        this.number = Objects.requireNonNull(number, "number");
        if (fare < 0 || discount < 0 || discount > fare || fee < 0) {
            throw new IllegalArgumentException("Invalid amounts for ticket " + number);
        }
        this.fare = fare;
        this.discount = discount;
        this.fee = fee;
        this.passenger = passenger;
        this.vehicle = vehicle;
    }

    /** Ticket of a passenger: fare before discounts, the discount, and the fee (BR-01, BR-02). */
    protected Ticket(String number, Passenger passenger) {
        this(number, Objects.requireNonNull(passenger, "passenger").baseFare(),
                BusinessRules.round2(passenger.baseFare() - passenger.calculateFare()),
                passenger.fee(), passenger, null);
    }

    /** Ticket of a vehicle: no discounts for vehicles (BR-01). */
    protected Ticket(String number, Vehicle vehicle) {
        this(number, Objects.requireNonNull(vehicle, "vehicle").calculateFare(), 0.0,
                BusinessRules.TICKET_FEE, null, vehicle);
    }

    /** The name of the category, as printed on the ticket (e.g. "Deck"). */
    public abstract String category();

    public double finalPrice() {
        return BusinessRules.round2(fare - discount + fee);
    }

    public void cancel() {
        if (status == TicketStatus.CANCELLED) {
            throw new IllegalStateException("Ticket " + number + " is already cancelled");
        }
        status = TicketStatus.CANCELLED;
    }

    public void markUsed() {
        if (status != TicketStatus.ISSUED) {
            throw new IllegalStateException("Ticket " + number + " is not active");
        }
        status = TicketStatus.USED;
    }

    /**
     * [Lab 7 — DAO] Called by {@link Booking#restoreTicket}: the amounts as they were when the
     * ticket was issued. The fares of the route may have changed since then.
     */
    void restore(double fare, double discount, double fee, TicketStatus status) {
        this.fare = fare;
        this.discount = discount;
        this.fee = fee;
        this.status = Objects.requireNonNull(status, "status");
    }

    public String getNumber() { return number; }
    public double getFare() { return fare; }
    public double getDiscount() { return discount; }
    public double getFee() { return fee; }
    public TicketStatus getStatus() { return status; }
    public Passenger getPassenger() { return passenger; }
    public Vehicle getVehicle() { return vehicle; }

    @Override
    public String toString() {
        String holder = passenger != null ? passenger.getFullName() : vehicle.getLicensePlate();
        return number + " " + category() + " " + holder + " " + finalPrice() + " EUR [" + status + "]";
    }
}
