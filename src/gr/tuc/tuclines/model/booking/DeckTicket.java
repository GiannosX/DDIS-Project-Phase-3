package gr.tuc.tuclines.model.booking;

/** [Lab 5 — Factory] Deck ticket: the deck fare of the route. Created only by {@link TicketFactory}. */
public class DeckTicket extends Ticket {

    public DeckTicket(String number, Passenger passenger) {
        super(number, passenger);
    }

    @Override
    public String category() {
        return "Deck";
    }
}
