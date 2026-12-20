package gr.tuc.tuclines.controller.gui;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.controller.simulation.SimulationClock;
import gr.tuc.tuclines.integration.payment.FakePaymentProvider;
import gr.tuc.tuclines.integration.payment.PaymentProvider;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.PassengerCategory;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.finance.PromoType;
import gr.tuc.tuclines.model.finance.TransactionType;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.model.users.Administrator;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.model.users.PortEmployee;
import gr.tuc.tuclines.persistence.DAOFactory;

/**
 * Προσωρινή υλοποίηση του {@link TucLinesFacade} με ψεύτικα δεδομένα στη μνήμη
 * (καταμερισμός, ρόλος 5: «Μέχρι να είναι έτοιμοι, οι οθόνες δουλεύουν με ψεύτικα δεδομένα»).
 *
 * <p>Χρησιμοποιεί μόνο το model, το DAOFactory, τον FakePaymentProvider και τον
 * NotificationService. Οι κανόνες (εκπτώσεις, επιστροφές, μεταβάσεις καταστάσεων) τρέχουν
 * από τις μεθόδους των entities, άρα οι οθόνες δείχνουν ήδη σωστά ποσά.
 *
 * <p>Λογαριασμοί δοκιμής: δες {@link #DEMO_ACCOUNTS}.
 */
public class DemoFacade implements TucLinesFacade {

    /** Εμφανίζεται στην αρχική οθόνη για να ξέρει ο χρήστης με τι να συνδεθεί. */
    public static final String DEMO_ACCOUNTS =
            "Πελάτης: demo@tuclines.gr / demo12345   ·   Υπάλληλος (Χανιά): chania@tuclines.gr / port12345"
            + "   ·   Διαχειριστής: admin@tuclines.gr / admin12345";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final DAOFactory dao;
    private final NotificationService notifications;
    private final PaymentProvider paymentProvider = new FakePaymentProvider();
    private final SimulationClock clock = SimulationClock.getInstance();

    private final List<Port> ports = new ArrayList<>();
    private final List<Ship> ships = new ArrayList<>();
    private final List<Administrator> admins = new ArrayList<>();
    private final List<PortEmployee> employees = new ArrayList<>();
    private final Map<String, PromoCode> promoCodes = new HashMap<>();
    /** Με ποια μέθοδο πληρώθηκε κάθε κράτηση: εκεί γίνεται η επιστροφή (FR-PAY-02). */
    private final Map<Booking, PaymentMethod> paidWith = new HashMap<>();

    private int bookingSeq;
    private LocalDateTime simEnd;
    private int simStep;

    public DemoFacade(DAOFactory dao, NotificationService notifications) {
        this.dao = Objects.requireNonNull(dao, "dao");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
        clock.set(LocalDateTime.now().truncatedTo(ChronoUnit.HOURS));
        seed();
    }

    // ==================================================================
    // Λογαριασμοί
    // ==================================================================

    @Override
    public Customer loginCustomer(String email, String password) {
        Customer c = dao.getCustomerDAO().find(normalize(email)).orElse(null);
        if (c == null || !c.checkPassword(password)) {
            throw new IllegalArgumentException("Λάθος email ή κωδικός.");
        }
        return c;
    }

    @Override
    public Customer register(String fullName, String email, String password, String mobile,
                             NotificationChannel channel) {
        if (dao.getCustomerDAO().find(normalize(email)).isPresent()) {
            throw new IllegalArgumentException("Υπάρχει ήδη λογαριασμός με το email " + email + ".");
        }
        Customer c = new Customer(fullName, email, password, mobile, channel);
        dao.getCustomerDAO().save(c);
        return c;
    }

    @Override
    public Administrator loginAdmin(String email, String password) {
        return admins.stream()
                .filter(a -> a.getEmail().equals(normalize(email)) && a.checkPassword(password))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Λάθος email ή κωδικός διαχειριστή."));
    }

    @Override
    public PortEmployee loginEmployee(String email, String password) {
        return employees.stream()
                .filter(e -> e.getEmail().equals(normalize(email)) && e.checkPassword(password))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Λάθος email ή κωδικός υπαλλήλου."));
    }

