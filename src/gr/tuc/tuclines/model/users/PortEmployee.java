package gr.tuc.tuclines.model.users;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * «entity» PortEmployee — port employee (FR-CHK-02). Sees only the passengers
 * of sailings that depart from the employee's port (NFR-08).
 */
public class PortEmployee extends User {

    private final String employeeNumber;
    /** PortEmployee 0..* — works at — 1 Port */
    private Port port;

    public PortEmployee(String fullName, String email, String plainPassword, String employeeNumber, Port port) {
        super(fullName, email, plainPassword);
        this.employeeNumber = Objects.requireNonNull(employeeNumber, "employeeNumber");
        this.port = Objects.requireNonNull(port, "port");
    }

    public void checkInPassenger(Passenger passenger) {
        requireOwnPort(passenger.getBooking().getSailing());
        passenger.checkIn();
    }

    public void checkInVehicle(Vehicle vehicle, LocalDateTime now) {
        requireOwnPort(vehicle.getBooking().getSailing());
        vehicle.checkIn(now);
    }

    /** The passengers of the paid bookings of the sailing. */
    public List<Passenger> getPassengerList(Sailing sailing) {
        requireOwnPort(sailing);
        return sailing.getBookings().stream()
                .filter(b -> b.getStatus() == BookingStatus.PAID)
                .flatMap(b -> b.getPassengers().stream())
                .collect(Collectors.toList());
    }

    private void requireOwnPort(Sailing sailing) {
        if (sailing.getRoute().getDeparturePort() != port) {
            throw new SecurityException("Sailing " + sailing.getId() + " does not depart from port " + port.getCode());
        }
    }

    public String getEmployeeNumber() { return employeeNumber; }
    public Port getPort() { return port; }
    public void setPort(Port port) { this.port = Objects.requireNonNull(port); }
}
