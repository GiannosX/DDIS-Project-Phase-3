package gr.tuc.tuclines.model.booking;

import gr.tuc.tuclines.model.fleet.Cabin;

/** [Lab 6 — Factory] Εισιτήριο επιβάτη σε καμπίνα με 2 ή 4 κλίνες (FR-BK-08). Δημιουργείται μόνο από το {@link TicketFactory}. */
public class CabinTicket extends Ticket {

    private final int beds;

    /** Constructor εισιτηρίου καμπίνας. */
    public CabinTicket(String number, Passenger passenger, int beds) {
        super(number, passenger);
        this.beds = beds;
    }

    /** Επιστρέφει τον αριθμό κλινών της καμπίνας. */
    public int getBeds() {
        return beds;
    }

    /** Η καμπίνα του επιβάτη, ή null για βρέφος χωρίς κλίνη. */
    public Cabin getCabin() {
        return getPassenger().getCabin();
    }

    @Override
    public String category() {
        return "Cabin" + beds;
    }
}
