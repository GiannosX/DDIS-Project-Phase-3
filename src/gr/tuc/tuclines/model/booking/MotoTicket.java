package gr.tuc.tuclines.model.booking;

/** [Lab 5 — Factory] Motorcycle ticket (like Step 1c of the lab). It needs a plate number. Created only by {@link TicketFactory}. */
public class MotoTicket extends Ticket {

    public MotoTicket(String number, Vehicle vehicle) {
        super(number, vehicle);
    }

    @Override
    public String category() {
        return "Moto";
    }
}