    @Override
    public void addPaymentMethod(Customer customer, PaymentMethod method) {
        customer.addPaymentMethod(method);
    }

    @Override
    public void removePaymentMethod(Customer customer, PaymentMethod method) {
        customer.removePaymentMethod(method);
    }

    // ==================================================================
    // Κράτηση
    // ==================================================================

    @Override
    public List<Port> getPorts() {
        return new ArrayList<>(ports);
    }

    @Override
    public List<Sailing> search(Port from, Port to, LocalDate date) {
        Objects.requireNonNull(from, "Επιλέξτε λιμάνι αναχώρησης");
        Objects.requireNonNull(to, "Επιλέξτε λιμάνι άφιξης");
        if (from == to) {
            throw new IllegalArgumentException("Το λιμάνι αναχώρησης και άφιξης είναι το ίδιο.");
        }
        LocalDateTime now = clock.now();
        return dao.getSailingDAO().findAll().stream()
                .filter(s -> s.getRoute().getDeparturePort() == from && s.getRoute().getArrivalPort() == to)
                .filter(s -> s.getEstimatedDeparture().toLocalDate().equals(date))
                .filter(s -> s.salesOpen(now, false))
                .sorted(Comparator.comparing(Sailing::getEstimatedDeparture))
                .collect(Collectors.toList());
    }

    @Override
    public List<Cabin> availableCabins(Sailing sailing, SeatCategory category) {
        return sailing.getShip().getCabins().stream()
                .filter(c -> c.category() == category && c.isAvailable(sailing))
                .collect(Collectors.toList());
    }

    @Override
    public Booking hold(Customer customer, Sailing sailing, List<PassengerData> passengers, List<VehicleData> vehicles) {
        LocalDateTime now = clock.now();
        if (passengers.isEmpty()) {
            throw new IllegalArgumentException("Προσθέστε τουλάχιστον έναν επιβάτη (BR-03).");
        }
        if (!sailing.salesOpen(now, !vehicles.isEmpty())) {
            throw new IllegalStateException(vehicles.isEmpty()
                    ? "Οι πωλήσεις για το δρομολόγιο έχουν κλείσει."
                    : "Οι πωλήσεις οχημάτων κλείνουν 1 ώρα πριν την αναχώρηση (FR-CHK-04).");
        }
        // Πρώτα όλοι οι έλεγχοι, ώστε μια λάθος φόρμα να μη δημιουργεί κράτηση.
        List<Passenger> added = new ArrayList<>();
        for (PassengerData d : passengers) {
            added.add(new Passenger(d.fullName, d.idNumber, d.category, d.seatCategory,
                    d.discountDocNumber, d.needsAssistance));
            if (d.seatCategory.isCabin() && d.cabin == null) {
                throw new IllegalArgumentException("Επιλέξτε καμπίνα για τον/την " + d.fullName + " (FR-BK-08).");
            }
        }
        for (VehicleData v : vehicles) {
            if (!added.get(v.driverIndex).occupiesSeat()) {
                throw new IllegalArgumentException("Βρέφος δεν μπορεί να είναι οδηγός (BR-03).");
            }
        }
        requireCapacity(sailing, passengers, vehicles);

        Booking booking = Booking.forCustomer(nextBookingCode(), sailing, customer, SalesChannel.WEB, now);
        try {
            for (int i = 0; i < added.size(); i++) {
                booking.addPassenger(added.get(i));
                if (passengers.get(i).cabin != null) {
                    added.get(i).assignCabin(passengers.get(i).cabin);
                }
            }
            for (VehicleData v : vehicles) {
                booking.addVehicle(new Vehicle(v.type, v.licensePlate, added.get(v.driverIndex)));
            }
            requireCapacity(sailing);
            booking.calculateTotal();
        } catch (RuntimeException e) {
            booking.expire(); // αποδέσμευση θέσεων: η κράτηση δεν ολοκληρώθηκε
            throw e;
        }
        dao.getBookingDAO().save(booking);
        return booking;
    }

