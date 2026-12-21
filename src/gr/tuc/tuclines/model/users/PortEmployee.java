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
 * «entity» PortEmployee — υπάλληλος λιμένα (FR-CHK-02). Βλέπει μόνο τους επιβάτες
 * των δρομολογίων που αναχωρούν από το λιμάνι εργασίας του (NFR-08).
 */
public class PortEmployee extends User {

    private final String employeeNumber;
    /** Συσχέτιση: PortEmployee 0..* — εργάζεται στο — 1 Port */
    private Port port;

    /** Δημιουργεί υπάλληλο λιμένα με αριθμό μητρώου και λιμάνι ευθύνης. */
    public PortEmployee(String fullName, String email, String plainPassword, String employeeNumber, Port port) {
        super(fullName, email, plainPassword);
        this.employeeNumber = Objects.requireNonNull(employeeNumber, "employeeNumber");
        this.port = Objects.requireNonNull(port, "port");
    }

    /** Πραγματοποιεί check-in επιβάτη, εφόσον το δρομολόγιο αναχωρεί από το λιμάνι του υπαλλήλου. */
    public void checkInPassenger(Passenger passenger) {
        requireOwnPort(passenger.getBooking().getSailing());
        passenger.checkIn();
    }

    /** Πραγματοποιεί check-in οχήματος, εφόσον το δρομολόγιο αναχωρεί από το λιμάνι του υπαλλήλου. */
    public void checkInVehicle(Vehicle vehicle, LocalDateTime now) {
        requireOwnPort(vehicle.getBooking().getSailing());
        vehicle.checkIn(now);
    }

    /** Επιστρέφει τη λίστα επιβατών των εξοφλημένων (PAID) κρατήσεων του δρομολογίου. */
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

    // Getters και setter
    public String getEmployeeNumber() { return employeeNumber; }
    public Port getPort() { return port; }
    public void setPort(Port port) { this.port = Objects.requireNonNull(port); }
}
