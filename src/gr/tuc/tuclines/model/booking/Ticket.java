package gr.tuc.tuclines.model.booking;

import java.util.Objects;

import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «entity» Ticket — e-ticket επιβάτη ή οχήματος (FR-BK-09).
 * [Lab 6 — Factory] Όπως η {@code lab.tuclines.model.Ticket}: κάθε κατηγορία αποτελεί υποκλάση
 * (DeckTicket, SeatTicket, CabinTicket, VehicleTicket, MotoTicket, TruckTicket), και μόνο το
 * {@link TicketFactory} επιλέγει ποια θα δημιουργηθεί. Η τιμή προέρχεται από τον πίνακα ναύλων του δρομολογίου.
 */
public abstract class Ticket {

    private final String number;
    private double fare;
    private double discount;
    private double fee;
    private TicketStatus status = TicketStatus.ISSUED;

    /** Ticket 0..1 — εκδίδεται για — 0..1 Passenger (ή Vehicle, ποτέ και τα δύο). */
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

    /** Εισιτήριο επιβάτη: ναύλος πριν τις εκπτώσεις, έκπτωση και τέλος έκδοσης (BR-01, BR-02). */
    protected Ticket(String number, Passenger passenger) {
        this(number, Objects.requireNonNull(passenger, "passenger").baseFare(),
                BusinessRules.round2(passenger.baseFare() - passenger.calculateFare()),
                passenger.fee(), passenger, null);
    }

    /** Εισιτήριο οχήματος: δεν ισχύουν εκπτώσεις για οχήματα (BR-01). */
    protected Ticket(String number, Vehicle vehicle) {
        this(number, Objects.requireNonNull(vehicle, "vehicle").calculateFare(), 0.0,
                BusinessRules.TICKET_FEE, null, vehicle);
    }

    /** Το όνομα της κατηγορίας, όπως εκτυπώνεται στο εισιτήριο (π.χ. "Deck"). */
    public abstract String category();

    /** Υπολογίζει την τελική τιμή του εισιτηρίου (ναύλος - έκπτωση + τέλος). */
    public double finalPrice() {
        return BusinessRules.round2(fare - discount + fee);
    }

    /** Ακυρώνει το εισιτήριο. */
    public void cancel() {
        if (status == TicketStatus.CANCELLED) {
            throw new IllegalStateException("Ticket " + number + " is already cancelled");
        }
        status = TicketStatus.CANCELLED;
    }

    /** Σημειώνει το εισιτήριο ως χρησιμοποιημένο κατά την επιβίβαση. */
    public void markUsed() {
        if (status != TicketStatus.ISSUED) {
            throw new IllegalStateException("Ticket " + number + " is not active");
        }
        status = TicketStatus.USED;
    }

    /**
     * [Lab 7 — DAO] Καλείται από την {@link Booking#restoreTicket}: τα ποσά όπως ίσχυαν κατά την
     * έκδοση του εισιτηρίου. Οι ναύλοι του δρομολογίου ενδέχεται να έχουν αλλάξει έκτοτε.
     */
    void restore(double fare, double discount, double fee, TicketStatus status) {
        this.fare = fare;
        this.discount = discount;
        this.fee = fee;
        this.status = Objects.requireNonNull(status, "status");
    }

    // Getters εισιτηρίου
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
