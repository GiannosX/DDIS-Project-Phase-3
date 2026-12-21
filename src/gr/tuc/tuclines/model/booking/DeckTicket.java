package gr.tuc.tuclines.model.booking;

/** [Lab 6 — Factory] Εισιτήριο καταστρώματος: ο ναύλος καταστρώματος του δρομολογίου. Δημιουργείται μόνο από το {@link TicketFactory}. */
public class DeckTicket extends Ticket {

    /** Constructor εισιτηρίου καταστρώματος. */
    public DeckTicket(String number, Passenger passenger) {
        super(number, passenger);
    }

    @Override
    public String category() {
        return "Deck";
    }
}
