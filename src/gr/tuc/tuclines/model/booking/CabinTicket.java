package gr.tuc.tuclines.model.booking;

import gr.tuc.tuclines.model.fleet.Cabin;

/** [Lab 6 — Factory] Ticket of a passenger in a cabin with 2 or 4 beds (FR-BK-08). Created only by {@link TicketFactory}. */
public class CabinTicket extends Ticket {

    private final int beds;

    public CabinTicket(String number, Passenger passenger, int beds) {
        super(number, passenger);
        this.beds = beds;
    }

    public int getBeds() {
        return beds;
    }

    /** The cabin of the passenger, or null for an infant without a bed. */
    public Cabin getCabin() {
        return getPassenger().getCabin();
    }

    @Override
    public String category() {
        return "Cabin" + beds;
    }
}
