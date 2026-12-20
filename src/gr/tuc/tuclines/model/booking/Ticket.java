package gr.tuc.tuclines.model.booking;

import java.util.Objects;

import gr.tuc.tuclines.model.policy.BusinessRules;

/** «entity» Ticket — ηλεκτρονικό εισιτήριο επιβάτη ή οχήματος (FR-BK-09). */
public class Ticket {

    private final String number;
    private final double fare;
    private final double discount;
    private final double fee;
    private TicketStatus status = TicketStatus.ISSUED;

    /** Ticket 0..1 — issued for — 0..1 Passenger (ή Vehicle, ποτέ και τα δύο). */
    private final Passenger passenger;
    private final Vehicle vehicle;

    private Ticket(String number, double fare, double discount, double fee, Passenger passenger, Vehicle vehicle) {
        this.number = Objects.requireNonNull(number, "number");
        if (fare < 0 || discount < 0 || discount > fare || fee < 0) {
            throw new IllegalArgumentException("Άκυρα ποσά εισιτηρίου " + number);
        }
        this.fare = fare;
        this.discount = discount;
        this.fee = fee;
        this.passenger = passenger;
        this.vehicle = vehicle;
    }

    public static Ticket forPassenger(String number, Passenger passenger) {
        double base = passenger.baseFare();
        double discount = BusinessRules.round2(base - passenger.calculateFare());
        return new Ticket(number, base, discount, passenger.fee(), Objects.requireNonNull(passenger), null);
    }

    public static Ticket forVehicle(String number, Vehicle vehicle) {
        return new Ticket(number, vehicle.calculateFare(), 0.0, BusinessRules.TICKET_FEE, null, Objects.requireNonNull(vehicle));
    }

    public double finalPrice() {
        return BusinessRules.round2(fare - discount + fee);
    }

    public void cancel() {
        if (status == TicketStatus.CANCELLED) {
            throw new IllegalStateException("Το εισιτήριο " + number + " είναι ήδη ακυρωμένο");
        }
        status = TicketStatus.CANCELLED;
    }

    public void markUsed() {
        if (status != TicketStatus.ISSUED) {
            throw new IllegalStateException("Το εισιτήριο " + number + " δεν είναι ενεργό");
        }
        status = TicketStatus.USED;
    }

    public String getNumber() { return number; }
    public double getFare() { return fare; }
    public double getDiscount() { return discount; }
    public double getFee() { return fee; }
    public TicketStatus getStatus() { return status; }
    public Passenger getPassenger() { return passenger; }
    public Vehicle getVehicle() { return vehicle; }
}
