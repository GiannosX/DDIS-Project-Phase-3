package gr.tuc.tuclines.controller.operations;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.controller.payment.PaymentController;
import gr.tuc.tuclines.controller.simulation.SimulationClock;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.RouteDAO;
import gr.tuc.tuclines.persistence.dao.SailingDAO;
import gr.tuc.tuclines.persistence.dao.SailingTemplateDAO;
import gr.tuc.tuclines.persistence.dao.ShipDAO;

/**
 * «control» Διαχείριση προγράμματος δρομολογίων: μαζική δημιουργία από template (Prototype),
 * αλλαγή πλοίου, χωρητικότητες, ναύλοι, αλλαγή ώρας και ακύρωση
 * (FR-ADM-01, 02, 05, 06, 07, 08).
 * <p>
 * Κάθε μέθοδος επιστρέφει false (ή κενή list) και εκτυπώνει την αιτία όταν η αλλαγή δεν
 * επιτρέπεται. Οι μεταβάσεις κατάστασης ενός δρομολογίου γίνονται μόνο μέσω των μεθόδων
 * της Sailing (state machine της αναφοράς Φάσης II).
 * <p>
 * [Lab 10 — Command] Invoker, όπως το {@code SwingCalculator}: οι αλλαγές πλοίου, χωρητικότητας,
 * ναύλου και ώρας αναχώρησης είναι {@link AdminCommand}s. Ο controller τις εκτελεί και τις
 * διατηρεί στο ιστορικό του, ώστε η GUI να μπορεί να τις εμφανίζει και να τις αναιρεί
 * ({@link #undoLast()}, {@link #undoAfter(int)}). Όπως το αρχικό "+ 0" του εργαστηρίου, η θέση 0
 * του ιστορικού είναι πάντα η {@link InitialState}. Η ακύρωση δεν είναι εντολή: ένα ακυρωμένο
 * δρομολόγιο δεν μπορεί να επανέλθει (state machine) και οι επιστροφές χρημάτων είναι οριστικές.
 */
public class ScheduleController {

    /** Μορφοποιητής ώρας για τα κείμενα των εντολών στα Ελληνικά, όπως τα βλέπει ο διαχειριστής στη λίστα. */
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    // [Lab 7 — DAO] όπως το RecipeManager: η factory προέρχεται από getDAOFactory()
    private DAOFactory daoFactory;
    private SailingDAO sailingDAO;
    private SailingTemplateDAO templateDAO;
    private ShipDAO shipDAO;
    private RouteDAO routeDAO;

    // Κλάσεις των ρόλων 5 και 4, που παρέχονται από όποιον δημιουργεί αυτόν τον controller (App)
    private NotificationService notificationService;
    private PaymentController paymentController;

    // [Lab 10 — Command] όπως το JComboBox του SwingCalculator: οι εκτελεσμένες εντολές, από την παλαιότερη
    private final List<AdminCommand> history = new ArrayList<AdminCommand>();

    /** Αρχικοποιεί τον controller με τα απαραίτητα DAOs, τις υπηρεσίες και την αρχική κατάσταση ιστορικού. */
    public ScheduleController(NotificationService notificationService, PaymentController paymentController) {
        daoFactory = DAOFactory.getDAOFactory();
        sailingDAO = daoFactory.getSailingDAO();
        templateDAO = daoFactory.getSailingTemplateDAO();
        shipDAO = daoFactory.getShipDAO();
        routeDAO = daoFactory.getRouteDAO();
        this.notificationService = notificationService;
        this.paymentController = paymentController;
        history.add(new InitialState());
    }

    // ------------------------------------------------------------------
    // FR-ADM-01: μαζική δημιουργία από template
    // ------------------------------------------------------------------

