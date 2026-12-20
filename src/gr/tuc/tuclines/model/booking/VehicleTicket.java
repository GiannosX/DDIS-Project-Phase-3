package gr.tuc.tuclines.model.booking;

/** [Lab 6 — Factory] Car ticket. It needs a plate number. Created only by {@link TicketFactory}. */
public class VehicleTicket extends Ticket {

    public VehicleTicket(String number, Vehicle vehicle) {
        super(number, vehicle);
    }

    @Override
    public String category() {
        return "Car";
    }
}
