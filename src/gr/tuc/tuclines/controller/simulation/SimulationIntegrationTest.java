
package gr.tuc.tuclines.controller.simulation;

import java.time.LocalDateTime;
import java.util.List;

import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.weather.WeatherReport;

/**
 * Κλάση δοκιμών ολοκλήρωσης του {@link SimulationEngine} με απαγορευτικό απόπλου και check-in.
 */
public class SimulationIntegrationTest {

    /** Εκτελεί σενάριο πλήρους κύκλου ζωής δρομολογίου με καθυστέρηση λόγω καιρού και αποκατάσταση κατάστασης. */
    public static void main(String[] args) {

        LocalDateTime departure =
                LocalDateTime.of(2027, 7, 6, 15, 0);

        Port p1 = new Port("CHQ", "Chania");
        Port p2 = new Port("PIR", "Piraeus");

        Ship ship = new Ship(
                "TEST", "Test Ship",
                200, 100, 50, 20, 10, 0);

        Route route = new Route(p1, p2, 480);

        Sailing sailing = new Sailing(
                "S1", route, ship, null, departure);

        // Απαγορευτικό που εκδίδεται στις 14:00
        // και παραμένει μέχρι τις 17:00.

        WeatherReport ban = new WeatherReport(
                "BAN-001",
                p1,
                departure.minusHours(1),
                departure.minusHours(1),
                departure.plusHours(2),
                -1,
                true);

        // Προσωρινή υπηρεσία καιρού για offline testing.

        WeatherService fakeWeather = (from, to) -> {

            if (ban.getReceivedAt().isAfter(from)
                    && !ban.getReceivedAt().isAfter(to)) {

                return List.of(ban);
            }

            return List.of();
        };

        SimulationEngine engine = new SimulationEngine(
                fakeWeather, List.of(sailing));

        engine.start(
                departure.minusHours(4),
                departure.plusHours(10));

        // 12:00 - Άνοιγμα check-in.

        engine.step();

        check("Check-in opened",
                sailing.getStatus()
                        == SailingStatus.CHECK_IN_OPEN);

        // 13:00 - Κανονική λειτουργία.

        engine.step();

        // 14:00 - Λήψη απαγορευτικού.

        engine.step();

        check("Weather delay",
                sailing.getStatus()
                        == SailingStatus.DELAYED);

        check("Delay is 120 minutes",
                sailing.delayMinutes() == 120);

        // 15:00, 16:00, 17:00.

        engine.step();
        engine.step();
        engine.step();

        check("Sailing departed after ban",
                sailing.getStatus()
                        == SailingStatus.DEPARTED);

        // Συνέχεια μέχρι την άφιξη στις 01:00.

        engine.runToEnd();

        check("Sailing completed",
                sailing.getStatus()
                        == SailingStatus.COMPLETED);

        check("Final clock time",
                SimulationClock.getInstance().now()
                        .equals(departure.plusHours(10)));

        System.out.println("-----------------------------");
        System.out.println("ALL INTEGRATION TESTS PASSED");
    }

    private static void check(
            String name, boolean condition) {

        if (!condition) {

            throw new AssertionError("FAILED: " + name);
        }

        System.out.println("PASS: " + name);
    }
}
