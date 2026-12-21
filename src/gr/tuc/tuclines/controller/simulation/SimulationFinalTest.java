
package gr.tuc.tuclines.controller.simulation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import gr.tuc.tuclines.controller.payment.PaymentController;
import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.weather.WeatherReport;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * Τελική κλάση δοκιμών για τον έλεγχο της σειράς εκτέλεσης βημάτων και της διαχείρισης σφαλμάτων του {@link SimulationEngine}.
 */
public class SimulationFinalTest {

    /** Εκτελεί ελέγχους σειράς εκτέλεσης hooks, ειδοποιήσεων, επιστροφών, observer και αποτυχίας καιρού. */
    public static void main(String[] args) {

        List<String> order = new ArrayList<>();

        LocalDateTime start =
                LocalDateTime.of(2026, 12, 2, 5, 0);

        LocalDateTime end = start.plusHours(1);

        LocalDateTime departure = start.plusHours(4);

        Port pir = new Port("PIR", "Piraeus");
        Port her = new Port("HER", "Heraklion");

        Ship ship = new Ship(
                "TEST", "Test Ship",
                200, 100, 50, 20, 10, 0);

        Sailing sailing = new Sailing(
                "FINAL-S1",
                new Route(pir, her, 480),
                ship, null, departure);

        DAOFactory factory = DAOFactory.getDAOFactory();

        factory.getPortDAO().storePort(pir);
        factory.getPortDAO().storePort(her);
        factory.getSailingDAO().storeSailing(sailing);

        WeatherReport ban = new WeatherReport(
                "FINAL-BAN",
                pir,
                end,
                departure.minusHours(1),
                departure.plusHours(3),
                -1,
                true);

        WeatherService weather = (from, to) -> {

            order.add("Weather");

            return List.of(ban);
        };

        SimulationEngine.StepHooks hooks =
                new SimulationEngine.StepHooks(

                        now -> order.add("Customer holds"),

                        now -> order.add("Agency holds"),

                        (from, to) ->
                                order.add("Agency requests"),

                        (from, to) ->
                                order.add("Submit results")
                );

        PaymentController payments =
                new PaymentController() {

            @Override
            public List<FinancialTransaction> refundAll(
                    Sailing sailing,
                    LocalDateTime now) {

                order.add("Refunds");

                check("Refunds use simulation time",
                        now.equals(end));

                return List.of();
            }
        };

        NotificationService notifications =
                new NotificationService() {

            @Override
            public void notifyAgencies(
                    NotificationType type,
                    Sailing sailing,
                    String text) {

                if (type == NotificationType.CANCELLATION) {

                    order.add("Notifications");
                }
            }
        };

        SimulationEngine engine = new SimulationEngine(
                weather,
                hooks,
                payments,
                notifications);

        engine.attach(result -> {

            order.add("GUI listener");

            check("GUI received correct step",

                    result.from().equals(start)
                    && result.to().equals(end));

            check("GUI received weather report",
                    result.weatherReports() == 1);

            check("GUI received cancellation",

                    result.changes().stream()
                            .anyMatch(change ->
                                    change.cancelled()));

            check("Clock updated before GUI",

                    SimulationClock.getInstance()
                            .now().equals(end));
        });

        engine.start(start, end);

        engine.runToEnd();

        check("Sailing cancelled",

                sailing.getStatus()
                        == SailingStatus.CANCELLED);

        List<String> expected = List.of(
                "Weather",
                "Customer holds",
                "Agency holds",
                "Agency requests",
                "Refunds",
                "Notifications",
                "Submit results",
                "GUI listener");

        check("Correct execution order",
                order.equals(expected));

        System.out.println();
        System.out.println("Execution order:");

        for (String action : order) {

            System.out.println(action);
        }

        // Αποτυχία του καιρού (workflow §5): το βήμα συνεχίζει με τα τελευταία
        // γνωστά δελτία, και το επόμενο βήμα ζητά ξανά το διάστημα που χάθηκε.

        List<LocalDateTime> asked = new ArrayList<>();

        boolean[] weatherDown = {true};

        SimulationEngine failingEngine =
                new SimulationEngine(

                        (from, to) -> {

                            asked.add(from);

                            if (weatherDown[0]) {

                                throw new IllegalStateException(
                                        "Simulated weather failure");
                            }

                            return List.of();
                        },

                        List.of());

        List<SimulationEngine.StepResult> results = new ArrayList<>();

        failingEngine.attach(results::add);

        failingEngine.start(start, start.plusHours(2));

        boolean failureDetected = false;

        try {

            failingEngine.step();

        } catch (IllegalStateException e) {

            failureDetected = true;
        }

        check("Weather failure does not stop the step", !failureDetected);

        check("Clock moved after the step",

                SimulationClock.getInstance()
                        .now().equals(start.plusHours(1)));

        check("The step says the weather was missing",

                !results.get(0).weatherAvailable());

        weatherDown[0] = false;

        failingEngine.step();

        check("The next step asks again from the last success",

                asked.get(asked.size() - 1).equals(start)
                && results.get(1).weatherAvailable());

        System.out.println("-----------------------------");

        System.out.println("ALL FINAL TESTS PASSED");
    }

    private static void check(
            String name, boolean condition) {

        if (!condition) {

            throw new AssertionError(
                    "FAILED: " + name);
        }

        System.out.println("PASS: " + name);
    }
}
