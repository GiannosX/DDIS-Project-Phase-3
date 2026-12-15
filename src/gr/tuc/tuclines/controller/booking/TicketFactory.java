package gr.tuc.tuclines.controller.booking;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Ticket;
import gr.tuc.tuclines.model.booking.Vehicle;

/**
 * «control» Factory: έκδοση εισιτηρίων ανά κατηγορία (FR-BK-09).
 */
public class TicketFactory {

    public static Ticket createPassengerTicket(String ticketNumber, Passenger passenger) {
        Objects.requireNonNull(ticketNumber, "ticketNumber");
        Objects.requireNonNull(passenger, "passenger");
        return Ticket.forPassenger(ticketNumber, passenger);
    }

    public static Ticket createVehicleTicket(String ticketNumber, Vehicle vehicle) {
        Objects.requireNonNull(ticketNumber, "ticketNumber");
        Objects.requireNonNull(vehicle, "vehicle");
        return Ticket.forVehicle(ticketNumber, vehicle);
    }

    public static List<Ticket> createForBooking(Booking booking) {
        Objects.requireNonNull(booking, "booking");
        List<Ticket> issued = new ArrayList<>();
        List<Passenger> passengers = booking.getPassengers();
        for (int i = 0; i < passengers.size(); i++) {
            issued.add(createPassengerTicket(booking.getCode() + "-P" + (i + 1), passengers.get(i)));
        }
        List<Vehicle> vehicles = booking.getVehicles();
        for (int i = 0; i < vehicles.size(); i++) {
            issued.add(createVehicleTicket(booking.getCode() + "-V" + (i + 1), vehicles.get(i)));
        }
        return issued;
    }
}