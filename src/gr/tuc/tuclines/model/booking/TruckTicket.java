package gr.tuc.tuclines.model.booking;

/** [Lab 6 — Factory] Εισιτήριο φορτηγού. Απαιτεί πινακίδα κυκλοφορίας. Δημιουργείται μόνο από το {@link TicketFactory}. */
public class TruckTicket extends Ticket {

    /** Constructor εισιτηρίου φορτηγού. */
    public TruckTicket(String number, Vehicle vehicle) {
        super(number, vehicle);
    }

    @Override
    public String category() {
        return "Truck";
    }
}
