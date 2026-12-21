
package gr.tuc.tuclines.controller.simulation;

import java.io.FileInputStream;
import java.time.LocalDateTime;
import java.util.Properties;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.weather.MeteoSubAdapter;
import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.SailingDAO;
import gr.tuc.tuclines.persistence.dao.PortDAO;

/**
 * Κλάση δοκιμών για τη συνεργασία της προσομοίωσης ({@link SimulationEngine}) με τα DAOs και τον καιρό.
 */
public class SimulationDAOTest {

    /** Εκτελεί το σενάριο φόρτωσης/αποθήκευσης δρομολογίων και δελτίων καιρού μέσω DAOs. */
    public static void main(String[] args) throws Exception {

        Properties config = new Properties();

        try (FileInputStream in =
                new FileInputStream("config/app.properties")) {

            config.load(in);
        }

        NetDataManager gateway = new NetDataManager(
                config.getProperty("api.key"), 5, 3);

        DAOFactory factory = DAOFactory.getDAOFactory();

        SailingDAO sailingDAO = factory.getSailingDAO();

        PortDAO portDAO = factory.getPortDAO();

        Port pir = new Port("PIR", "Piraeus");
        Port her = new Port("HER", "Heraklion");

        portDAO.storePort(pir);
        portDAO.storePort(her);

        Ship ship = new Ship(
                "TEST", "Test Ship",
                200, 100, 50, 20, 10, 0);

        LocalDateTime departure =
                LocalDateTime.of(2026, 12, 2, 9, 0);

        Sailing sailing = new Sailing(
                "DAO-TEST-S1",
                new Route(pir, her, 480),
                ship, null, departure);

        sailingDAO.storeSailing(sailing);

        check("Sailing stored in DAO",
                sailingDAO.loadSailing("DAO-TEST-S1") != null);

        check("Port stored in DAO",
                portDAO.loadPort("PIR") == pir);

        WeatherService weather =
                new MeteoSubAdapter(gateway);

        SimulationEngine engine =
                new SimulationEngine(weather);

        LocalDateTime start =
                LocalDateTime.of(2026, 12, 2, 5, 0);

        engine.start(start, start.plusHours(1));

        engine.runToEnd();

        Sailing updated = sailingDAO.loadSailing("DAO-TEST-S1");

        check("Sailing loaded by simulation",
                updated != null);

        check("Check-in opened through DAO",
                updated.getStatus()
                        == SailingStatus.CHECK_IN_OPEN);

        check("Piraeus weather stored",
                portDAO.loadPort("PIR")
                        .getWeatherReports().size() == 1);

        check("Heraklion weather stored",
                portDAO.loadPort("HER")
                        .getWeatherReports().size() == 1);

        check("Simulation clock correct",
                SimulationClock.getInstance().now()
                        .equals(start.plusHours(1)));

        System.out.println("-----------------------------");
        System.out.println("ALL DAO TESTS PASSED");
    }

    private static void check(
            String name, boolean condition) {

        if (!condition) {
            throw new AssertionError("FAILED: " + name);
        }

        System.out.println("PASS: " + name);
    }
}
