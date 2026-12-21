package gr.tuc.tuclines.controller.gui;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import gr.tuc.tuclines.controller.account.AccountController;
import gr.tuc.tuclines.controller.agency.AgencyRequestProcessor;
import gr.tuc.tuclines.controller.booking.BookingController;
import gr.tuc.tuclines.controller.booking.FareCalculator;
import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.controller.operations.CheckInController;
import gr.tuc.tuclines.controller.operations.ScheduleController;
import gr.tuc.tuclines.controller.payment.PaymentAttempt;
import gr.tuc.tuclines.controller.payment.PaymentController;
import gr.tuc.tuclines.controller.payment.RefundStrategyFactory;
import gr.tuc.tuclines.controller.report.ReportGenerator;
import gr.tuc.tuclines.controller.simulation.SimulationClock;
import gr.tuc.tuclines.controller.simulation.SimulationEngine;
import gr.tuc.tuclines.controller.simulation.SimulationEngine.SailingChange;
import gr.tuc.tuclines.controller.simulation.SimulationEngine.StepHooks;
import gr.tuc.tuclines.controller.simulation.SimulationEngine.StepResult;
import gr.tuc.tuclines.integration.GatewayException;
import gr.tuc.tuclines.integration.agency.AgencyService;
import gr.tuc.tuclines.integration.payment.PaymentProvider;
import gr.tuc.tuclines.integration.payment.PaymentResult;
import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.agency.AgencyResult;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.Ticket;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.policy.SystemSettings;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.model.users.Administrator;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.model.users.PortEmployee;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * Το {@link TucLinesFacade} πάνω στους πραγματικούς controllers. Κάθε μέθοδος καλεί τον controller
 * που έχει την ευθύνη και μεταφράζει το αποτέλεσμα σε ό,τι χρειάζεται η οθόνη. Κανόνες (ναύλοι,
 * επιστροφές, καταστάσεις) δεν υπάρχουν εδώ.
 * <p>
 * Οι μέθοδοι που αλλάζουν δεδομένα είναι synchronized: η προσομοίωση τρέχει σε δικό της νήμα
 * (SwingWorker) και δεν πρέπει να μπλέκεται με μια κράτηση που γίνεται την ίδια στιγμή (NFR-07).
 * Το βήμα κρατά το κλείδωμα μόνο στην τοπική επεξεργασία: όσο περιμένει τον server (λήψη,
 * αποστολή) οι οθόνες δουλεύουν κανονικά.
 * <p>
 * [Lab 10 — Observer] ConcreteObserver του {@link SimulationEngine}: από κάθε {@link StepResult}
 * φτιάχνει τις γραμμές που δείχνει η οθόνη της προσομοίωσης (FR-SIM-03).
 */
public class ControllerFacade implements TucLinesFacade, SimulationEngine.SimulationObserver {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");

    private final DAOFactory dao = DAOFactory.getDAOFactory();
    private final SimulationClock clock = SimulationClock.getInstance();

    private final AccountController accounts;
    private final BookingController bookings;
    private final PaymentController payments;
    private final ScheduleController schedule;
    private final CheckInController checkIn = new CheckInController();
    private final AgencyRequestProcessor agencies;
    private final SimulationEngine engine;

    // Δεν έχουν DAO, γιατί δεν υπάρχουν στα αρχεία του παλιού προγράμματος (δες DemoData).
    private final List<Administrator> administrators = new ArrayList<>();
    private final List<PortEmployee> employees = new ArrayList<>();
    private final Map<String, PromoCode> promoCodes = new HashMap<>();

    private LocalDateTime suggestedEnd;
    /** Ως εδώ έχουν προχωρήσει τα δρομολόγια. null πριν από το πρώτο βήμα. */
    private LocalDateTime simulatedUntil;
    private int stepNumber;
    /** Λήξεις δεσμεύσεων και αιτήματα πρακτορείων του βήματος που τρέχει. */
    private final List<String> stepNotes = new ArrayList<>();
    private final List<String> stepLines = new ArrayList<>();

