
package gr.tuc.tuclines.controller.simulation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
 * <p>
 * [Lab 10 — Observer] Subject: ενημερώνει τους {@link SimulationObserver} μετά από κάθε βήμα.
 * [Lab 10 — Command] Invoker: οι επιστροφές και οι ειδοποιήσεις ενός βήματος γίνονται εντολές
 * και εκτελούνται στο τέλος του βήματος, με τη σειρά που δημιουργήθηκαν.
 * [Lab 10 — Monitor Object] Όπως στο SwingNumPad, ένα νήμα περιμένει με wait() μέχρι ένα άλλο να
 * αλλάξει την κατάσταση και να καλέσει notifyAll(): το νήμα της προσομοίωσης περιμένει στην
 * {@link #awaitTurn()} όσο ο χρήστης έχει κάνει παύση, και όποιο νήμα ζητήσει βήμα ενώ τρέχει
 * άλλο περιμένει να τελειώσει (μόνο ένα βήμα τη φορά).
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

    private final Map<Port, List<String>> seenBulletins = new HashMap<>();

    /** Το mock server δέχεται διάστημα το πολύ 14 ημερών (336 ωρών) ανά κλήση (οδηγός §1.3). */
    private static final Duration MAX_FETCH_WINDOW =
            Duration.ofHours(336);

    /**
     * Ως εδώ έχουν ανακτηθεί τα δελτία καιρού. Προχωρά μόνο μετά από επιτυχία,
     * ώστε μετά από βλάβη το επόμενο βήμα να ζητήσει και το διάστημα που χάθηκε.
     */
    private LocalDateTime weatherFetchedUntil;

    /**
     * Το κλείδωμα των δεδομένων. Το βήμα το κρατά μόνο στην τοπική επεξεργασία, όχι όσο
     * περιμένει τον server, ώστε ο χρήστης να μην περιμένει ποτέ το δίκτυο. Η GUI ορίζει
     * εδώ την facade της, που κλειδώνει με τον ίδιο τρόπο τις κρατήσεις.
     */
    private Object dataLock = new Object();

    private final List<SimulationObserver> observers = new ArrayList<>();

    /** Monitor: τρέχει βήμα; και ποιο νήμα το τρέχει. */
    private boolean stepInProgress;

    private Thread stepThread;

    /** Monitor: ο χρήστης έχει κάνει παύση. */
    private boolean paused;

    /** [Lab 10 — Observer] Όπως ο CalculatorObserver: όποιος θέλει να ενημερώνεται για κάθε βήμα. */
    public interface SimulationObserver {

        void update(StepResult result);
    }

    /**
     * [Lab 10 — Command] Εντολή που εκτελείται στο τέλος του βήματος. Δεν έχει undo:
     * μια επιστροφή χρημάτων ή μια ειδοποίηση που στάλθηκε δεν παίρνονται πίσω. Οι αλλαγές
     * του διαχειριστή που αναιρούνται είναι οι AdminCommand του ScheduleController.
     */
    private interface StepCommand {

        void execute();
    }

    /*
     * Συμβόλαια για τη σύνδεση με τους άλλους ρόλους.
     */

    /** Ενέργεια που εκτελείται σε συγκεκριμένη χρονική στιγμή προσομοίωσης. */
    @FunctionalInterface
    public interface TimeAction {

        void execute(LocalDateTime now) throws Exception;
    }

    /** Ενέργεια που εκτελείται για ένα ωριαίο χρονικό παράθυρο {@code [from, to]}. */
    @FunctionalInterface
    public interface WindowAction {

        void execute(LocalDateTime from,
                     LocalDateTime to) throws Exception;
    }

    /** Σύνολο callbacks σύνδεσης με τις λειτουργίες κρατήσεων, πρακτορείων και υποβολής αποτελεσμάτων. */
    public static final class StepHooks {

        private final TimeAction expireCustomerHolds;
        private final TimeAction expireAgencyHolds;
        private final WindowAction fetchAgencyRequests;
        private final WindowAction processAgencyRequests;
        private final WindowAction submitResults;

        public StepHooks(
                TimeAction expireCustomerHolds,
                TimeAction expireAgencyHolds,
                WindowAction processAgencyRequests,
                WindowAction submitResults) {

            this(expireCustomerHolds,
                    expireAgencyHolds,
                    (from, to) -> {},
                    processAgencyRequests,
                    submitResults);
        }

        /**
         * Τα τρία μέρη του βήματος (workflow Β): η ανάκτηση των αιτημάτων γίνεται
         * χωρίς το κλείδωμα των δεδομένων, η επεξεργασία τους με αυτό, και η
         * αποστολή των αποτελεσμάτων πάλι χωρίς αυτό.
         */
        public StepHooks(
                TimeAction expireCustomerHolds,
                TimeAction expireAgencyHolds,
                WindowAction fetchAgencyRequests,
                WindowAction processAgencyRequests,
                WindowAction submitResults) {

            this.expireCustomerHolds =
                    Objects.requireNonNull(expireCustomerHolds);

            this.expireAgencyHolds =
                    Objects.requireNonNull(expireAgencyHolds);

            this.fetchAgencyRequests =
                    Objects.requireNonNull(fetchAgencyRequests);

            this.processAgencyRequests =
                    Objects.requireNonNull(processAgencyRequests);

            this.submitResults =
                    Objects.requireNonNull(submitResults);
        }

        public TimeAction expireCustomerHolds() {

            return expireCustomerHolds;
        }

        public TimeAction expireAgencyHolds() {

            return expireAgencyHolds;
        }

        public WindowAction fetchAgencyRequests() {

            return fetchAgencyRequests;
        }

        public WindowAction processAgencyRequests() {

            return processAgencyRequests;
        }

        public WindowAction submitResults() {

            return submitResults;
        }

        @Override
        public boolean equals(Object obj) {

            if (this == obj) {
                return true;
            }

            if (!(obj instanceof StepHooks)) {
                return false;
            }

            StepHooks other = (StepHooks) obj;

            return Objects.equals(
                        expireCustomerHolds,
                        other.expireCustomerHolds)

                    && Objects.equals(
                        expireAgencyHolds,
                        other.expireAgencyHolds)

                    && Objects.equals(
                        fetchAgencyRequests,
                        other.fetchAgencyRequests)

                    && Objects.equals(
                        processAgencyRequests,
                        other.processAgencyRequests)

                    && Objects.equals(
                        submitResults,
                        other.submitResults);
        }

        @Override
        public int hashCode() {

            return Objects.hash(
                    expireCustomerHolds,
                    expireAgencyHolds,
                    fetchAgencyRequests,
                    processAgencyRequests,
                    submitResults);
        }

        @Override
        public String toString() {

            return "StepHooks[expireCustomerHolds="
                    + expireCustomerHolds
                    + ", expireAgencyHolds="
                    + expireAgencyHolds
                    + ", fetchAgencyRequests="
                    + fetchAgencyRequests
                    + ", processAgencyRequests="
                    + processAgencyRequests
                    + ", submitResults="
                    + submitResults + "]";
        }

        /** Δημιουργεί κενά hooks για εκτέλεση εκτός δικτύου (offline). */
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

    /** Μεταβολή κατάστασης ή καιρού ενός δρομολογίου κατά τη διάρκεια ενός βήματος. */
    public static final class SailingChange {

        private final String sailingId;
        private final SailingStatus before;
        private final SailingStatus after;
        private final LocalDateTime estimatedDeparture;
        private final boolean cancelled;
        private final boolean weatherChanged;
        private final boolean warning;
        private final boolean freeCancellationAllowed;

        public SailingChange(
                String sailingId,
                SailingStatus before,
                SailingStatus after,
                LocalDateTime estimatedDeparture,
                boolean cancelled,
                boolean weatherChanged,
                boolean warning,
                boolean freeCancellationAllowed) {

            this.sailingId = sailingId;
            this.before = before;
            this.after = after;
            this.estimatedDeparture = estimatedDeparture;
            this.cancelled = cancelled;
            this.weatherChanged = weatherChanged;
            this.warning = warning;
            this.freeCancellationAllowed =
                    freeCancellationAllowed;
        }

        public String sailingId() {

            return sailingId;
        }

        public SailingStatus before() {

            return before;
        }

        public SailingStatus after() {

            return after;
        }

        public LocalDateTime estimatedDeparture() {

            return estimatedDeparture;
        }

        public boolean cancelled() {

            return cancelled;
        }

        public boolean weatherChanged() {

            return weatherChanged;
        }

        public boolean warning() {

            return warning;
        }

        public boolean freeCancellationAllowed() {

            return freeCancellationAllowed;
        }

        @Override
        public boolean equals(Object obj) {

            if (this == obj) {
                return true;
            }

            if (!(obj instanceof SailingChange)) {
                return false;
            }

            SailingChange other = (SailingChange) obj;

            return Objects.equals(sailingId, other.sailingId)
                    && before == other.before
                    && after == other.after
                    && Objects.equals(
                            estimatedDeparture,
                            other.estimatedDeparture)
                    && cancelled == other.cancelled
                    && weatherChanged == other.weatherChanged
                    && warning == other.warning
                    && freeCancellationAllowed
                            == other.freeCancellationAllowed;
        }

        @Override
        public int hashCode() {

            return Objects.hash(
                    sailingId,
                    before,
                    after,
                    estimatedDeparture,
                    cancelled,
                    weatherChanged,
                    warning,
                    freeCancellationAllowed);
        }

        @Override
        public String toString() {

            return "SailingChange[sailingId=" + sailingId
                    + ", before=" + before
                    + ", after=" + after
                    + ", estimatedDeparture=" + estimatedDeparture
                    + ", cancelled=" + cancelled
                    + ", weatherChanged=" + weatherChanged
                    + ", warning=" + warning
                    + ", freeCancellationAllowed="
                    + freeCancellationAllowed + "]";
        }
    }

    /** Συνολικό αποτέλεσμα εκτέλεσης ενός ωριαίου βήματος προσομοίωσης. */
    public static final class StepResult {

        private final LocalDateTime from;
        private final LocalDateTime to;
        private final int weatherReports;
        private final List<SailingChange> changes;
        private final boolean weatherAvailable;

        public StepResult(
                LocalDateTime from,
                LocalDateTime to,
                int weatherReports,
                List<SailingChange> changes) {

            this(from, to, weatherReports, changes, true);
        }

        /**
         * @param weatherAvailable false όταν η υπηρεσία καιρού δεν απάντησε: ισχύουν τα
         *                         τελευταία γνωστά δελτία και το διάστημα ζητείται ξανά
         */
        public StepResult(
                LocalDateTime from,
                LocalDateTime to,
                int weatherReports,
                List<SailingChange> changes,
                boolean weatherAvailable) {

            this.from = from;
            this.to = to;
            this.weatherReports = weatherReports;
            this.changes = List.copyOf(changes);
            this.weatherAvailable = weatherAvailable;
        }

        public LocalDateTime from() {

            return from;
        }

        public LocalDateTime to() {

            return to;
        }

        public int weatherReports() {

            return weatherReports;
        }

        public List<SailingChange> changes() {

            return changes;
        }

        public boolean weatherAvailable() {

            return weatherAvailable;
        }

        @Override
        public boolean equals(Object obj) {

            if (this == obj) {
                return true;
            }

            if (!(obj instanceof StepResult)) {
                return false;
            }

            StepResult other = (StepResult) obj;

            return Objects.equals(from, other.from)
                    && Objects.equals(to, other.to)
                    && weatherReports == other.weatherReports
                    && Objects.equals(changes, other.changes)
                    && weatherAvailable == other.weatherAvailable;
        }

        @Override
        public int hashCode() {

            return Objects.hash(
                    from,
                    to,
                    weatherReports,
                    changes,
                    weatherAvailable);
        }

        @Override
        public String toString() {

            return "StepResult[from=" + from
                    + ", to=" + to
                    + ", weatherReports=" + weatherReports
                    + ", changes=" + changes
                    + ", weatherAvailable=" + weatherAvailable + "]";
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

        DAOFactory factory = DAOFactory.getDAOFactory();

        this.sailingDAO = factory.getSailingDAO();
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
     * [Lab 10 — Observer] Οι observers (π.χ. SimulationView) ενημερώνονται μετά από κάθε βήμα.
     */

    /** Προσθέτει έναν {@link SimulationObserver} για ειδοποίηση μετά από κάθε βήμα. */
    public synchronized void attach(
            SimulationObserver observer) {

        Objects.requireNonNull(observer);

        if (!observers.contains(observer)) {

            observers.add(observer);
        }
    }

    /** Αφαιρεί έναν {@link SimulationObserver}. */
    public synchronized void detach(
            SimulationObserver observer) {

        observers.remove(observer);
    }

    private void notifyObservers(StepResult result) {

        List<SimulationObserver> snapshot;

        synchronized (this) {

            snapshot = new ArrayList<>(observers);
        }

        for (SimulationObserver observer : snapshot) {

            notifyObserver(observer, result);
        }
    }

    private void notifyObserver(
            SimulationObserver observer,
            StepResult result) {

        try {

            observer.update(result);

        } catch (RuntimeException e) {

            System.err.println(
                    "Step listener failed: "
                    + e.getMessage());
        }
    }

    /** Ξεκινά νέα προσομοίωση στο χρονικό διάστημα {@code [from, to]} (σε ακέραιες ώρες). */
    public synchronized void start(
            LocalDateTime from,
            LocalDateTime to) {

        // Monitor: περιμένει να τελειώσει το βήμα που τρέχει.
        awaitNoStep();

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

        // Τα δελτία ζητούνται από την αρχή της προσομοίωσης, ή από εκεί που
        // σταμάτησε η προηγούμενη επιτυχής ανάκτηση.

        if (weatherFetchedUntil == null
                || weatherFetchedUntil.isAfter(from)) {

            weatherFetchedUntil = from;
        }

        resume();

        weatherPolicy.reset();

        clock.set(from);

        System.out.println("Simulation started: " + from);

        System.out.println("Simulation ends: " + to);
    }

    /** Επιστρέφει true αν απομένουν ωριαία βήματα μέχρι το τέλος της προσομοίωσης. */
    public synchronized boolean hasNext() {

        return last != null && last.isBefore(end);
    }

    /** Εκτελεί το επόμενο ωριαίο βήμα προσομοίωσης. Επιστρέφει false αν η προσομοίωση έχει ολοκληρωθεί. */
    public boolean step() {

        LocalDateTime from;
        LocalDateTime to;

        // Μόνο ένα ωριαίο βήμα ανά engine,
        // ακόμη και αν η GUI καλεί ταυτόχρονα:
        // το δεύτερο νήμα περιμένει (Monitor).

        synchronized (this) {

            awaitNoStep();

            if (last == null) {

                throw new IllegalStateException(
                        "Simulation has not been started.");
            }

            if (!hasNext()) {

                return false;
            }

            from = last;

            to = last.plus(STEP);

            stepInProgress = true;

            stepThread = Thread.currentThread();
        }

        try {

            // 1 · ΛΗΨΗ, χωρίς το κλείδωμα των δεδομένων.

            Fetched fetched = fetch(from, to);

            // 2 · ΤΟΠΙΚΗ ΕΠΕΞΕΡΓΑΣΙΑ. Το ρολόι πάει στο to, ώστε ό,τι γίνει
            // στο βήμα (λήξεις, ειδοποιήσεις) να έχει τη δική του ώρα.

            StepResult result;

            synchronized (dataLock) {

                clock.set(to);

                try {

                    result = processHour(from, to, fetched);

                } catch (RuntimeException e) {

                    clock.set(from);

                    throw e;
                }

                synchronized (this) {

                    last = to;

                    // Το «τελευταίο fetch» προχωρά μόνο αφού τα δελτία καταχωρηθούν.

                    weatherFetchedUntil = fetched.fetchedUntil;
                }
            }

            // 3 · ΑΠΟΣΤΟΛΗ, πάλι χωρίς κλείδωμα.

            send(from, to);

            // Δεν κρατάμε το κλείδωμα όσο καλείται η GUI.

            notifyObservers(result);

            if (!hasNext()) {

                System.out.println("Simulation completed.");
            }

            return true;

        } finally {

            synchronized (this) {

                stepInProgress = false;

                stepThread = null;

                // Monitor: ξυπνά όσα νήματα περιμένουν για βήμα.
                notifyAll();
            }
        }
    }

    /**
     * Monitor: περιμένει (wait) όσο τρέχει βήμα σε άλλο νήμα. Καλείται κρατώντας το κλείδωμα.
     * Αν το ζητήσει το ίδιο το νήμα του βήματος (π.χ. ένας observer), θα περίμενε τον εαυτό του,
     * οπότε πετά εξαίρεση.
     */
    private void awaitNoStep() {

        if (stepInProgress
                && stepThread == Thread.currentThread()) {

            throw new IllegalStateException(
                    "A step cannot be started from inside a step.");
        }

        while (stepInProgress) {

            waitForChange();
        }
    }

    /** Monitor: αφήνει το κλείδωμα και κοιμάται μέχρι κάποιο νήμα να καλέσει notifyAll(). */
    private void waitForChange() {

        try {

            wait();

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Interrupted while waiting for the simulation.", e);
        }
    }

    /**
     * Monitor: την καλεί το νήμα της προσομοίωσης πριν από κάθε βήμα, όπως το main την
     * readCalculationCommand(). Μπλοκάρει όσο ισχύει η παύση.
     */
    public synchronized void awaitTurn() {

        while (paused) {

            waitForChange();
        }
    }

    /** Monitor: ο χρήστης ζητά παύση. Το βήμα που τρέχει τελειώνει κανονικά. */
    public synchronized void pause() {

        paused = true;
    }

    /** Monitor: ο χρήστης ζητά συνέχεια, οπότε ξυπνά το νήμα που περιμένει στην awaitTurn(). */
    public synchronized void resume() {

        paused = false;

        notifyAll();
    }

    /** Εκτελεί διαδοχικά όλα τα εναπομείναντα βήματα μέχρι τη λήξη της προσομοίωσης. */
    public void runToEnd() {

        while (step()) {

            // Επόμενο ωριαίο βήμα.
        }
    }

<<<<<<< HEAD
    /** Ως εδώ έχουν ανακτηθεί τα δελτία καιρού, για να συνεχίσει από εκεί μετά από επανεκκίνηση. */
    public synchronized LocalDateTime getWeatherFetchedUntil() {

        return weatherFetchedUntil;
    }

    public synchronized void setWeatherFetchedUntil(
            LocalDateTime fetchedUntil) {

        weatherFetchedUntil = fetchedUntil;
    }

    /** Ορίζεται μία φορά, πριν από το πρώτο βήμα. */
    public void setDataLock(Object lock) {

        dataLock = Objects.requireNonNull(lock);
    }

    /** Ό,τι έφερε η ΛΗΨΗ ενός βήματος. */
    private static final class Fetched {

        private final List<WeatherReport> reports;
        private final boolean weatherAvailable;
        private final LocalDateTime fetchedUntil;

        private Fetched(
                List<WeatherReport> reports,
                boolean weatherAvailable,
                LocalDateTime fetchedUntil) {

            this.reports = List.copyOf(reports);
            this.weatherAvailable = weatherAvailable;
            this.fetchedUntil = fetchedUntil;
        }
    }

    /**
     * 1 · ΛΗΨΗ. Δελτία καιρού για το (τελευταία επιτυχία, to], σε κομμάτια το πολύ 14
     * ημερών, και τα αιτήματα πρακτορείων. Αν ο καιρός δεν απαντήσει, το βήμα συνεχίζει
     * με τα τελευταία γνωστά δελτία και το διάστημα ζητείται ξανά στο επόμενο βήμα.
     */
    private Fetched fetch(
=======
    /** Επεξεργάζεται ένα ωριαίο βήμα προσομοίωσης από {@code from} έως {@code to}. */
    private StepResult processHour(
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
            LocalDateTime from,
            LocalDateTime to) {

        LocalDateTime chunkFrom;

        synchronized (this) {

            if (weatherFetchedUntil == null
                    || weatherFetchedUntil.isAfter(from)) {

                weatherFetchedUntil = from;
            }

            chunkFrom = weatherFetchedUntil;
        }

        List<WeatherReport> reports = new ArrayList<>();

        boolean available = true;

        while (chunkFrom.isBefore(to)) {

            LocalDateTime chunkTo = chunkFrom.plus(MAX_FETCH_WINDOW);

            if (chunkTo.isAfter(to)) {

                chunkTo = to;
            }

            try {

                for (WeatherReport report
                        : weatherService.fetch(chunkFrom, chunkTo)) {

                    if (report.getReceivedAt().isAfter(chunkFrom)
                            && !report.getReceivedAt().isAfter(chunkTo)) {

                        reports.add(report);

                    } else {

                        System.err.println(
                                "Weather report outside ("
                                + chunkFrom + ", " + chunkTo
                                + "] ignored: " + report.getBulletinId());
                    }
                }

            } catch (GatewayException | RuntimeException e) {

                System.err.println(
                        "Weather service failed for ("
                        + chunkFrom + ", " + chunkTo + "]: "
                        + e.getMessage()
                        + ". The last known bulletins stay in force.");

                available = false;

                break;
            }

            chunkFrom = chunkTo;
        }

        // Τα αιτήματα πρακτορείων: ο AgencyRequestProcessor κρατά το δικό του
        // «τελευταίο fetch» και τα κρατά μέχρι την επεξεργασία.

        try {

            hooks.fetchAgencyRequests().execute(from, to);

        } catch (Exception e) {

            System.err.println(
                    "Agency requests not fetched: " + e.getMessage());
        }

        return new Fetched(reports, available, chunkFrom);
    }

    /** 3 · ΑΠΟΣΤΟΛΗ. Ό,τι αποτύχει μένει «εκκρεμές» και ξαναστέλνεται στο επόμενο βήμα. */
    private void send(
            LocalDateTime from,
            LocalDateTime to) {

        try {

            hooks.submitResults().execute(from, to);

        } catch (Exception e) {

            System.err.println(
                    "Results not sent, they stay pending: "
                    + e.getMessage());
        }
    }

    /** 2 · ΤΟΠΙΚΗ ΕΠΕΞΕΡΓΑΣΙΑ: χωρίς κλήσεις δικτύου. */
    private StepResult processHour(
            LocalDateTime from,
            LocalDateTime to,
            Fetched fetched) {

        System.out.println();

        System.out.println(
                "Processing: " + from + " -> " + to);

        // 1. Καταχώρηση των νέων δελτίων (ήρθαν στη ΛΗΨΗ).

        List<WeatherReport> reports = fetched.reports;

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

        List<Sailing> currentSailings;

        if (sailingDAO != null) {

            currentSailings = sailingDAO.loadSailings();

        } else {

            currentSailings = sailings;
        }

        List<SailingChange> changes = new ArrayList<>();

        List<StepCommand> pendingActions = new ArrayList<>();

        for (Sailing sailing : currentSailings) {

            SailingStatus previousStatus =
                    sailing.getStatus();

            List<Booking> activeBookings = new ArrayList<>();

            for (Booking booking : sailing.getBookings()) {

                if (booking.holdsCapacity()) {

                    activeBookings.add(booking);
                }
            }

            WeatherPolicyEngine.Result result =
                    weatherPolicy.evaluate(sailing, to);

            if (result.cancelledNow()) {

                System.out.println(
                        "CANCELLED: " + sailing.getId());

                pendingActions.add(
                        new CancellationCommand(
                                sailing,
                                activeBookings,
                                to));

            } else {

                checkInController.update(sailing, to);

                if (result.sailingChanged()) {

                    NotificationType type;

                    if (sailing.getStatus()
                            == SailingStatus.DELAYED) {

                        type = NotificationType.DELAY;

                    } else {

                        type = NotificationType.TIME_CHANGE;
                    }

                    String message =
                            "Sailing " + sailing.getId()
                            + " estimated departure: "
                            + sailing.getEstimatedDeparture();

                    pendingActions.add(
                            new NotificationCommand(
                                    type,
                                    sailing,
                                    activeBookings,
                                    message,
                                    true));
                }

                if (result.warning()) {

                    pendingActions.add(
                            new NotificationCommand(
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
                            new ArrayList<>();

                    for (Booking booking : activeBookings) {

                        if (booking.getStatus()
                                == BookingStatus.PAID) {

                            paidBookings.add(booking);
                        }
                    }

                    pendingActions.add(
                            new NotificationCommand(
                                    NotificationType.CHECK_IN_REMINDER,
                                    sailing,
                                    paidBookings,
                                    "Check-in is open for "
                                    + sailing.getId(),
                                    false));
                }
            }

            if (result.sailingChanged()) {

                System.out.println(
                        "Weather change: "
                        + sailing.getId()
                        + " | Departure: "
                        + sailing.getEstimatedDeparture());
            }

            if (result.warning()) {

                System.out.println(
                        "Weather warning: "
                        + sailing.getId());
            }

            if (result.freeCancellationAllowed()) {

                System.out.println(
                        "Full refund allowed: "
                        + sailing.getId());
            }

            if (previousStatus != sailing.getStatus()) {

                System.out.println(
                        "State change: "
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

        for (StepCommand action : pendingActions) {

            action.execute();
        }

        // Η αποστολή των αποτελεσμάτων γίνεται μετά, στην ΑΠΟΣΤΟΛΗ.

        return new StepResult(
                from,
                to,
                reports.size(),
                changes,
                fetched.weatherAvailable);
    }

    /**
     * Συγκεκριμένη εντολή για ακύρωση
     * και επιστροφή χρημάτων.
     */
    private final class CancellationCommand
            implements StepCommand {

        private final Sailing sailing;
        private final List<Booking> bookings;
        private final LocalDateTime time;

        private CancellationCommand(
                Sailing sailing,
                List<Booking> bookings,
                LocalDateTime time) {

            this.sailing = sailing;

            this.bookings = new ArrayList<>(bookings);

            this.time = time;
        }

        @Override
        public void execute() {

            // Ώρα προσομοίωσης, όχι ώρα συστήματος (FR-REP-02/05).

            if (paymentController != null) {

                paymentController.refundAll(sailing, time);
            }

            notifySailing(
                    NotificationType.CANCELLATION,
                    sailing,
                    bookings,
                    "Sailing " + sailing.getId()
                    + " cancelled due to weather.",
                    true);
        }
    }

    /**
     * Συγκεκριμένη εντολή για την αποστολή ειδοποίησης.
     */
    private final class NotificationCommand
            implements StepCommand {

        private final NotificationType type;
        private final Sailing sailing;
        private final List<Booking> bookings;
        private final String message;
        private final boolean notifyAgencies;

        private NotificationCommand(
                NotificationType type,
                Sailing sailing,
                List<Booking> bookings,
                String message,
                boolean notifyAgencies) {

            this.type = type;

            this.sailing = sailing;

            this.bookings = new ArrayList<>(bookings);

            this.message = message;

            this.notifyAgencies = notifyAgencies;
        }

        @Override
        public void execute() {

            notifySailing(
                    type,
                    sailing,
                    bookings,
                    message,
                    notifyAgencies);
        }
    }

    /** Αποστέλλει ειδοποιήσεις στους πελάτες και προαιρετικά στα πρακτορεία ενός δρομολογίου. */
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

    /** Καταχωρεί τα δελτία καιρού στα λιμάνια με χρονολογική σειρά, αντικαθιστώντας παλαιότερα δελτία όπου ορίζεται. */
    private void registerWeatherReports(
            List<WeatherReport> reports) {

        List<WeatherReport> orderedReports =
                new ArrayList<>(reports);

        Collections.sort(
                orderedReports,
                new Comparator<WeatherReport>() {

                    @Override
                    public int compare(
                            WeatherReport first,
                            WeatherReport second) {

                        return first.getReceivedAt()
                                .compareTo(second.getReceivedAt());
                    }
                });

        for (WeatherReport report : orderedReports) {

            Port port = report.getPort();

            List<String> seen = seenBulletins.get(port);

            if (seen == null) {

                seen = new ArrayList<>();

                seenBulletins.put(port, seen);
            }

            if (seen.contains(report.getBulletinId())) {

                continue;
            }

            boolean added = port.addWeatherReport(report);

            if (report instanceof WeatherBulletin) {

                WeatherBulletin bulletin =
                        (WeatherBulletin) report;

                String oldId = bulletin.getSupersedes();

                if (oldId != null) {

                    port.removeWeatherReport(oldId);

                    if (!seen.contains(oldId)) {

                        seen.add(oldId);
                    }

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

                System.out.println(
                        "Weather report: "
                        + report.getBulletinId()
                        + " | Port: " + port.getCode());
            }
        }
    }
}
