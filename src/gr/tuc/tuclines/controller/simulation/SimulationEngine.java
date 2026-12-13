
package gr.tuc.tuclines.controller.simulation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import gr.tuc.tuclines.controller.operations.CheckInController;
import gr.tuc.tuclines.controller.operations.WeatherPolicyEngine;
import gr.tuc.tuclines.controller.payment.PaymentController;
import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.integration.weather.WeatherBulletin;
import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.weather.WeatherReport;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/**
 * Κεντρικός μηχανισμός προσομοίωσης.
 * FR-SIM-01..03.
 */
public class SimulationEngine {

    private static final Duration STEP =
            Duration.ofHours(1);

    private final SimulationClock clock =
            SimulationClock.getInstance();

    private final WeatherPolicyEngine weatherPolicy =
            new WeatherPolicyEngine();

    private final CheckInController checkInController =
            new CheckInController();

    private final WeatherService weatherService;

    private final List<Sailing> sailings;

    private SailingDAO sailingDAO;

    private PaymentController paymentController;
    private NotificationService notificationService;

    private LocalDateTime last;
    private LocalDateTime end;

    private final Map<Port, Set<String>> seenBulletins =
            new HashMap<>();

    private Consumer<StepResult> stepListener =
            result -> {};

    /*
     * Συμβόλαια για τη σύνδεση με τους άλλους ρόλους.
     */

    @FunctionalInterface
    public interface TimeAction {

        void execute(LocalDateTime now) throws Exception;
    }

    @FunctionalInterface
    public interface WindowAction {

        void execute(LocalDateTime from,
                     LocalDateTime to) throws Exception;
    }

    public record StepHooks(
            TimeAction expireCustomerHolds,
            TimeAction expireAgencyHolds,
            WindowAction processAgencyRequests,
            WindowAction submitResults) {

        public StepHooks {

            Objects.requireNonNull(expireCustomerHolds);
            Objects.requireNonNull(expireAgencyHolds);
            Objects.requireNonNull(processAgencyRequests);
            Objects.requireNonNull(submitResults);
        }

        public static StepHooks offline() {

            return new StepHooks(
                    now -> {},
                    now -> {},
                    (from, to) -> {},
                    (from, to) -> {});
        }
    }

    private StepHooks hooks = StepHooks.offline();

    /*
     * Αποτελέσματα για την ενημέρωση της GUI.
     */

    public record SailingChange(
            String sailingId,
            SailingStatus before,
            SailingStatus after,
            LocalDateTime estimatedDeparture,
            boolean cancelled,
            boolean weatherChanged,
            boolean warning,
            boolean freeCancellationAllowed) {
    }

    public record StepResult(
            LocalDateTime from,
            LocalDateTime to,
            int weatherReports,
            List<SailingChange> changes) {

        public StepResult {

            changes = List.copyOf(changes);
        }
    }

    /*
     * Constructors για τα υπάρχοντα tests.
     */

    public SimulationEngine() {

        this((from, to) -> List.of(), List.of());
    }

    public SimulationEngine(
            WeatherService weatherService,
            List<Sailing> sailings) {

        this.weatherService =
                Objects.requireNonNull(weatherService);

        this.sailings = List.copyOf(sailings);
    }

    public SimulationEngine(
            WeatherService weatherService) {

        this(weatherService, List.of());

        this.sailingDAO = DAOFactory.getDAOFactory()
                .getSailingDAO();
    }

    /*
     * Constructor για τη σύνδεση όλων των ρόλων.
     */

    public SimulationEngine(
            WeatherService weatherService,
            StepHooks hooks,
            PaymentController paymentController,
            NotificationService notificationService) {

        this(weatherService);

        this.hooks = Objects.requireNonNull(hooks);

        this.paymentController =
                Objects.requireNonNull(paymentController);

        this.notificationService =
                Objects.requireNonNull(notificationService);
    }

    /*
     * Listener για ενημέρωση του SimulationView.
     */

    public void setStepListener(
            Consumer<StepResult> listener) {

        this.stepListener =
                Objects.requireNonNull(listener);
    }

