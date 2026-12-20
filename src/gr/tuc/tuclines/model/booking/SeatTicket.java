package gr.tuc.tuclines.model.booking;

/** [Lab 6 — Factory] Numbered seat ticket. Created only by {@link TicketFactory}. */
public class SeatTicket extends Ticket {

    public SeatTicket(String number, Passenger passenger) {
        super(number, passenger);
    }

    @Override
    public String category() {
        return "Seat";
    }
}
