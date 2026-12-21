package gr.tuc.tuclines.model.booking;

/** [Lab 6 — Factory] Εισιτήριο αριθμημένης θέσης. Δημιουργείται μόνο από το {@link TicketFactory}. */
public class SeatTicket extends Ticket {

    /** Constructor εισιτηρίου αριθμημένης θέσης. */
    public SeatTicket(String number, Passenger passenger) {
        super(number, passenger);
    }

    @Override
    public String category() {
        return "Seat";
    }
}