    public void start(
            LocalDateTime from,
            LocalDateTime to) {

        Objects.requireNonNull(from);
        Objects.requireNonNull(to);

        if (!from.isBefore(to)) {

            throw new IllegalArgumentException(
                    "End time must be after start time.");
        }

        Duration duration = Duration.between(from, to);

        if (!duration.equals(
                Duration.ofHours(duration.toHours()))) {

            throw new IllegalArgumentException(
                    "Simulation duration must be in whole hours.");
        }

        last = from;
        end = to;

        weatherPolicy.reset();
        clock.set(from);

        System.out.println("Simulation started: " + from);
        System.out.println("Simulation ends: " + to);
    }

    public boolean hasNext() {

        return last != null && last.isBefore(end);
    }

    public boolean step() {

        if (last == null) {

            throw new IllegalStateException(
                    "Simulation has not been started.");
        }

        if (!hasNext()) {
            return false;
        }

        LocalDateTime from = last;
        LocalDateTime to = last.plus(STEP);

        StepResult result = processHour(from, to);

        // Ο χρόνος προχωρά μόνο μετά από επιτυχία.
        clock.set(to);
        last = to;

        // Ενημέρωση GUI μετά την ολοκλήρωση.
        try {

            stepListener.accept(result);

        } catch (RuntimeException e) {

            System.err.println(
                    "Step listener failed: "
                    + e.getMessage());
        }

        if (!hasNext()) {

            System.out.println("Simulation completed.");
        }

        return true;
    }

    public void runToEnd() {

        while (step()) {
            // Επόμενο ωριαίο βήμα.
        }
    }

    private StepResult processHour(
            LocalDateTime from,
            LocalDateTime to) {

        System.out.println();
        System.out.println("Processing: " + from + " -> " + to);

        // 1. Ανάκτηση καιρού.

        List<WeatherReport> reports;

        try {

            reports = List.copyOf(
                    weatherService.fetch(from, to));

        } catch (GatewayException e) {

            throw new IllegalStateException(
                    "Weather service failed. Step not completed.",
                    e);
        }

        for (WeatherReport report : reports) {

            if (!report.getReceivedAt().isAfter(from)
                    || report.getReceivedAt().isAfter(to)) {

                throw new IllegalStateException(
                        "Weather report outside current step.");
            }
        }

        registerWeatherReports(reports);

        // 2. Λήξεις δεσμεύσεων.

        try {

            hooks.expireCustomerHolds().execute(to);
            hooks.expireAgencyHolds().execute(to);

            // 3. Νέα αιτήματα πρακτορείων.

            hooks.processAgencyRequests()
                    .execute(from, to);

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Booking or agency processing failed.", e);
        }

        // 4. Μεταβάσεις δρομολογίων.

        List<Sailing> currentSailings = sailingDAO != null
                ? sailingDAO.loadSailings()
                : sailings;

        List<SailingChange> changes = new ArrayList<>();

        List<Runnable> pendingActions = new ArrayList<>();

        for (Sailing sailing : currentSailings) {

            SailingStatus previousStatus =
                    sailing.getStatus();

            List<Booking> activeBookings =
                    sailing.getBookings().stream()
                            .filter(Booking::holdsCapacity)
                            .toList();

            WeatherPolicyEngine.Result result =
                    weatherPolicy.evaluate(sailing, to);

            if (result.cancelledNow()) {

                System.out.println(
                        "CANCELLED: " + sailing.getId());

                pendingActions.add(() -> {

                    if (paymentController != null) {

                        paymentController.refundAll(sailing);
                    }

                    notifySailing(
                            NotificationType.CANCELLATION,
                            sailing,
                            activeBookings,
                            "Sailing " + sailing.getId()
                            + " cancelled due to weather.",
                            true);
                });

            } else {

                checkInController.update(sailing, to);

                if (result.sailingChanged()) {

                    NotificationType type =
                            sailing.getStatus()
                                    == SailingStatus.DELAYED
                            ? NotificationType.DELAY
                            : NotificationType.TIME_CHANGE;

                    String message =
                            "Sailing " + sailing.getId()
                            + " estimated departure: "
                            + sailing.getEstimatedDeparture();

                    pendingActions.add(() ->
                            notifySailing(
                                    type,
                                    sailing,
                                    activeBookings,
                                    message,
                                    true));
                }

                if (result.warning()) {

                    pendingActions.add(() ->
                            notifySailing(
                                    NotificationType.DISRUPTION_WARNING,
                                    sailing,
                                    activeBookings,
                                    "Possible weather disruption for "
                                    + sailing.getId(),
                                    true));
                }

                if (previousStatus
                            != SailingStatus.CHECK_IN_OPEN
                        && sailing.getStatus()
                            == SailingStatus.CHECK_IN_OPEN) {

                    List<Booking> paidBookings =
                            activeBookings.stream()
                                    .filter(b -> b.getStatus()
                                            == BookingStatus.PAID)
                                    .toList();

                    pendingActions.add(() ->
                            notifySailing(
                                    NotificationType.CHECK_IN_REMINDER,
                                    sailing,
                                    paidBookings,
                                    "Check-in is open for "
                                    + sailing.getId(),
                                    false));
                }
            }

            if (result.sailingChanged()) {

                System.out.println("Weather change: "
                        + sailing.getId()
                        + " | Departure: "
                        + sailing.getEstimatedDeparture());
            }

            if (result.warning()) {

                System.out.println(
                        "Weather warning: " + sailing.getId());
            }

            if (result.freeCancellationAllowed()) {

                System.out.println(
                        "Full refund allowed: " + sailing.getId());
            }

            if (previousStatus != sailing.getStatus()) {

                System.out.println("State change: "
                        + sailing.getId()
                        + " | " + previousStatus
                        + " -> " + sailing.getStatus());
            }

            if (sailingDAO != null) {

                sailingDAO.storeSailing(sailing);

                if (previousStatus != sailing.getStatus()) {

                    for (Booking booking : sailing.getBookings()) {

                        DAOFactory.getDAOFactory()
                                .getBookingDAO()
                                .storeBooking(booking);
                    }
                }
            }

            changes.add(new SailingChange(
                    sailing.getId(),
                    previousStatus,
                    sailing.getStatus(),
                    sailing.getEstimatedDeparture(),
                    result.cancelledNow(),
                    result.sailingChanged(),
                    result.warning(),
                    result.freeCancellationAllowed()));
        }

        // 5. Επιστροφές χρημάτων και ειδοποιήσεις.

        for (Runnable action : pendingActions) {

            action.run();
        }

        // 6. Αποστολή εκκρεμών αποτελεσμάτων.

        try {

            hooks.submitResults().execute(from, to);

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Result submission failed.", e);
        }

        return new StepResult(
                from,
                to,
                reports.size(),
                changes);
    }

