
package gr.tuc.tuclines.controller.operations;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.weather.WeatherReport;

/**
 * Κλάση δοκιμών για τον έλεγχο των κανόνων καιρού από το {@link WeatherPolicyEngine}.
 */
public class WeatherPolicyEngineTest {

    private static final LocalDateTime DEPARTURE =
            LocalDateTime.of(2027, 7, 6, 15, 0);

    /** Εκτελεί τα σενάρια προειδοποιήσεων, απαγορευτικού απόπλου, καθυστερήσεων και ακυρώσεων. */
    public static void main(String[] args) {

        WeatherPolicyEngine engine = new WeatherPolicyEngine();

        Ship normalShip = new Ship(
                "TEST", "Test Ship",
                200, 100, 50, 20, 10, 0);

        Ship aradaina = new Ship(
                "ARA", "Aradaina",
                100, 50, 20, 10, 5, 7);

        // TEST 1: Κανονικές καιρικές συνθήκες.

        Port p1 = new Port("CHQ", "Chania");
        Port p2 = new Port("PIR", "Piraeus");

        Sailing s1 = new Sailing(
                "S1", new Route(p1, p2, 480),
                normalShip, null, DEPARTURE);

        engine.evaluate(s1, DEPARTURE.minusHours(1));

        check("Normal weather",
                s1.getStatus() == SailingStatus.SCHEDULED);

        // TEST 2: Προειδοποίηση στα 8 μποφόρ.

        p1.addWeatherReport(new WeatherReport(
                "W1", p1,
                DEPARTURE.minusHours(2),
                DEPARTURE.minusHours(1),
                DEPARTURE.plusHours(1),
                8, false));

        WeatherPolicyEngine.Result result =
                engine.evaluate(s1, DEPARTURE.minusHours(1));

        check("8 Bf warning", result.warning());

        result = engine.evaluate(
                s1, DEPARTURE.minusMinutes(30));

        check("No duplicate warning", !result.warning());

        // TEST 3: Ακύρωση Αράδαινας στα 7 μποφόρ.

        Port p3 = new Port("CHQ", "Chania");

        Sailing s2 = new Sailing(
                "S2", new Route(p3, p2, 480),
                aradaina, null, DEPARTURE);

        p3.addWeatherReport(new WeatherReport(
                "W2", p3,
                DEPARTURE.minusHours(2),
                DEPARTURE.minusHours(1),
                DEPARTURE.plusHours(1),
                7, false));

        result = engine.evaluate(
                s2, DEPARTURE.minusHours(1));

        check("Aradaina cancellation",
                result.cancelledNow()
                && s2.getStatus() == SailingStatus.CANCELLED);

        // TEST 4: Απαγορευτικό και καθυστέρηση 120 λεπτών.

        Port p4 = new Port("CHQ", "Chania");

        Sailing s3 = new Sailing(
                "S3", new Route(p4, p2, 480),
                normalShip, null, DEPARTURE);

        s3.openCheckIn();

        p4.addWeatherReport(new WeatherReport(
                "W3", p4,
                DEPARTURE.minusHours(1),
                DEPARTURE.minusHours(1),
                DEPARTURE.plusHours(2),
                -1, true));

        result = engine.evaluate(s3, DEPARTURE);

        check("Sailing ban",
                s3.getStatus() == SailingStatus.DELAYED);

        check("120 minutes delay",
                s3.delayMinutes() == 120);

        check("Full refund eligibility",
                result.freeCancellationAllowed());

        // TEST 5: Λήξη απαγορευτικού και History State.

        engine.evaluate(s3, DEPARTURE.plusHours(2));

        check("History state restored",
                s3.getStatus() == SailingStatus.CHECK_IN_OPEN);

        // TEST 6: Ακύρωση με καθυστέρηση 180 λεπτών.

        Port p5 = new Port("CHQ", "Chania");

        Sailing s4 = new Sailing(
                "S4", new Route(p5, p2, 480),
                normalShip, null, DEPARTURE);

        p5.addWeatherReport(new WeatherReport(
                "W4", p5,
                DEPARTURE.minusHours(1),
                DEPARTURE.minusHours(1),
                DEPARTURE.plusHours(3),
                -1, true));

        result = engine.evaluate(s4, DEPARTURE);

        check("180 minutes cancellation",
                result.cancelledNow()
                && s4.getStatus() == SailingStatus.CANCELLED);

        System.out.println("-----------------------------");
        System.out.println("ALL WEATHER TESTS PASSED");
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