    /** NFR-07: χωράει η κράτηση; (καμπίνα = μία μονάδα, τα βρέφη δεν πιάνουν θέση) */
    private static void requireCapacity(Sailing sailing, List<PassengerData> passengers, List<VehicleData> vehicles) {
        for (SeatCategory c : SeatCategory.values()) {
            long needed = c.isCabin()
                    ? passengers.stream().filter(p -> p.seatCategory == c && p.cabin != null).map(p -> p.cabin).distinct().count()
                    : passengers.stream().filter(p -> p.seatCategory == c && !p.category.isInfant()).count();
            if (needed > sailing.availableSeats(c)) {
                throw new IllegalStateException("Δεν υπάρχουν αρκετές διαθέσιμες θέσεις " + c
                        + " (διαθέσιμες: " + sailing.availableSeats(c) + ").");
            }
        }
        for (VehicleType t : VehicleType.values()) {
            long needed = vehicles.stream().filter(v -> v.type == t).count();
            if (needed > sailing.availableSpaces(t)) {
                throw new IllegalStateException("Δεν υπάρχουν διαθέσιμες θέσεις οχήματος " + t + ".");
            }
        }
    }

    /** NFR-07: zero overbooking. Η κράτηση έχει ήδη μπει στο απόθεμα, άρα αρνητικό = δεν χωράει. */
    private static void requireCapacity(Sailing sailing) {
        for (SeatCategory c : SeatCategory.values()) {
            if (sailing.availableSeats(c) < 0) {
                throw new IllegalStateException("Δεν υπάρχουν αρκετές διαθέσιμες θέσεις " + c + ".");
            }
        }
        for (VehicleType t : VehicleType.values()) {
            if (sailing.availableSpaces(t) < 0) {
                throw new IllegalStateException("Δεν υπάρχουν διαθέσιμες θέσεις οχήματος " + t + ".");
            }
        }
    }

    @Override
    public void expireHold(Booking booking) {
        if (booking.getStatus() == BookingStatus.HELD) {
            booking.expire();
        }
    }

    @Override
    public boolean applyPromo(Booking booking, String code) {
        PromoCode promo = code == null ? null : promoCodes.get(code.trim().toUpperCase());
        if (promo == null || !promo.isActive(clock.now().toLocalDate())) {
            return false;
        }
        booking.setPromoCode(promo);
        booking.calculateTotal();
        return true;
    }

    @Override
    public CostBreakdown cost(Booking booking) {
        double fares = 0;
        double afterDiscount = 0;
        for (Passenger p : booking.getPassengers()) {
            fares += p.baseFare();
            afterDiscount += p.calculateFare();
        }
        for (Vehicle v : booking.getVehicles()) {
            fares += v.calculateFare();
            afterDiscount += v.calculateFare();
        }
        int tickets = booking.getPassengers().size() + booking.getVehicles().size();
        return new CostBreakdown(BusinessRules.round2(fares), BusinessRules.round2(fares - afterDiscount),
                booking.totalFees(), tickets, booking.calculateTotal());
    }

    @Override
    public void pay(Booking booking, PaymentMethod method) {
        LocalDateTime now = clock.now();
        if (method == null || !method.isValid()) {
            throw new IllegalArgumentException("Μη έγκυρα στοιχεία πληρωμής.");
        }
        if (booking.isExpired(now)) {
            booking.expire();
            throw new IllegalStateException("Ο χρόνος δέσμευσης έληξε. Κάντε ξανά την κράτηση.");
        }
        double total = booking.calculateTotal();
        String ref = paymentProvider.charge(method, total, booking.getCode());
        if (ref == null) {
            throw new IllegalStateException("Η πληρωμή απορρίφθηκε από τον πάροχο.");
        }
        booking.confirmPayment(now);
        new FinancialTransaction(TransactionType.PAYMENT, total, now, "Πληρωμή κράτησης " + booking.getCode(),
                ref, booking, null);
        paidWith.put(booking, method);
        notifications.notifyETicket(booking);
    }

    @Override
    public double refundPreview(Booking booking) {
        return booking.calculateRefund(clock.now());
    }