    /**
     * [Lab 9 — Prototype] Client: αντιγράφει το template {@code prototypeCode} με clone(),
     * αλλάζει μόνο όσα διαφέρουν (κωδικός, ώρα αναχώρησης, περίοδος), αποθηκεύει το νέο template
     * και δημιουργεί όλα τα δρομολόγιά του στο διάστημα [from, to].
     *
     * @return τα νέα δρομολόγια, ή κενή list αν δεν δημιουργήθηκε τίποτα
     */
    public List<Sailing> createSailings(String prototypeCode, String newCode, LocalTime departureTime,
                                       LocalDate from, LocalDate to) {
        List<Sailing> created = new ArrayList<Sailing>();
        SailingTemplate prototype = templateDAO.loadSailingTemplate(prototypeCode);
        if (prototype == null) {
            System.out.println("Could not find template " + prototypeCode + ".");
            return created;
        }
        if (templateDAO.loadSailingTemplate(newCode) != null) {
            System.out.println("Template " + newCode + " already exists.");
            return created;
        }
        try {
            SailingTemplate copy = prototype.clone();   // όπως getPart(): αντιγραφή και έπειτα τροποποίηση
            copy.setCode(newCode);
            copy.setDepartureTime(departureTime);
            copy.setValidity(from, to);
            List<Sailing> sailings = copy.generateSailings(from, to);
            if (sailings.isEmpty()) {
                System.out.println("Template " + newCode + " not created: it has no sailings in this period.");
                return created;
            }
            templateDAO.storeSailingTemplate(copy);
            for (Sailing sailing : sailings) {
                sailingDAO.storeSailing(sailing);
                created.add(sailing);
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Could not create template " + newCode + ": " + e.getMessage());
            return created;
        }
        System.out.println("Template " + newCode + " created with " + created.size() + " sailings.");
        return created;
    }

    // ------------------------------------------------------------------
    // FR-ADM-02: αλλαγή πλοίου
    // ------------------------------------------------------------------

    /** Αλλάζει το πλοίο ενός δρομολογίου, μόνο αν οι κρατήσεις του χωρούν στο νέο πλοίο. */
    public boolean changeShip(String sailingId, String shipCode) {
        Sailing sailing = sailingDAO.loadSailing(sailingId);
        Ship ship = shipDAO.loadShip(shipCode);
        if (sailing == null || ship == null) {
            System.out.println("Could not find sailing " + sailingId + " or ship " + shipCode + ".");
            return false;
        }
        if (!run(new ChangeShipCommand(sailing, ship))) {
            return false;
        }
        System.out.println("Sailing " + sailingId + " now uses ship " + shipCode + ".");
        return true;
    }

    // ------------------------------------------------------------------
    // FR-ADM-05: χωρητικότητες
    // ------------------------------------------------------------------

    /**
     * Ορίζει τη χωρητικότητα ενός πλοίου ανά κατηγορία. Οι καμπίνες προστίθενται με την {@link #addCabin}.
     * Η αλλαγή αναιρείται αν οι κρατήσεις κάποιου δρομολογίου του πλοίου δεν χωρούν πλέον
     * (ίδιος έλεγχος με το FR-ADM-02).
     */
    public boolean setShipCapacity(String shipCode, int deckSeats, int numberedSeats,
                                   int carSpaces, int motorcycleSpaces, int truckSpaces) {
        Ship ship = shipDAO.loadShip(shipCode);
        if (ship == null) {
            System.out.println("Could not find ship " + shipCode + ".");
            return false;
        }
        if (!run(new SetCapacityCommand(ship,
                new int[] {deckSeats, numberedSeats, carSpaces, motorcycleSpaces, truckSpaces}))) {
            return false;
        }
        System.out.println("Capacity of " + shipCode + " changed.");
        return true;
    }

    /** Προσθέτει καμπίνα με 2 ή 4 κλίνες σε ένα πλοίο (FR-ADM-05). */
    public boolean addCabin(String shipCode, String cabinNumber, int beds) {
        Ship ship = shipDAO.loadShip(shipCode);
        if (ship == null) {
            System.out.println("Could not find ship " + shipCode + ".");
            return false;
        }
        try {
            ship.addCabin(cabinNumber, beds);
        } catch (IllegalArgumentException e) {
            System.out.println("Cabin " + cabinNumber + " not added: it already exists or beds are not 2 or 4.");
            return false;
        }
        shipDAO.storeShip(ship);
        System.out.println("Cabin " + cabinNumber + " added to " + shipCode + ".");
        return true;
    }

    // ------------------------------------------------------------------
    // FR-ADM-06: ναύλοι
    // ------------------------------------------------------------------

    /** Ορίζει (ή αντικαθιστά) τον ναύλο μιας διαδρομής για συγκεκριμένη κατηγορία και περίοδο. */
    public boolean setFare(String routeCode, FareCategory category, Season season, double price) {
        Route route = routeDAO.loadRoute(routeCode);
        if (route == null) {
            System.out.println("Could not find route " + routeCode + ".");
            return false;
        }
        if (!run(new SetFareCommand(route, category, season, price))) {
            return false;
        }
        System.out.println("Fare " + routeCode + " " + category + " " + season + " = " + price + ".");
        return true;
    }

    // ------------------------------------------------------------------
    // FR-ADM-07: αλλαγή ώρας αναχώρησης
    // ------------------------------------------------------------------

    /**
     * Αλλάζει την ώρα αναχώρησης ενός δρομολογίου και ειδοποιεί πελάτες και πρακτορεία.
     * Ένα δρομολόγιο σε κατάσταση DELAYED παραμένει DELAYED: μόνο η λήξη του απαγορευτικού το αίρει (WeatherPolicyEngine).
     */
    public boolean changeDepartureTime(String sailingId, LocalDateTime newDeparture) {
        Sailing sailing = sailingDAO.loadSailing(sailingId);
        if (sailing == null) {
            System.out.println("Could not find sailing " + sailingId + ".");
            return false;
        }
        if (!run(new ChangeTimeCommand(sailing, newDeparture))) {
            return false;
        }
        System.out.println("Sailing " + sailingId + " now departs at " + newDeparture + ".");
        return true;
    }

    /**
     * Χειροκίνητη καθυστέρηση για δοκιμή των FR-OPS-03, FR-OPS-06 και FR-PAY-04 χωρίς απαγορευτικό απόπλου.
     * Δεν αποτελεί εντολή (δεν έχει undo): το επόμενο βήμα προσομοίωσης την αίρει, επειδή ο WeatherPolicyEngine δεν βρίσκει απαγορευτικό.
     */
    public boolean delaySailing(String sailingId, LocalDateTime newDeparture) {
        Sailing sailing = sailingDAO.loadSailing(sailingId);
        if (sailing == null) {
            System.out.println("Could not find sailing " + sailingId + ".");
            return false;
        }
        try {
            sailing.delay(newDeparture);
        } catch (IllegalStateException e) {
            System.out.println("Sailing " + sailingId + " not delayed: the sailing is " + sailing.getStatus() + ".");
            return false;
        }
        sailingDAO.storeSailing(sailing);
        if (sailing.delayMinutes() >= OperatingPolicy.getInstance().getCancelDelayLimit()) {
            return cancelSailing(sailingId);   // FR-OPS-03
        }
        String text = "Sailing " + sailingId + " (" + sailing.getRoute().code() + ") is delayed until "
                + newDeparture + ".";
        sendNotifications(NotificationType.DELAY, sailing, activeBookings(sailing), text);
        System.out.println("Sailing " + sailingId + " delayed until " + newDeparture + ".");
        return true;
    }

    // ------------------------------------------------------------------
    // FR-ADM-08: ακύρωση
    // ------------------------------------------------------------------

    /** Ακυρώνει ένα δρομολόγιο, επιστρέφει τα χρήματα για όλες τις κρατήσεις του και ειδοποιεί πελάτες και πρακτορεία. */
    public boolean cancelSailing(String sailingId) {
        Sailing sailing = sailingDAO.loadSailing(sailingId);
        if (sailing == null) {
            System.out.println("Could not find sailing " + sailingId + ".");
            return false;
        }
        // Διατηρούνται πριν από την refundAll(), η οποία ακυρώνει τις κρατήσεις
        List<Booking> bookings = activeBookings(sailing);
        try {
            sailing.cancel();
        } catch (IllegalStateException e) {
            System.out.println("Sailing " + sailingId + " not cancelled: the sailing is " + sailing.getStatus() + ".");
            return false;
        }
        sailingDAO.storeSailing(sailing);
        // Οι επιστροφές λαμβάνουν τον χρόνο προσομοίωσης, ώστε να καταγράφονται στη σωστή ημέρα των αναφορών
        paymentController.refundAll(sailing, SimulationClock.getInstance().now());
        String text = "Sailing " + sailingId + " (" + sailing.getRoute().code() + ") on "
                + sailing.getScheduledDeparture() + " is cancelled. You get a full refund.";
        sendNotifications(NotificationType.CANCELLATION, sailing, bookings, text);
        System.out.println("Sailing " + sailingId + " cancelled.");
        return true;
    }

    // ------------------------------------------------------------------
    // [Lab 10 — Command] Invoker: ιστορικό και undo
    // ------------------------------------------------------------------

    /** Οι εκτελεσμένες εντολές, με σειρά από την παλαιότερη (για την GUI, όπως η λίστα του SwingCalculator). */
    public List<AdminCommand> getHistory() {
        return Collections.unmodifiableList(history);
    }

    /** Αναιρεί (undo) την τελευταία εντολή. @return false αν δεν υπάρχει καμία ή δεν μπορεί πλέον να αναιρεθεί. */
    public boolean undoLast() {
        return undoAfter(history.size() - 2);
    }

    /**
     * Όπως η {@code undoOperationsAfterIndex}: αναιρεί και αφαιρεί όλες τις εντολές μετά τη θέση
     * {@code index}, από την τελευταία προς τα πίσω. Η εντολή στη θέση {@code index} παραμένει· το 0 τις
     * αναιρεί όλες, επειδή η αρχική κατάσταση βρίσκεται στη θέση 0. Σταματά στην πρώτη εντολή που δεν
     * μπορεί πλέον να αναιρεθεί (π.χ. οι κρατήσεις δεν χωρούν πλέον στο παλιό πλοίο).
     */
    public boolean undoAfter(int index) {
        if (index < 0 || index >= history.size() - 1) {
            System.out.println("Nothing to undo.");
            return false;
        }
        for (int i = history.size() - 1; i > index; i--) {
            AdminCommand command = history.get(i);
            try {
                command.undo();
            } catch (IllegalStateException | IllegalArgumentException e) {
                System.out.println("Could not undo " + command + ": " + e.getMessage());
                return false;
            }
            history.remove(i);
            System.out.println("Undone: " + command);
        }
        return true;
    }

    /** Εκτελεί μια εντολή και την κρατά στο ιστορικό· εκτυπώνει την αιτία αν δεν επιτρέπεται. */
    private boolean run(AdminCommand command) {
        try {
            command.execute();
        } catch (IllegalStateException | IllegalArgumentException e) {
            System.out.println(e.getMessage());
            return false;
        }
        history.add(command);
        return true;
    }

    /** Όπως η εντολή "+ 0" με την οποία ξεκινά το SwingCalculator: δεν αλλάζει τίποτα. */
    private static final class InitialState implements AdminCommand {
        @Override
        public void execute() {
        }

        @Override
        public void undo() {
        }

        @Override
        public String toString() {
            return "Αρχική κατάσταση";
        }
    }

    /** FR-ADM-02. Receiver: το Sailing. */
    private final class ChangeShipCommand implements AdminCommand {
        private final Sailing sailing;
        private final Ship ship;
        private Ship previousShip;

        ChangeShipCommand(Sailing sailing, Ship ship) {
            this.sailing = sailing;
            this.ship = ship;
        }

        @Override
        public void execute() {
            previousShip = sailing.getShip();
            change(ship);
        }

        @Override
        public void undo() {
            change(previousShip);
        }

        private void change(Ship to) {
            if (!sailing.changeShip(to)) {
                throw new IllegalStateException("Ship of " + sailing.getId() + " not changed: the bookings do not fit in "
                        + to.getCode() + " or the sailing has left.");
            }
            sailingDAO.storeSailing(sailing);
        }

        @Override
        public String toString() {
            return "Πλοίο του " + sailing.getId() + " → " + ship.getCode();
        }
    }

    /** FR-ADM-05. Receiver: το Ship. Οι κρατήσεις των δρομολογίων του πρέπει να συνεχίζουν να χωρούν (όπως στο FR-ADM-02). */
    private final class SetCapacityCommand implements AdminCommand {
        private final Ship ship;
        private final int[] capacity;
        private int[] previousCapacity;

        SetCapacityCommand(Ship ship, int[] capacity) {
            this.ship = ship;
            this.capacity = capacity.clone();
        }

        @Override
        public void execute() {
            previousCapacity = capacityOf(ship);
            change(capacity, previousCapacity);
        }

        @Override
        public void undo() {
            change(previousCapacity, capacity);
        }

        /** Θέτει τη {@code to}· αν οι κρατήσεις κάποιου δρομολογίου δεν χωρούν, επαναφέρει τη {@code back}. */
        private void change(int[] to, int[] back) {
            try {
                ship.setCapacity(to[0], to[1], to[2], to[3], to[4]);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Capacity of " + ship.getCode()
                        + " not changed: capacities cannot be negative.");
            }
            for (Sailing sailing : sailingDAO.loadSailings()) {
                if (sailing.getShip() == ship && !ship.fitsBookings(sailing)) {
                    ship.setCapacity(back[0], back[1], back[2], back[3], back[4]);
                    throw new IllegalStateException("Capacity of " + ship.getCode() + " not changed: the bookings of "
                            + sailing.getId() + " do not fit.");
                }
            }
            shipDAO.storeShip(ship);
        }

        @Override
        public String toString() {
            return "Χωρητικότητα του " + ship.getCode() + " → " + Arrays.toString(capacity);
        }
    }

