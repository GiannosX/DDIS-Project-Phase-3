
package gr.tuc.tuclines.controller.operations;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.*;
import gr.tuc.tuclines.model.fleet.*;
import gr.tuc.tuclines.model.schedule.*;
import gr.tuc.tuclines.model.users.PortEmployee;

/**
 * Κλάση δοκιμών για τον έλεγχο της λειτουργίας του {@link CheckInController}.
 */
public class CheckInControllerTest {

    /** Εκτελεί τα σενάρια ελέγχου check-in, επιβίβασης και μεταβάσεων δρομολογίου. */
    public static void main(String[] args) {

        CheckInController controller =
                new CheckInController();

        LocalDateTime departure =
                LocalDateTime.of(2027, 7, 6, 15, 0);

        Port p1 = new Port("CHQ", "Chania");
        Port p2 = new Port("PIR", "Piraeus");

        Ship ship = new Ship(
                "TEST", "Test Ship",
                200, 100, 50, 20, 10, 0);

        Route route = new Route(p1, p2, 480);

        Season season = Season.of(departure.toLocalDate());

        route.setFare(new Fare(
                FareCategory.DECK, season, 40));

        route.setFare(new Fare(
                FareCategory.CAR, season, 80));

        Sailing sailing = new Sailing(
                "S1", route, ship, null, departure);

        PortEmployee employee = new PortEmployee(
                "Test Employee",
                "employee@example.com",
                "TestPassword123!",
                "EMP1", p1);

        // Δημιουργία πληρωμένης κράτησης.

        LocalDateTime bookingTime = departure.minusDays(1);

        Booking booking = Booking.forCustomer(
                "B1", sailing, null,
                SalesChannel.BOOKING_OFFICE, bookingTime);

        Passenger passenger = new Passenger(
                "Test Passenger", "TEST123",
                PassengerCategory.NONE,
                SeatCategory.DECK, null, false);

        booking.addPassenger(passenger);

        Vehicle vehicle = new Vehicle(
                VehicleType.CAR, "TEST100", passenger);

        booking.addVehicle(vehicle);

        booking.confirmPayment(bookingTime);

        // TEST 1: Πριν το άνοιγμα.

        controller.update(sailing, departure.minusHours(4));

        check("Before check-in opening",
                sailing.getStatus() == SailingStatus.SCHEDULED);

        // TEST 2: Άνοιγμα 3 ώρες πριν.

        controller.update(sailing, departure.minusHours(3));

        check("Check-in opened",
                sailing.getStatus() == SailingStatus.CHECK_IN_OPEN);

        // TEST 3: Check-in οχήματος.

        controller.checkIn(
                employee, sailing, "B1-V1",
                departure.minusHours(2));

        check("Vehicle boarded", vehicle.isBoarded());

        // TEST 4: Κλείσιμο check-in οχημάτων.

        check("Vehicle check-in closed",
                !controller.isCheckInOpen(
                        sailing, departure.minusHours(1), true));

        // TEST 5: Οι επιβάτες μπορούν ακόμη να κάνουν check-in.

        check("Passenger check-in still open",
                controller.isCheckInOpen(
                        sailing, departure.minusHours(1), false));

        // TEST 6: Επιβίβαση επιβάτη.

        controller.checkIn(
                employee, sailing, "B1-P1",
                departure.minusHours(1));

        check("Passenger boarded", passenger.isBoarded());

        // TEST 7: Αποτροπή διπλής χρήσης εισιτηρίου.

        boolean duplicateRejected = false;

        try {

            controller.checkIn(
                    employee, sailing, "B1-P1",
                    departure.minusHours(1));

        } catch (IllegalStateException e) {

            duplicateRejected = true;
        }

        check("Duplicate ticket rejected", duplicateRejected);

        // TEST 8: Κλείσιμο check-in επιβατών.

        controller.update(
                sailing, departure.minusMinutes(30));

        check("Passenger check-in closed",
                sailing.getStatus() == SailingStatus.CHECK_IN_CLOSED);

        // TEST 9: Αναχώρηση.

        controller.update(sailing, departure);

        check("Sailing departed",
                sailing.getStatus() == SailingStatus.DEPARTED);

        check("Booking completed",
                booking.getStatus() == BookingStatus.COMPLETED);

        // TEST 10: Άφιξη.

        controller.update(
                sailing, departure.plusHours(8));

        check("Sailing completed",
                sailing.getStatus() == SailingStatus.COMPLETED);

        System.out.println("-----------------------------");
        System.out.println("ALL CHECK-IN TESTS PASSED");
    }

    private static void check(
            String testName, boolean condition) {

        if (!condition) {

            throw new AssertionError(
                    "FAILED: " + testName);
        }

        System.out.println("PASS: " + testName);
    }
}