    @Override
    public double cancelBooking(Booking booking) {
        LocalDateTime now = clock.now();
        if (booking.getStatus() == BookingStatus.HELD) {
            booking.cancel();
            return 0;
        }
        if (booking.getStatus() != BookingStatus.PAID) {
            throw new IllegalStateException("Η κράτηση " + booking.getCode() + " δεν μπορεί να ακυρωθεί ("
                    + booking.getStatus() + ").");
        }
        if (!booking.getSailing().isPreDeparture() && booking.getSailing().getStatus() != SailingStatus.DELAYED) {
            throw new IllegalStateException("Το δρομολόγιο έχει ήδη αναχωρήσει.");
        }
        double refund = booking.calculateRefund(now);
        booking.cancel();
        refund(booking, refund, "Ακύρωση από τον πελάτη", now);
        return refund;
    }

    private void refund(Booking booking, double amount, String reason, LocalDateTime now) {
        if (amount <= 0) {
            return;
        }
        PaymentMethod m = paidWith.getOrDefault(booking, new PaymentMethod(PaymentType.IRIS, "wallet"));
        String ref = paymentProvider.refund(m, amount, booking.getCode());
        new FinancialTransaction(TransactionType.REFUND, amount, now, reason, ref, booking, null);
        notifications.notifyRefund(booking, amount);
    }

    // ==================================================================
    // Διαχειριστής
    // ==================================================================

    @Override
    public List<Sailing> getSailings() {
        return dao.getSailingDAO().findAll().stream()
                .sorted(Comparator.comparing(Sailing::getEstimatedDeparture))
                .collect(Collectors.toList());
    }

    @Override
    public List<Ship> getShips() {
        return new ArrayList<>(ships);
    }

    @Override
    public void changeSailingTime(Sailing sailing, LocalDateTime newDeparture) {
        sailing.changeTime(newDeparture);
        notifications.notifyDisruption(NotificationType.TIME_CHANGE, sailing);
    }

    @Override
    public void delaySailing(Sailing sailing, LocalDateTime newDeparture) {
        if (!newDeparture.isAfter(sailing.getEstimatedDeparture())) {
            throw new IllegalArgumentException("Η νέα ώρα πρέπει να είναι μετά την τρέχουσα εκτιμώμενη.");
        }
        sailing.delay(newDeparture);
        if (sailing.delayMinutes() >= OperatingPolicy.getInstance().getCancelDelayLimit()) {
            cancelSailing(sailing); // FR-OPS-03: καθυστέρηση ≥ 3 ώρες → ακύρωση
        } else {
            notifications.notifyDisruption(NotificationType.DELAY, sailing);
        }
    }

    @Override
    public boolean changeSailingShip(Sailing sailing, Ship ship) {
        return sailing.changeShip(ship);
    }

    @Override
    public int cancelSailing(Sailing sailing) {
        LocalDateTime now = clock.now();
        sailing.cancel();
        notifications.notifyDisruption(NotificationType.CANCELLATION, sailing);
        int refunded = 0;
        for (Booking b : new ArrayList<>(sailing.getBookings())) {
            if (b.getStatus() == BookingStatus.PAID) {
                double amount = b.calculateRefund(now); // 100% + τέλος (FR-PAY-03)
                b.cancel();
                refund(b, amount, "Ακύρωση δρομολογίου " + sailing.getId(), now);
                refunded++;
            } else if (b.getStatus() == BookingStatus.HELD) {
                b.expire();
            }
        }
        return refunded;
    }

    @Override
    public List<String> getPriorityPolicies() {
        // Οι στρατηγικές του ρόλου 2 (controller/agency/priority). Νέα στρατηγική = νέο όνομα εδώ.
        List<String> names = new ArrayList<>();
        names.add("FIFO");
        return names;
    }

    @Override
    public void updatePolicy(int cancelDelayLimit, int freeCancelDelayLimit, int warningBeaufortLimit,
                             int holdDuration, String agencyPriority) {
        OperatingPolicy.getInstance().update(cancelDelayLimit, freeCancelDelayLimit, warningBeaufortLimit,
                holdDuration, agencyPriority);
    }