    /** Επιστρέφει πίνακα με τις τρέχουσες χωρητικότητες του πλοίου. */
    private static int[] capacityOf(Ship ship) {
        return new int[] {ship.getDeckSeats(), ship.getNumberedSeats(), ship.getCarSpaces(),
                ship.getMotorcycleSpaces(), ship.getTruckSpaces()};
    }

    /** FR-ADM-06. Receiver: το Route. */
    private final class SetFareCommand implements AdminCommand {
        private final Route route;
        private final FareCategory category;
        private final Season season;
        private final double price;
        private Fare previousFare;   // null αν η διαδρομή δεν είχε ναύλο για την κατηγορία και περίοδο

        SetFareCommand(Route route, FareCategory category, Season season, double price) {
            this.route = route;
            this.category = category;
            this.season = season;
            this.price = price;
        }

        @Override
        public void execute() {
            Fare fare;
            try {
                fare = new Fare(category, season, price);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Fare not changed: the price cannot be negative.");
            }
            previousFare = null;
            for (Fare f : route.getFares()) {
                if (f.appliesTo(category, season)) {
                    previousFare = f;
                }
            }
            route.setFare(fare);
            routeDAO.storeRoute(route);
        }

        @Override
        public void undo() {
            if (previousFare != null) {
                route.setFare(previousFare);
            } else {
                route.removeFare(category, season);
            }
            routeDAO.storeRoute(route);
        }

