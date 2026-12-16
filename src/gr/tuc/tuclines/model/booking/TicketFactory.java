package gr.tuc.tuclines.model.booking;

/**
 * [Lab 5 — Factory] Like {@code lab.tuclines.model.TicketFactory}: the ONLY place of the program
 * that decides which subclass of {@link Ticket} each category gets (FR-BK-09).
 * <p>
 * The client ({@link Booking#confirmPayment}) asks for "a ticket for this passenger / vehicle"
 * and gets a Ticket, without knowing the subclasses. A new category is added only here
 * (and in its new class), like MotoTicket in Step 1c of the lab.
 */
public class TicketFactory {

    /** E-ticket of a passenger, by accommodation category. */
    public static Ticket createTicket(String ticketNumber, Passenger passenger) {
        switch (passenger.getSeatCategory()) {
        case DECK:
            return new DeckTicket(ticketNumber, passenger);
        case SEAT:
            return new SeatTicket(ticketNumber, passenger);
        case CABIN_2:
            return new CabinTicket(ticketNumber, passenger, 2);
        case CABIN_4:
            return new CabinTicket(ticketNumber, passenger, 4);
        default:
            throw new IllegalArgumentException("Unknown accommodation category: " + passenger.getSeatCategory());
        }
    }

    /** E-ticket of a vehicle, by vehicle type. */
    public static Ticket createTicket(String ticketNumber, Vehicle vehicle) {
        switch (vehicle.getType()) {
        case CAR:
            return new VehicleTicket(ticketNumber, vehicle);
        case MOTO:
            return new MotoTicket(ticketNumber, vehicle);
        case TRUCK:
            return new TruckTicket(ticketNumber, vehicle);
        default:
            throw new IllegalArgumentException("Unknown vehicle type: " + vehicle.getType());
        }
    }
}
