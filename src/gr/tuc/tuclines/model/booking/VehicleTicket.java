package gr.tuc.tuclines.model.booking;

/** [Lab 6 — Factory] Εισιτήριο αυτοκινήτου. Απαιτεί πινακίδα κυκλοφορίας. Δημιουργείται μόνο από το {@link TicketFactory}. */
public class VehicleTicket extends Ticket {

    /** Constructor εισιτηρίου αυτοκινήτου. */
    public VehicleTicket(String number, Vehicle vehicle) {
        super(number, vehicle);
    }

    @Override
    public String category() {
        return "Car";
    }
}
