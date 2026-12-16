package gr.tuc.tuclines.model.booking;

/** [Lab 5 — Factory] Truck ticket. It needs a plate number. Created only by {@link TicketFactory}. */
public class TruckTicket extends Ticket {

    public TruckTicket(String number, Vehicle vehicle) {
        super(number, vehicle);
    }

    @Override
    public String category() {
        return "Truck";
    }
}