    /**
     * Αρχικοποιεί το facade, τους επιμέρους controllers και τη μηχανή προσομοίωσης.
     *
     * @param notifications   η υπηρεσία ειδοποιήσεων
     * @param paymentProvider ο πάροχος πληρωμών
     * @param agencyService   η υπηρεσία επικοινωνίας με τα πρακτορεία
     * @param weatherService  η υπηρεσία δελτίων καιρού
     */
    public ControllerFacade(NotificationService notifications, PaymentProvider paymentProvider,
                            AgencyService agencyService, WeatherService weatherService) {
        accounts = new AccountController(dao);
        bookings = new BookingController(dao);
        payments = new PaymentController(paymentProvider, dao, agencyService, notifications);
        schedule = new ScheduleController(notifications, payments);
        agencies = new AgencyRequestProcessor(agencyService);

        // Workflow Β: ΛΗΨΗ και ΑΠΟΣΤΟΛΗ χωρίς το κλείδωμα της facade, ΤΟΠΙΚΗ ΕΠΕΞΕΡΓΑΣΙΑ με αυτό.
        StepHooks hooks = new StepHooks(
                now -> {
                    // Επιστροφές που δεν ολοκληρώθηκαν στο προηγούμενο βήμα (ο πάροχος δεν απάντησε).
                    payments.retryPendingRefunds(now);
                    // Όσο μια πληρωμή IRIS εκκρεμεί, η δέσμευσή της δεν λήγει (οδηγός §5.4).
                    noteExpired(bookings.expireHolds(now, payments::isPaymentPending));
                },
                now -> agencies.expireHolds(now),
                (from, to) -> agencies.fetchRequests(from, to),
                (from, to) -> processAgencies(to),
                (from, to) -> agencyService.flushOutbox());
        engine = new SimulationEngine(weatherService, hooks, payments, notifications);
        engine.setDataLock(this);
        engine.attach(this);
    }

    // ------------------------------------------------------------------
    // Αρχικά δεδομένα (App, DemoData)
    // ------------------------------------------------------------------

    /**
     * Η ώρα που δείχνει το σύστημα στην αρχή, και το τέλος που προτείνει η οθόνη προσομοίωσης.
     * Καλείται μία φορά, μετά τη φόρτωση των δρομολογίων και πριν ανοίξει το παράθυρο.
     */
    public synchronized void setSimulationPeriod(LocalDateTime start, LocalDateTime end) {
        clock.set(start);
        suggestedEnd = end;
        completePastSailings(start);
        storeSettings();
    }

    /**
     * [Lab 7 — DAO] Συνέχεια από τα αρχεία της προηγούμενης φοράς, αντί για {@link #setSimulationPeriod}.
     * Οι κρατήσεις συνδέονται με το δρομολόγιο και τον πελάτη τους όταν φορτωθούν, γι' αυτό
     * φορτώνονται εδώ, πριν τις ζητήσει κάποιος.
     */
    public synchronized void resume() {
        SystemSettings saved = dao.getSettingsDAO().loadSettings();
        dao.getCustomerDAO().loadCustomers();
        dao.getAgencyDAO().loadAgencies();
        dao.getBookingDAO().loadBookings();
        clock.set(saved.getCurrentTime());
        simulatedUntil = saved.getCurrentTime();
        suggestedEnd = saved.getSimulationEnd().isAfter(simulatedUntil)
                ? saved.getSimulationEnd()
                : simulatedUntil.plusDays(1);
        // Αιτήματα και δελτία ζητούνται από εκεί που είχε μείνει η τελευταία επιτυχής ανάκτηση.
        agencies.setLastSuccessfulTo(saved.getAgencyFetchedUntil());
        engine.setWeatherFetchedUntil(saved.getWeatherFetchedUntil());
    }

    /** Το ρολόι και οι ρυθμίσεις, για να συνεχίσει από εδώ η επόμενη φορά. */
    private void storeSettings() {
        dao.getSettingsDAO().storeSettings(new SystemSettings(clock.now(), suggestedEnd,
                agencies.getLastSuccessfulTo(), engine.getWeatherFetchedUntil()));
    }

