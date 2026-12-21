package gr.tuc.tuclines.model.booking;

/** [Lab 6 — Factory] Εισιτήριο μοτοσυκλέτας (όπως στο Step 1c του εργαστηρίου). Απαιτεί πινακίδα κυκλοφορίας. Δημιουργείται μόνο από το {@link TicketFactory}. */
public class MotoTicket extends Ticket {

    /** Constructor εισιτηρίου μοτοσυκλέτας. */
    public MotoTicket(String number, Vehicle vehicle) {
        super(number, vehicle);
    }

    @Override
    public String category() {
        return "Moto";
    }
}