    private void notifySailing(
            NotificationType type,
            Sailing sailing,
            List<Booking> bookings,
            String message,
            boolean notifyAgencies) {

        if (notificationService == null) {
            return;
        }

        for (Booking booking : bookings) {

            if (booking.getCustomer() != null) {

                notificationService.notify(
                        type,
                        booking,
                        message);
            }
        }

        if (notifyAgencies) {

            notificationService.notifyAgencies(
                    type,
                    sailing,
                    message);
        }
    }

    /*
     * Καταχώρηση και αντικατάσταση δελτίων.
     */

    private void registerWeatherReports(
            List<WeatherReport> reports) {

        List<WeatherReport> orderedReports =
                new ArrayList<>(reports);

        orderedReports.sort(
                Comparator.comparing(
                        WeatherReport::getReceivedAt));

        for (WeatherReport report : orderedReports) {

            Port port = report.getPort();

            Set<String> seen = seenBulletins.computeIfAbsent(
                    port, key -> new HashSet<>());

            if (seen.contains(report.getBulletinId())) {
                continue;
            }

            boolean added = port.addWeatherReport(report);

            if (report instanceof WeatherBulletin bulletin) {

                String oldId = bulletin.getSupersedes();

                if (oldId != null) {

                    port.removeWeatherReport(oldId);
                    seen.add(oldId);

                    System.out.println(
                            "Superseded bulletin: " + oldId);
                }
            }

            if (sailingDAO != null) {

                DAOFactory.getDAOFactory()
                        .getPortDAO()
                        .storePort(port);
            }

            seen.add(report.getBulletinId());

            if (added) {

                System.out.println("Weather report: "
                        + report.getBulletinId()
                        + " | Port: " + port.getCode());
            }
        }
    }
}