    /**
     * Καλείται όταν κλείνει το παράθυρο. Περιμένει να τελειώσει η τοπική επεξεργασία του βήματος
     * που τρέχει, ώστε τα αρχεία να μη μείνουν στη μέση. Ό,τι δεν πρόλαβε να σταλεί μένει στα
     * εκκρεμή και στέλνεται την επόμενη φορά.
     */
    @Override
    public synchronized void close() {
        System.out.println("Data stored up to " + clock.now());
    }

    /** Καταχωρεί διαχειριστή, υπάλληλο ή κωδικό προσφοράς και ελέγχει ύπαρξη πελάτη. */
    public void addAdministrator(Administrator administrator) {
        administrators.add(administrator);
    }

    public void addEmployee(PortEmployee employee) {
        employees.add(employee);
    }

    public boolean hasCustomer(String email) {
        return dao.getCustomerDAO().loadCustomer(email) != null;
    }

    public void addPromoCode(PromoCode promoCode) {
        promoCodes.put(promoCode.getCode().toUpperCase(), promoCode);
    }

    // ------------------------------------------------------------------
    // Λογαριασμοί → AccountController
    // ------------------------------------------------------------------

    @Override
    public Customer loginCustomer(String email, String password) {
        return accounts.login(email, password)
                .orElseThrow(() -> new IllegalArgumentException("Λάθος email ή κωδικός."));
    }

    @Override
    public Customer register(String fullName, String email, String password, String mobile,
                             NotificationChannel channel) {
        Customer customer = accounts.register(fullName, email, password, mobile, channel);
        accounts.logout(); // μετά την εγγραφή η οθόνη ζητά σύνδεση
        return customer;
    }

    @Override
    public Administrator loginAdmin(String email, String password) {
        for (Administrator a : administrators) {
            if (a.getEmail().equalsIgnoreCase(email.trim()) && a.checkPassword(password)) {
                return a;
            }
        }
        throw new IllegalArgumentException("Λάθος email ή κωδικός διαχειριστή.");
    }

    @Override
    public PortEmployee loginEmployee(String email, String password) {
        for (PortEmployee e : employees) {
            if (e.getEmail().equalsIgnoreCase(email.trim()) && e.checkPassword(password)) {
                return e;
            }
        }
        throw new IllegalArgumentException("Λάθος email ή κωδικός υπαλλήλου.");
    }

    @Override
    public void logout() {
        accounts.logout();
    }

    @Override
    public void addPaymentMethod(Customer customer, PaymentMethod method) {
        accounts.addPaymentMethod(customer, method);
    }

    @Override
    public void removePaymentMethod(Customer customer, PaymentMethod method) {
        accounts.removePaymentMethod(customer, method);
    }

    @Override
    public List<Booking> myBookings(Customer customer) {
        return accounts.getMyBookings(customer);
    }

    // ------------------------------------------------------------------
    // Κράτηση → BookingController, PaymentController
    // ------------------------------------------------------------------

    @Override
    public List<Port> getPorts() {
        return new ArrayList<>(dao.getPortDAO().loadPorts());
    }