    @Override
    public void startSimulation(LocalDateTime from, LocalDateTime to) {
        if (!to.isAfter(from)) {
            throw new IllegalArgumentException("Η λήξη πρέπει να είναι μετά την έναρξη.");
        }
        clock.set(from);
        simEnd = to;
        simStep = 0;
    }

    @Override
    public boolean hasNextStep() {
        return simEnd != null && clock.now().isBefore(simEnd);
    }

    /**
     * Ψεύτικο ωριαίο βήμα. Ο πραγματικός βρόχος (καιρός → λήξεις → πρακτορεία → μεταβάσεις →
     * επιστροφές/ειδοποιήσεις → αποστολή) είναι του SimulationEngine (ρόλος 3). Εδώ γίνονται
     * μόνο οι χρονικές μεταβάσεις, ώστε να φαίνονται αποτελέσματα στην οθόνη (FR-SIM-03).
     */
    @Override
    public List<String> step() {
        if (!hasNextStep()) {
            throw new IllegalStateException("Η προσομοίωση έχει τελειώσει.");
        }
        List<String> lines = new ArrayList<>();
        LocalDateTime t = clock.advance(Duration.ofHours(1));
        simStep++;
        lines.add("── Βήμα " + simStep + " · " + t.format(TIME) + " ──");

        for (Booking b : dao.getBookingDAO().findAll()) {
            if (b.isExpired(t)) {
                b.expire();
                lines.add("  Λήξη δέσμευσης κράτησης " + b.getCode());
            }
        }
        for (Sailing s : getSailings()) {
            LocalDateTime dep = s.getEstimatedDeparture();
            if (s.getStatus() == SailingStatus.SCHEDULED
                    && !t.isBefore(dep.minusHours(BusinessRules.CHECK_IN_OPENS_HOURS_BEFORE))) {
                s.openCheckIn();
                int n = notifications.notifyCheckInOpen(s);
                lines.add("  " + s.getId() + ": SCHEDULED → CHECK_IN_OPEN (" + n + " υπενθυμίσεις)");
            }
            if (s.getStatus() == SailingStatus.CHECK_IN_OPEN
                    && !t.isBefore(dep.minusMinutes(BusinessRules.PASSENGER_SALES_CLOSE_MINUTES))) {
                s.closeCheckIn();
                lines.add("  " + s.getId() + ": CHECK_IN_OPEN → CHECK_IN_CLOSED");
            }
            if (s.getStatus() == SailingStatus.CHECK_IN_CLOSED && !t.isBefore(dep)) {
                s.depart();
                s.getBookings().stream().filter(b -> b.getStatus() == BookingStatus.PAID)
                        .forEach(Booking::onSailingDeparted);
                lines.add("  " + s.getId() + ": CHECK_IN_CLOSED → DEPARTED");
            }
            if (s.getStatus() == SailingStatus.DEPARTED && !t.isBefore(s.getEstimatedArrival())) {
                s.complete();
                lines.add("  " + s.getId() + ": DEPARTED → COMPLETED");
            }
        }
        if (lines.size() == 1) {
            lines.add("  (καμία αλλαγή)");
        }
        return lines;
    }

    @Override
    public LocalDateTime currentTime() {
        return clock.now();
    }

    // ==================================================================
    // Υπάλληλος λιμένα
    // ==================================================================

    @Override
    public List<Sailing> sailingsFor(PortEmployee employee) {
        LocalDateTime now = clock.now();
        return getSailings().stream()
                .filter(s -> s.getRoute().getDeparturePort() == employee.getPort())
                .filter(s -> s.isPreDeparture() || s.getStatus() == SailingStatus.DELAYED)
                .filter(s -> s.getEstimatedDeparture().isBefore(now.plusDays(2)))
                .collect(Collectors.toList());
    }

    @Override
    public List<Passenger> passengersOf(PortEmployee employee, Sailing sailing) {
        return employee.getPassengerList(sailing);
    }

