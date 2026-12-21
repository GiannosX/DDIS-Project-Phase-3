
package gr.tuc.tuclines.controller.simulation;

import java.io.FileInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.weather.MeteoSubAdapter;
import gr.tuc.tuclines.integration.weather.WeatherBulletin;
import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * Κλάση δοκιμών για τη λήψη δελτίων καιρού και την αντικατάσταση προγνώσεων στο {@link SimulationEngine}.
 */
public class SimulationWeatherTest {

    /** Εκτελεί έλεγχο λήψης δελτίων μέσω {@link WeatherService} και αντικατάστασης παλαιότερου δελτίου. */
    public static void main(String[] args) throws Exception {

        Properties config = new Properties();

        try (FileInputStream in =
                new FileInputStream("config/app.properties")) {

            config.load(in);
        }

        NetDataManager gateway = new NetDataManager(
                config.getProperty("api.key"), 5, 3);

        Port pir = new Port("PIR", "Piraeus");
        Port her = new Port("HER", "Heraklion");

        Map<String, Port> ports = Map.of(
                "PIR", pir,
                "HER", her);

        WeatherService weather =
                new MeteoSubAdapter(gateway, ports::get);

        Ship ship = new Ship(
                "TEST", "Test Ship",
                200, 100, 50, 20, 10, 0);

        LocalDateTime departure =
                LocalDateTime.of(2026, 12, 2, 20, 0);

        Sailing sailing = new Sailing(
                "S1",
                new Route(pir, her, 480),
                ship, null, departure);

        SimulationEngine engine = new SimulationEngine(
                weather, List.of(sailing));

        LocalDateTime start =
                LocalDateTime.of(2026, 12, 2, 5, 0);

        engine.start(start, start.plusHours(1));
        engine.runToEnd();

        check("Piraeus bulletin received",
                pir.getWeatherReports().size() == 1);

        check("Heraklion bulletin received",
                her.getWeatherReports().size() == 1);

        check("Piraeus forecast is 8 Bf",
                pir.maxForecastBf(departure) == 8);

        check("Simulation clock correct",
                SimulationClock.getInstance().now()
                        .equals(start.plusHours(1)));

        // Τοπική δοκιμή αντικατάστασης δελτίου.

        LocalDateTime replacementTime = start.plusHours(2);

        WeatherBulletin replacement = new WeatherBulletin(
                "TEST-REPLACEMENT",
                pir,
                replacementTime,
                departure.minusHours(2),
                departure.plusHours(3),
                4,
                false,
                "DEV-W01");

        WeatherService replacementService = (from, to) ->
                List.of(replacement);

        SimulationEngine replacementEngine =
                new SimulationEngine(
                        replacementService, List.of(sailing));

        replacementEngine.start(
                start.plusHours(1),
                replacementTime);

        replacementEngine.runToEnd();

        check("Old bulletin removed",
                pir.getWeatherReports().stream()
                        .noneMatch(r -> r.getBulletinId()
                                .equals("DEV-W01")));

        check("New forecast is 4 Bf",
                pir.maxForecastBf(departure) == 4);

        System.out.println("-----------------------------");
        System.out.println("ALL SIMULATION WEATHER TESTS PASSED");
    }

    private static void check(
            String name, boolean condition) {

        if (!condition) {
            throw new AssertionError("FAILED: " + name);
        }

        System.out.println("PASS: " + name);
    }
}
