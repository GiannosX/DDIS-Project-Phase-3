package gr.tuc.tuclines.model.booking;

/**
 * [Lab 6 — Factory] Όπως η {@code lab.tuclines.model.TicketFactory}: το ΜΟΝΑΔΙΚΟ σημείο του προγράμματος
 * που αποφασίζει ποια υποκλάση του {@link Ticket} αντιστοιχεί σε κάθε κατηγορία (FR-BK-09).
 * <p>
 * Ο client ({@link Booking#confirmPayment}) ζητά «ένα εισιτήριο για αυτόν τον επιβάτη / όχημα»
 * και λαμβάνει ένα Ticket, χωρίς να γνωρίζει τις υποκλάσεις. Νέα κατηγορία προστίθεται μόνο εδώ
 * (και στη νέα της κλάση), όπως το MotoTicket στο Step 1c του εργαστηρίου.
 */
public class TicketFactory {

    /** E-ticket επιβάτη, ανάλογα με την κατηγορία διαμονής. */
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

    /** E-ticket οχήματος, ανάλογα με τον τύπο οχήματος. */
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