    @Override
    public List<Vehicle> vehiclesOf(PortEmployee employee, Sailing sailing) {
        employee.getPassengerList(sailing); // ίδιος έλεγχος λιμανιού (NFR-08)
        return sailing.getBookings().stream()
                .filter(b -> b.getStatus() == BookingStatus.PAID)
                .flatMap(b -> b.getVehicles().stream())
                .collect(Collectors.toList());
    }

    @Override
    public void checkInPassenger(PortEmployee employee, Passenger passenger) {
        if (passenger.isBoarded()) {
            throw new IllegalStateException(passenger.getFullName() + " έχει ήδη επιβιβαστεί.");
        }
        employee.checkInPassenger(passenger);
    }

    @Override
    public void checkInVehicle(PortEmployee employee, Vehicle vehicle) {
        if (vehicle.isBoarded()) {
            throw new IllegalStateException("Το όχημα " + vehicle.getLicensePlate() + " έχει ήδη επιβιβαστεί.");
        }
        employee.checkInVehicle(vehicle, clock.now());
    }

    // ==================================================================
    // Ψεύτικα δεδομένα
    // ==================================================================

    private String nextBookingCode() {
        bookingSeq++;
        return String.format("TL%05d", bookingSeq);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private void seed() {
        Port chq = port("CHQ", "Χανιά");
        Port pir = port("PIR", "Πειραιάς");
        Port her = port("HER", "Ηράκλειο");
        Port jtr = port("JTR", "Σαντορίνη");

        Ship kydon = new Ship("KYD", "Κύδων", 900, 450, 220, 60, 40, 0);
        for (int i = 1; i <= 20; i++) {
            kydon.addCabin("A" + i, 2);
        }
        for (int i = 1; i <= 10; i++) {
            kydon.addCabin("B" + i, 4);
        }
        Ship festos = new Ship("FES", "Φαιστός", 800, 400, 200, 50, 30, 0);
        for (int i = 1; i <= 15; i++) {
            festos.addCabin("C" + i, 2);
        }
        for (int i = 1; i <= 8; i++) {
            festos.addCabin("D" + i, 4);
        }
        Ship aradaina = new Ship("ARA", "Αράδαινα", 300, 120, 40, 20, 0, 7); // 7 Bf (BR-05)
        ships.add(kydon);
        ships.add(festos);
        ships.add(aradaina);

        Route chqPir = route(chq, pir, 540, 40, 52, 150, 115, 95, 30, 260);
        Route pirChq = route(pir, chq, 540, 40, 52, 150, 115, 95, 30, 260);
        Route herPir = route(her, pir, 570, 42, 55, 160, 120, 98, 32, 270);
        Route pirHer = route(pir, her, 570, 42, 55, 160, 120, 98, 32, 270);
        Route herJtr = route(her, jtr, 120, 25, 32, 0, 0, 60, 20, 0);
        Route jtrHer = route(jtr, her, 120, 25, 32, 0, 0, 60, 20, 0);

        LocalDate today = clock.now().toLocalDate();
        LocalDate until = today.plusDays(14);
        List<SailingTemplate> templates = new ArrayList<>();
        templates.add(new SailingTemplate("T101", chqPir, kydon, LocalTime.of(21, 0), "1111111", today, until));
        templates.add(new SailingTemplate("T102", pirChq, kydon, LocalTime.of(21, 30), "1111111", today, until));
        templates.add(new SailingTemplate("T201", herPir, festos, LocalTime.of(21, 30), "1111111", today, until));
        templates.add(new SailingTemplate("T202", pirHer, festos, LocalTime.of(22, 0), "1111111", today, until));
        templates.add(new SailingTemplate("T301", herJtr, aradaina, LocalTime.of(9, 0), "1010101", today, until));
        templates.add(new SailingTemplate("T302", jtrHer, aradaina, LocalTime.of(17, 0), "1010101", today, until));
        for (SailingTemplate t : templates) {
            for (Sailing s : t.generateSailings(today, until)) {
                if (s.getScheduledDeparture().isAfter(clock.now())) {
                    dao.getSailingDAO().save(s);
                }
            }
        }

        dao.getAgencyDAO().save(new Agency("AEGH", "Aegean Holidays", 0.08, 10_000, 0));
        dao.getAgencyDAO().save(new Agency("CRTR", "Creta Travel", 0.10, 15_000, 0));

        promoCodes.put("TUC10", new PromoCode("TUC10", PromoType.PERCENTAGE, 10, today.plusYears(1)));
        promoCodes.put("WELCOME5", new PromoCode("WELCOME5", PromoType.FIXED_AMOUNT, 5, today.plusYears(1)));

        admins.add(new Administrator("Διαχειριστής TUC Lines", "admin@tuclines.gr", "admin12345", "Επιχειρήσεις"));
        employees.add(new PortEmployee("Μαρία Παπαδάκη", "chania@tuclines.gr", "port12345", "E-001", chq));
        employees.add(new PortEmployee("Νίκος Σταυρακάκης", "heraklion@tuclines.gr", "port12345", "E-002", her));

        Customer demo = register("Γιώργος Δημητρίου", "demo@tuclines.gr", "demo12345", "6912345678",
                NotificationChannel.IN_APP);
        PaymentMethod visa = new PaymentMethod(PaymentType.CARD, "4111 1111 1111 1111");
        demo.addPaymentMethod(visa);

        // Έκτακτο δρομολόγιο Χανιά → Πειραιάς σε 2 ώρες, με ανοιχτό check-in, για την οθόνη υπαλλήλου.
        LocalDateTime soon = clock.now().plusHours(2);
        Sailing extra = new Sailing("X900-" + soon.format(DateTimeFormatter.BASIC_ISO_DATE), chqPir, kydon, null, soon);
        dao.getSailingDAO().save(extra);
        List<PassengerData> family = new ArrayList<>();
        family.add(new PassengerData("Γιώργος Δημητρίου", "AK123456", PassengerCategory.NONE, SeatCategory.SEAT,
                null, false, null));
        family.add(new PassengerData("Ελένη Δημητρίου", "AM654321", PassengerCategory.RESIDENT, SeatCategory.SEAT,
                "ΔΗΜ-2041", false, null));
        List<VehicleData> car = new ArrayList<>();
        car.add(new VehicleData(VehicleType.CAR, "ΧΝΖ-1994", 0, "Γιώργος Δημητρίου"));
        pay(hold(demo, extra, family, car), visa);
        extra.openCheckIn();

        // Μελλοντική κράτηση, για τη δοκιμή ακύρωσης στην οθόνη «Οι κρατήσεις μου».
        dao.getSailingDAO().findAll().stream()
                .filter(s -> s.getTemplate() != null && s.getTemplate().getCode().equals("T101"))
                .filter(s -> s.getScheduledDeparture().isAfter(clock.now().plusDays(8)))
                .findFirst()
                .ifPresent(s -> {
                    List<PassengerData> one = new ArrayList<>();
                    one.add(new PassengerData("Γιώργος Δημητρίου", "AK123456", PassengerCategory.NONE,
                            SeatCategory.DECK, null, false, null));
                    pay(hold(demo, s, one, new ArrayList<>()), visa);
                });
    }

    private Port port(String code, String name) {
        Port p = new Port(code, name);
        ports.add(p);
        return p;
    }

    /** Γραμμή με ναύλους χαμηλής περιόδου. Η υψηλή είναι +20% (BR-07). Τιμή 0 = δεν διατίθεται. */
    private static Route route(Port from, Port to, int minutes, double deck, double seat, double cabin2,
                               double cabin4, double car, double moto, double truck) {
        Route r = new Route(from, to, minutes);
        double[] prices = {deck, seat, cabin2, cabin4, car, moto, truck};
        FareCategory[] cats = FareCategory.values();
        for (int i = 0; i < cats.length; i++) {
            if (prices[i] > 0) {
                r.setFare(new Fare(cats[i], Season.LOW, prices[i]));
                r.setFare(new Fare(cats[i], Season.HIGH, BusinessRules.round2(prices[i] * 1.2)));
            }
        }
        return r;
    }
}
