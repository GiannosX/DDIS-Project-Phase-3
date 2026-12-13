
package gr.tuc.tuclines.controller.operations;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Ticket;
import gr.tuc.tuclines.model.booking.TicketStatus;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.users.PortEmployee;

/**
 * Διαχείριση check-in και επιβίβασης.
 * FR-CHK-01..04, BR-07.
 */
public class CheckInController {

    /**
     * Ενημέρωση της κατάστασης ενός δρομολογίου
     * βάσει του εικονικού χρόνου.
     */
    public boolean update(Sailing sailing, LocalDateTime now) {

        Objects.requireNonNull(sailing);
        Objects.requireNonNull(now);

        synchronized (sailing) {

            SailingStatus previousStatus = sailing.getStatus();

            if (previousStatus == SailingStatus.CANCELLED
                    || previousStatus == SailingStatus.DELAYED
                    || previousStatus == SailingStatus.COMPLETED) {

                return false;
            }

            LocalDateTime departure =
                    sailing.getEstimatedDeparture();

            LocalDateTime checkInOpening =
                    departure.minusHours(
                            BusinessRules.CHECK_IN_OPENS_HOURS_BEFORE);

            LocalDateTime checkInClosing =
                    departure.minusMinutes(
                            BusinessRules.PASSENGER_SALES_CLOSE_MINUTES);

            // FR-CHK-01: Άνοιγμα check-in.
            if (sailing.getStatus() == SailingStatus.SCHEDULED
                    && !now.isBefore(checkInOpening)) {

                sailing.openCheckIn();
            }

            // FR-CHK-03: Κλείσιμο check-in επιβατών.
            if (sailing.getStatus() == SailingStatus.CHECK_IN_OPEN
                    && !now.isBefore(checkInClosing)) {

                sailing.closeCheckIn();
            }

            // Αναχώρηση πλοίου.
            if (sailing.getStatus() == SailingStatus.CHECK_IN_CLOSED
                    && !now.isBefore(departure)) {

                sailing.depart();

                // Ενημέρωση πληρωμένων κρατήσεων:
                // COMPLETED ή NO_SHOW.
                for (Booking booking : sailing.getBookings()) {

                    if (booking.getStatus() == BookingStatus.PAID) {

                        booking.onSailingDeparted();
                    }
                }
            }

            // Άφιξη πλοίου στον προορισμό.
            if (sailing.getStatus() == SailingStatus.DEPARTED
                    && !now.isBefore(sailing.getEstimatedArrival())) {

                sailing.complete();
            }

            return previousStatus != sailing.getStatus();
        }
    }

    /**
     * Έλεγχος αν επιτρέπεται check-in τη δεδομένη στιγμή.
     */
    public boolean isCheckInOpen(
            Sailing sailing,
            LocalDateTime now,
            boolean vehicle) {

        Objects.requireNonNull(sailing);
        Objects.requireNonNull(now);

        if (sailing.getStatus() != SailingStatus.CHECK_IN_OPEN) {
            return false;
        }

        LocalDateTime departure =
                sailing.getEstimatedDeparture();

        LocalDateTime opening =
                departure.minusHours(
                        BusinessRules.CHECK_IN_OPENS_HOURS_BEFORE);

        int closingMinutes = vehicle
                ? BusinessRules.VEHICLE_SALES_CLOSE_MINUTES
                : BusinessRules.PASSENGER_SALES_CLOSE_MINUTES;

        LocalDateTime closing =
                departure.minusMinutes(closingMinutes);

        return !now.isBefore(opening)
                && now.isBefore(closing);
    }

    /**
     * Έλεγχος εισιτηρίου και καταγραφή επιβίβασης.
     * FR-CHK-02, NFR-08.
     */
    public Ticket checkIn(
            PortEmployee employee,
            Sailing sailing,
            String ticketNumber,
            LocalDateTime now) {

        Objects.requireNonNull(employee);
        Objects.requireNonNull(sailing);
        Objects.requireNonNull(ticketNumber);
        Objects.requireNonNull(now);

        synchronized (sailing) {

            // Ο υπάλληλος εξυπηρετεί μόνο το λιμάνι του.
            if (employee.getPort()
                    != sailing.getRoute().getDeparturePort()) {

                throw new SecurityException(
                        "Employee is not authorized for this port.");
            }

            for (Booking booking : sailing.getBookings()) {

                for (Ticket ticket : booking.getTickets()) {

                    if (!ticket.getNumber().equals(ticketNumber)) {
                        continue;
                    }

                    if (booking.getStatus() != BookingStatus.PAID) {

                        throw new IllegalStateException(
                                "Booking is not paid.");
                    }

                    if (ticket.getStatus() != TicketStatus.ISSUED) {

                        throw new IllegalStateException(
                                "Ticket is cancelled or already used.");
                    }

                    boolean vehicle = ticket.getVehicle() != null;

                    if (!isCheckInOpen(sailing, now, vehicle)) {

                        throw new IllegalStateException(
                                "Check-in is not open.");
                    }

                    if (vehicle) {

                        employee.checkInVehicle(
                                ticket.getVehicle(), now);

                    } else {

                        employee.checkInPassenger(
                                ticket.getPassenger());
                    }

                    // Αποτροπή δεύτερης χρήσης εισιτηρίου.
                    ticket.markUsed();

                    return ticket;
                }
            }

            throw new IllegalArgumentException(
                    "Ticket not found for this sailing.");
        }
    }
}