    @Override
    public synchronized List<Sailing> search(Port from, Port to, LocalDate date) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Επιλέξτε λιμάνι αναχώρησης και άφιξης.");
        }
        if (from == to) {
            throw new IllegalArgumentException("Το λιμάνι αναχώρησης και άφιξης είναι το ίδιο.");
        }
        return bookings.search(from.getCode(), to.getCode(), date, clock.now());
    }

    @Override
    public synchronized List<Cabin> availableCabins(Sailing sailing, SeatCategory category) {
        return sailing.getShip().getCabins().stream()
                .filter(c -> c.category() == category && c.isAvailable(sailing))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized Booking hold(Customer customer, Sailing sailing, List<PassengerData> passengerData,
                                     List<VehicleData> vehicleData) {
        if (passengerData.isEmpty()) {
            throw new IllegalArgumentException("Προσθέστε τουλάχιστον έναν επιβάτη (BR-03).");
        }
        List<Passenger> passengers = new ArrayList<>();
        Map<Passenger, Cabin> cabins = new LinkedHashMap<>();
        for (PassengerData d : passengerData) {
            if (d.seatCategory.isCabin() && d.cabin == null) {
                throw new IllegalArgumentException("Επιλέξτε καμπίνα για: " + d.fullName + " (FR-BK-08).");
            }
            Passenger p = new Passenger(d.fullName, d.idNumber, d.category, d.seatCategory,
                    d.discountDocNumber, d.needsAssistance);
            passengers.add(p);
            if (d.cabin != null) {
                cabins.put(p, d.cabin);
            }
        }
        List<Vehicle> vehicles = new ArrayList<>();
        for (VehicleData v : vehicleData) {
            vehicles.add(new Vehicle(v.type, v.licensePlate, passengers.get(v.driverIndex)));
        }
        return bookings.createBooking(sailing, customer, SalesChannel.WEB, passengers, cabins, vehicles,
                null, clock.now());
    }

    @Override
    public synchronized void expireHold(Booking booking) {
        if (payments.isPaymentPending(booking)) {
            return; // ο πελάτης εγκρίνει την πληρωμή: οι θέσεις μένουν δεσμευμένες
        }
        bookings.expireHold(booking);
    }

    @Override
    public synchronized boolean applyPromo(Booking booking, String code) {
        if (payments.isPaymentPending(booking)) {
            throw new IllegalStateException("Η πληρωμή εκκρεμεί: το ποσό δεν αλλάζει πια.");
        }
        PromoCode promo = promoCodes.get(code.trim().toUpperCase());
        return promo != null && bookings.applyPromoCode(booking, promo, clock.now());
    }

    @Override
    public CostBreakdown cost(Booking booking) {
        FareCalculator.Breakdown b = bookings.getCostBreakdown(booking);
        int tickets = booking.getPassengers().size() + booking.getVehicles().size();
        return new CostBreakdown(b.baseFare(), b.discount(), b.fees(), tickets, b.total());
    }

    /**
     * Η πληρωμή σε τρία βήματα: έλεγχοι με το κλείδωμα, χρέωση στον πάροχο χωρίς αυτό (ώστε η
     * προσομοίωση να μην περιμένει το δίκτυο), και το αποτέλεσμα πάλι με το κλείδωμα.
     */
    @Override
    public PaymentAttempt startPayment(Booking booking, PaymentMethod method, String cvv) {
        if (method == null || !method.isValid()) {
            throw new IllegalArgumentException("Μη έγκυρα στοιχεία πληρωμής.");
        }
        PaymentAttempt attempt;
        synchronized (this) {
            attempt = payments.beginPayment(booking, method, clock.now());
        }
        if (attempt.getState() == PaymentAttempt.State.EXPIRED) {
            return attempt;
        }
        PaymentResult result;
        try {
            result = payments.charge(attempt, cvv);
        } catch (GatewayException e) {
            System.err.println("[ControllerFacade] Payment of " + booking.getCode() + ": " + e.getMessage());
            synchronized (this) {
                payments.unknownOutcome(attempt, clock.now());
            }
            return attempt;
        } catch (RuntimeException e) {
            synchronized (this) {
                payments.discard(attempt);
            }
            throw e;
        }
        synchronized (this) {
            payments.apply(attempt, result, clock.now());
        }
        return attempt;
    }

    /** Ένας έλεγχος IRIS. Αποτυχία ή άκυρη απάντηση = άγνωστη κατάσταση, ξανά στον επόμενο (§5.4). */
    @Override
    public void checkPayment(PaymentAttempt attempt) {
        if (attempt.getState() != PaymentAttempt.State.PENDING) {
            return;
        }
        PaymentResult result;
        try {
            result = payments.checkStatus(attempt);
        } catch (GatewayException | RuntimeException e) {
            System.err.println("[ControllerFacade] Check " + attempt.getChecks() + " of " + attempt.getReference()
                    + ": " + e.getMessage());
            return;
        }
        synchronized (this) {
            payments.apply(attempt, result, clock.now());
        }
    }

    @Override
    public synchronized void abandonPayment(PaymentAttempt attempt) {
        payments.abandon(attempt, clock.now());
    }

    @Override
    public synchronized void giveUpPayment(PaymentAttempt attempt) {
        payments.giveUp(attempt, clock.now());
    }

    @Override
    public double refundPreview(Booking booking) {
        // [Lab 8 — Strategy] ο ίδιος κανόνας που θα εφαρμόσει ο PaymentController στην ακύρωση
        return RefundStrategyFactory.getStrategyFor(booking).calculateRefund(booking, clock.now());
    }

    @Override
    public synchronized double cancelBooking(Booking booking) {
        if (booking.getStatus() != BookingStatus.PAID) {
            throw new IllegalStateException("Η κράτηση " + booking.getCode() + " δεν μπορεί να ακυρωθεί ("
                    + booking.getStatus() + ").");
        }
        return payments.cancelAndRefund(booking, clock.now());
    }

    // ------------------------------------------------------------------
    // Διαχειριστής → ScheduleController, OperatingPolicy
    // ------------------------------------------------------------------

    @Override
    public synchronized List<Sailing> getSailings() {
        LocalDateTime since = clock.now().minusDays(1);
        return dao.getSailingDAO().loadSailings().stream()
                .filter(s -> s.getEstimatedDeparture().isAfter(since))
                .sorted(Comparator.comparing(Sailing::getEstimatedDeparture).thenComparing(Sailing::getId))
                .collect(Collectors.toList());
    }

    @Override
    public List<Ship> getShips() {
        return new ArrayList<>(dao.getShipDAO().loadShips());
    }

    @Override
    public synchronized void changeSailingTime(Sailing sailing, LocalDateTime newDeparture) {
        if (newDeparture.isBefore(clock.now())) {
            throw new IllegalArgumentException("Η νέα ώρα είναι πριν από την τρέχουσα ώρα του συστήματος ("
                    + clock.now().format(TIME) + ").");
        }
        require(schedule.changeDepartureTime(sailing.getId(), newDeparture), sailing);
    }

    @Override
    public synchronized void delaySailing(Sailing sailing, LocalDateTime newDeparture) {
        if (!newDeparture.isAfter(sailing.getEstimatedDeparture())) {
            throw new IllegalArgumentException("Η νέα ώρα πρέπει να είναι μετά την τρέχουσα εκτιμώμενη.");
        }
        require(schedule.delaySailing(sailing.getId(), newDeparture), sailing);
    }

    @Override
    public synchronized boolean changeSailingShip(Sailing sailing, Ship ship) {
        return schedule.changeShip(sailing.getId(), ship.getCode());
    }

    @Override
    public synchronized int cancelSailing(Sailing sailing) {
        // Μετράμε πριν από την ακύρωση: μετά καμία κράτηση δεν είναι PAID.
        int paid = (int) sailing.getBookings().stream().filter(b -> b.getStatus() == BookingStatus.PAID).count();
        require(schedule.cancelSailing(sailing.getId()), sailing);
        return paid;
    }

    /** Ο ScheduleController επιστρέφει false όταν η κατάσταση του δρομολογίου δεν επιτρέπει την αλλαγή. */
    private static void require(boolean changed, Sailing sailing) {
        if (!changed) {
            throw new IllegalStateException("Το " + sailing.getId() + " δεν αλλάζει πλέον (κατάσταση: "
                    + sailing.getStatus() + ").");
        }
    }

    @Override
    public List<String> changeHistory() {
        return schedule.getHistory().stream().map(Object::toString).collect(Collectors.toList());
    }

    @Override
    public List<Route> getRoutes() {
        return new ArrayList<>(dao.getRouteDAO().loadRoutes());
    }

    @Override
    public List<SailingTemplate> getTemplates() {
        return new ArrayList<>(dao.getSailingTemplateDAO().loadSailingTemplates());
    }

    @Override
    public synchronized void changeCapacity(Ship ship, int deckSeats, int numberedSeats, int carSpaces,
                                            int motorcycleSpaces, int truckSpaces) {
        if (!schedule.setShipCapacity(ship.getCode(), deckSeats, numberedSeats, carSpaces, motorcycleSpaces,
                truckSpaces)) {
            throw new IllegalStateException("Δεν επιτρέπεται: υπάρχουν κρατήσεις που δεν χωρούν στη νέα "
                    + "χωρητικότητα του πλοίου " + ship.getName() + " (FR-ADM-05).");
        }
    }

    @Override
    public synchronized void changeFare(Route route, FareCategory category, Season season, double price) {
        if (!schedule.setFare(route.code(), category, season, price)) {
            throw new IllegalArgumentException("Ο ναύλος δεν μπορεί να είναι αρνητικός (FR-ADM-06).");
        }
    }

    @Override
    public synchronized int createSailings(SailingTemplate prototype, String newCode, LocalTime departureTime,
                                           LocalDate from, LocalDate to) {
        String code = newCode.trim().toUpperCase();
        if (!code.matches("[A-Z0-9]{2,10}")) {
            throw new IllegalArgumentException("Ο νέος κωδικός έχει 2 έως 10 λατινικά γράμματα ή αριθμούς (π.χ. T901).");
        }
        if (dao.getSailingTemplateDAO().loadSailingTemplate(code) != null) {
            throw new IllegalArgumentException("Υπάρχει ήδη πρότυπο με κωδικό " + code + ".");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("Η ημερομηνία «Έως» είναι πριν από την «Από».");
        }
        if (LocalDateTime.of(from, departureTime).isBefore(clock.now())) {
            throw new IllegalArgumentException("Η πρώτη αναχώρηση είναι πριν από την τρέχουσα ώρα του συστήματος ("
                    + clock.now().format(TIME) + ").");
        }
        List<Sailing> created = schedule.createSailings(prototype.getCode(), code, departureTime, from, to);
        if (created.isEmpty()) {
            throw new IllegalArgumentException("Το πρότυπο " + prototype.getCode()
                    + " δεν έχει δρομολόγιο σε αυτό το διάστημα.");
        }
        return created.size();
    }

    @Override
    public synchronized void undoChanges(int index) {
        if (!schedule.undoAfter(index)) {
            throw new IllegalStateException("Κάποια αλλαγή δεν αναιρείται πλέον: το δρομολόγιο έχει προχωρήσει "
                    + "ή οι κρατήσεις δεν χωρούν στο προηγούμενο πλοίο ή στην προηγούμενη χωρητικότητα.");
        }
    }

    @Override
    public List<String> getPriorityPolicies() {
        return Arrays.asList("FIFO", "COMMISSION", "CREDIT_LIMIT"); // τα ονόματα του PriorityPolicyFactory
    }

    @Override
    public synchronized void updatePolicy(int cancelDelayLimit, int freeCancelDelayLimit, int warningBeaufortLimit,
                             int holdDuration, String agencyPriority) {
        OperatingPolicy.getInstance().update(cancelDelayLimit, freeCancelDelayLimit, warningBeaufortLimit,
                holdDuration, agencyPriority);
        storeSettings();
    }

    // ------------------------------------------------------------------
    // Προσομοίωση → SimulationEngine
    // ------------------------------------------------------------------

    @Override
    public void startSimulation(LocalDateTime from, LocalDateTime to) {
        synchronized (this) {
            if (!to.isAfter(from)) {
                throw new IllegalArgumentException("Η λήξη πρέπει να είναι μετά την έναρξη.");
            }
            if (Duration.between(from, to).toMinutes() % 60 != 0) {
                throw new IllegalArgumentException("Η διάρκεια της προσομοίωσης πρέπει να είναι σε ακέραιες ώρες.");
            }
            if (simulatedUntil != null && from.isBefore(simulatedUntil)) {
                throw new IllegalArgumentException("Η προσομοίωση έχει ήδη φτάσει στις " + simulatedUntil.format(TIME)
                        + " και τα δρομολόγια δεν γυρίζουν πίσω.\nΣυνεχίστε από εκεί, ή ανοίξτε ξανά την εφαρμογή.");
            }
            completePastSailings(from);
        }
        engine.start(from, to); // Monitor: περιμένει το βήμα που τρέχει, χωρίς να κρατά την facade
        synchronized (this) {
            stepNumber = 0;
        }
    }

    /**
     * Όσα αναχώρησαν πριν από την έναρξη περνούν στην τελική τους κατάσταση. Θα το έκανε και το
     * πρώτο βήμα, αλλά έτσι δείχνει μόνο ό,τι αλλάζει μέσα στην ώρα του.
     */
    private void completePastSailings(LocalDateTime from) {
        for (Sailing s : dao.getSailingDAO().loadSailings()) {
            if (s.getEstimatedDeparture().isBefore(from) && checkIn.update(s, from)) {
                dao.getSailingDAO().storeSailing(s);
                for (Booking b : s.getBookings()) {
                    dao.getBookingDAO().storeBooking(b); // COMPLETED ή NO_SHOW
                }
            }
        }
    }

    @Override
    public boolean hasNextStep() {
        return engine.hasNext();
    }

    // [Lab 10 — Monitor Object] Οι τρεις επόμενες δεν είναι synchronized: αν το νήμα της προσομοίωσης
    // περίμενε κρατώντας το κλείδωμα του facade, καμία άλλη οθόνη δεν θα δούλευε στην παύση.

    @Override
    public void awaitTurn() {
        engine.awaitTurn();
    }

    @Override
    public void pauseSimulation() {
        engine.pause();
    }

    @Override
    public void resumeSimulation() {
        engine.resume();
    }

    @Override
    public List<String> step() {
        // Όχι synchronized: ο engine παίρνει το κλείδωμα της facade μόνο για την τοπική
        // επεξεργασία. Το ρολόι πάει στο τέλος του βήματος μόνο αν το βήμα πετύχει.
        synchronized (this) {
            stepLines.clear();
        }
        if (engine.hasNext()) {
            engine.step(); // στο τέλος του βήματος ο engine καλεί την update
        }
        synchronized (this) {
            return new ArrayList<>(stepLines);
        }
    }

    @Override
    public LocalDateTime currentTime() {
        return clock.now();
    }

    @Override
    public LocalDateTime suggestedSimulationEnd() {
        return suggestedEnd;
    }

    /** [Lab 10 — Observer] Καλείται από τον {@link SimulationEngine} μετά από κάθε βήμα. */
    @Override
    public synchronized void update(StepResult result) {
        simulatedUntil = result.to();
        stepNumber++;
        storeSettings();
        stepLines.add("── Βήμα " + stepNumber + " · " + result.to().format(TIME) + " ──");
        if (!result.weatherAvailable()) {
            stepLines.add("  (!) Η υπηρεσία καιρού δεν απάντησε. Ισχύουν τα τελευταία γνωστά δελτία· "
                    + "θα ζητηθούν ξανά στο επόμενο βήμα.");
        }
        if (result.weatherReports() > 0) {
            stepLines.add("  Νέα δελτία καιρού: " + result.weatherReports());
        }
        stepLines.addAll(stepNotes);
        stepNotes.clear();
        for (SailingChange c : result.changes()) {
            if (c.before() != c.after() || c.weatherChanged() || c.warning()) {
                stepLines.add("  " + describe(c));
            }
        }
        if (stepLines.size() == 1) {
            stepLines.add("  (καμία αλλαγή)");
        }
        LocalDate day = result.from().toLocalDate();
        if (result.to().toLocalDate().isAfter(day)) {
            boolean written = ReportGenerator.writeDailyReports(day); // FR-REP-01..05: στο τέλος κάθε ημέρας
            stepLines.add(written
                    ? "  Ημερήσιες αναφορές " + day.format(DAY) + " στον φάκελο data/out"
                    : "  (!) Κάποια αναφορά της " + day.format(DAY) + " δεν γράφτηκε στον φάκελο data/out");
        }
    }

    /** Μορφοποιεί σε κείμενο τις αλλαγές ενός δρομολογίου για το log της προσομοίωσης. */
    private static String describe(SailingChange c) {
        StringBuilder sb = new StringBuilder(c.sailingId()).append(':');
        if (c.before() != c.after()) {
            sb.append(' ').append(c.before()).append(" → ").append(c.after());
        }
        if (c.cancelled()) {
            sb.append(" λόγω καιρού (επιστροφή 100%)");
        } else if (c.weatherChanged()) {
            sb.append(" νέα αναχώρηση ").append(c.estimatedDeparture().format(TIME));
            if (c.freeCancellationAllowed()) {
                sb.append(" (δωρεάν ακύρωση)");
            }
        }
        if (c.warning()) {
            sb.append(" πιθανή διαταραχή λόγω ανέμων");
        }
        return sb.toString();
    }

    /** Καταγράφει στο log του βήματος τις κρατήσεις που έληξαν. */
    private void noteExpired(List<Booking> expired) {
        for (Booking b : expired) {
            stepNotes.add("  Λήξη δέσμευσης κράτησης " + b.getCode());
        }
    }

    /** Επεξεργάζεται τα αιτήματα πρακτορείων που ανακτήθηκαν στο βήμα και σημειώνει τυχόν αποτυχία σύνδεσης. */
    private void processAgencies(LocalDateTime to) {
        for (AgencyResult r : agencies.processFetched(to)) {
            stepNotes.add("  Αίτημα πρακτορείου " + r.getRequestId() + ": " + r.getStatus()
                    + (r.getBookingCode() != null ? " (κράτηση " + r.getBookingCode() + ")" : "")
                    + (r.getReason() != null ? " – " + r.getReason() : ""));
        }
        if (agencies.getLastSuccessfulTo().isBefore(to)) {
            stepNotes.add("  (!) Το Agency Service δεν απάντησε. Τα αιτήματα θα ζητηθούν ξανά στο επόμενο βήμα.");
        }
    }

    // ------------------------------------------------------------------
    // Υπάλληλος λιμένα → CheckInController
    // ------------------------------------------------------------------

    @Override
    public synchronized List<Sailing> sailingsFor(PortEmployee employee) {
        LocalDateTime now = clock.now();
        return getSailings().stream()
                .filter(s -> s.getRoute().getDeparturePort() == employee.getPort())
                .filter(s -> s.isPreDeparture() || s.getStatus() == SailingStatus.DELAYED)
                .filter(s -> !s.getEstimatedDeparture().isBefore(now)
                        && s.getEstimatedDeparture().isBefore(now.plusDays(2)))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized List<Passenger> passengersOf(PortEmployee employee, Sailing sailing) {
        employee.getPassengerList(sailing); // ελέγχει το λιμάνι του υπαλλήλου (NFR-08)
        return sailing.getBookings().stream()
                .filter(b -> b.getStatus() == BookingStatus.PAID)
                .flatMap(b -> b.getActivePassengers().stream())
                .collect(Collectors.toList());
    }

    @Override
    public synchronized List<Vehicle> vehiclesOf(PortEmployee employee, Sailing sailing) {
        employee.getPassengerList(sailing); // ελέγχει το λιμάνι του υπαλλήλου (NFR-08)
        return sailing.getBookings().stream()
                .filter(b -> b.getStatus() == BookingStatus.PAID)
                .flatMap(b -> b.getActiveVehicles().stream())
                .collect(Collectors.toList());
    }

    @Override
    public synchronized void checkInPassenger(PortEmployee employee, Passenger passenger) {
        if (passenger.isBoarded()) {
            throw new IllegalStateException(passenger.getFullName() + ": έχει ήδη επιβιβαστεί.");
        }
        for (Ticket t : passenger.getBooking().getTickets()) {
            if (t.getPassenger() == passenger) {
                checkIn(employee, passenger.getBooking(), t);
            }
        }
    }

    @Override
    public synchronized void checkInVehicle(PortEmployee employee, Vehicle vehicle) {
        if (vehicle.isBoarded()) {
            throw new IllegalStateException("Το όχημα " + vehicle.getLicensePlate() + " έχει ήδη επιβιβαστεί.");
        }
        for (Ticket t : vehicle.getBooking().getTickets()) {
            if (t.getVehicle() == vehicle) {
                checkIn(employee, vehicle.getBooking(), t);
            }
        }
    }

    /** Εκτελεί check-in ενός εισιτηρίου και αποθηκεύει την κράτηση μέσω DAO. */
    private void checkIn(PortEmployee employee, Booking booking, Ticket ticket) {
        checkIn.checkIn(employee, booking.getSailing(), ticket.getNumber(), clock.now());
        dao.getBookingDAO().storeBooking(booking);
    }
}