        @Override
        public String toString() {
            return "Ναύλος " + route.code() + " " + category + " " + season + " → " + price;
        }
    }

    /** FR-ADM-07. Receiver: το Sailing. Πελάτες και πρακτορεία ειδοποιούνται για τη νέα ώρα, και κατά το undo. */
    private final class ChangeTimeCommand implements AdminCommand {
        private final Sailing sailing;
        private final LocalDateTime newDeparture;
        private LocalDateTime previousDeparture;

        ChangeTimeCommand(Sailing sailing, LocalDateTime newDeparture) {
            this.sailing = sailing;
            this.newDeparture = newDeparture;
        }

        @Override
        public void execute() {
            previousDeparture = sailing.getEstimatedDeparture();
            change(newDeparture);
        }

        @Override
        public void undo() {
            change(previousDeparture);
        }

        private void change(LocalDateTime to) {
            try {
                sailing.reschedule(to);
            } catch (IllegalStateException e) {
                throw new IllegalStateException("Time of " + sailing.getId() + " not changed: the sailing is "
                        + sailing.getStatus() + ".");
            }
            sailingDAO.storeSailing(sailing);
            String text = "Sailing " + sailing.getId() + " (" + sailing.getRoute().code() + ") will depart at "
                    + to + ".";
            sendNotifications(NotificationType.TIME_CHANGE, sailing, activeBookings(sailing), text);
        }

        @Override
        public String toString() {
            return "Αναχώρηση του " + sailing.getId() + " → " + newDeparture.format(TIME);
        }
    }

    // ------------------------------------------------------------------
    // Βοηθητικές μέθοδοι
    // ------------------------------------------------------------------

    /** Οι κρατήσεις που εξακολουθούν να δεσμεύουν θέσεις (HELD ή PAID). */
    private List<Booking> activeBookings(Sailing sailing) {
        List<Booking> result = new ArrayList<Booking>();
        for (Booking booking : sailing.getBookings()) {
            if (booking.holdsCapacity()) {
                result.add(booking);
            }
        }
        return result;
    }

    /** Μία ειδοποίηση ανά κράτηση πελάτη και μία κλήση για τα πρακτορεία του δρομολογίου. */
    private void sendNotifications(NotificationType type, Sailing sailing, List<Booking> bookings, String text) {
        for (Booking booking : bookings) {
            if (booking.getCustomer() != null) {
                notificationService.notify(type, booking, text);
            }
        }
        notificationService.notifyAgencies(type, sailing, text);
    }
}
