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
 * «control» Schedule administration: bulk creation from a template (Prototype),
 * ship change, capacities, fares, time change and cancellation
 * (FR-ADM-01, 02, 05, 06, 07, 08).
 * <p>
 * Every method returns false (or an empty list) and prints the reason when the
 * change is not allowed. The state changes of a sailing go only through the
 * methods of Sailing (state machine of the Phase II report).
 * <p>
 * [Lab 10 — Command] Invoker, like {@code SwingCalculator}: the changes of ship, capacity,
 * fare and departure time are {@link AdminCommand}s. The controller executes them and keeps
 * them in its history, so the GUI can show them and undo them ({@link #undoLast()},
 * {@link #undoAfter(int)}). Like the initial "+ 0" of the lab, position 0 of the history is
 * always the {@link InitialState}. The cancellation is not a command: a cancelled sailing
 * cannot come back (state machine) and the refunds are final.
 */
public class ScheduleController {

    /** The texts of the commands are in Greek, because the administrator sees them in the list. */
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    // [Lab 7 — DAO] like RecipeManager: the factory comes from getDAOFactory()
    private DAOFactory daoFactory;
    private SailingDAO sailingDAO;
    private SailingTemplateDAO templateDAO;
    private ShipDAO shipDAO;
    private RouteDAO routeDAO;

    // classes of role 5 and role 4, given by whoever creates this controller (App)
    private NotificationService notificationService;
    private PaymentController paymentController;

    // [Lab 10 — Command] like the JComboBox of SwingCalculator: the executed commands, oldest first
    private final List<AdminCommand> history = new ArrayList<AdminCommand>();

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
    // FR-ADM-01: bulk creation from a template
    // ------------------------------------------------------------------

    /**
     * [Lab 9 — Prototype] Client: copies the template {@code prototypeCode} with clone(),
     * changes only what differs (code, departure time, period), stores the new template
     * and creates all its sailings in [from, to].
     *
     * @return the new sailings, or an empty list if nothing was created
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
            SailingTemplate copy = prototype.clone();   // like getPart(): copy, then change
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
    // FR-ADM-02: ship change
    // ------------------------------------------------------------------

    /** Changes the ship of one sailing, only if its bookings fit in the new ship. */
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
    // FR-ADM-05: capacities
    // ------------------------------------------------------------------

    /**
     * Sets the capacity of a ship per category. Cabins are added with {@link #addCabin}.
     * The change is undone if the bookings of a sailing of the ship no longer fit
     * (same check as FR-ADM-02).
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

    /** Adds a cabin with 2 or 4 beds to a ship (FR-ADM-05). */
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
    // FR-ADM-06: fares
    // ------------------------------------------------------------------

    /** Sets (or replaces) the fare of a route for a category and season. */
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
    // FR-ADM-07: departure time change
    // ------------------------------------------------------------------

    /**
     * Changes the departure time of one sailing and notifies customers and agencies.
     * A Delayed sailing stays Delayed: only the end of the ban lifts it (WeatherPolicyEngine).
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
     * Delay by hand, to try FR-OPS-03, FR-OPS-06 and FR-PAY-04 without a sailing ban. It is not a
     * command (no undo): the next simulation step lifts it, because WeatherPolicyEngine finds no ban.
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
    // FR-ADM-08: cancellation
    // ------------------------------------------------------------------

    /** Cancels one sailing, refunds all its bookings and notifies customers and agencies. */
    public boolean cancelSailing(String sailingId) {
        Sailing sailing = sailingDAO.loadSailing(sailingId);
        if (sailing == null) {
            System.out.println("Could not find sailing " + sailingId + ".");
            return false;
        }
        // kept before refundAll(), which cancels the bookings
        List<Booking> bookings = activeBookings(sailing);
        try {
            sailing.cancel();
        } catch (IllegalStateException e) {
            System.out.println("Sailing " + sailingId + " not cancelled: the sailing is " + sailing.getStatus() + ".");
            return false;
        }
        sailingDAO.storeSailing(sailing);
        // the refunds get the simulated time, so they count on the right day of the reports
        paymentController.refundAll(sailing, SimulationClock.getInstance().now());
        String text = "Sailing " + sailingId + " (" + sailing.getRoute().code() + ") on "
                + sailing.getScheduledDeparture() + " is cancelled. You get a full refund.";
        sendNotifications(NotificationType.CANCELLATION, sailing, bookings, text);
        System.out.println("Sailing " + sailingId + " cancelled.");
        return true;
    }

    // ------------------------------------------------------------------
    // [Lab 10 — Command] Invoker: history and undo
    // ------------------------------------------------------------------

    /** The executed commands, oldest first (for the GUI, like the list of SwingCalculator). */
    public List<AdminCommand> getHistory() {
        return Collections.unmodifiableList(history);
    }

    /** Undoes the last command. @return false if there is none or it can no longer be undone. */
    public boolean undoLast() {
        return undoAfter(history.size() - 2);
    }

    /**
     * Like {@code undoOperationsAfterIndex}: undoes and removes all the commands after position
     * {@code index}, from the last one back. The command at {@code index} stays; 0 undoes all of
     * them, because the initial state is at position 0. It stops at the first command that can no
     * longer be undone (e.g. the bookings no longer fit in the old ship).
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

    /** Executes a command and keeps it in the history; prints the reason if it is not allowed. */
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

    /** Like the command "+ 0" that the SwingCalculator starts with: it changes nothing. */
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

    /** FR-ADM-02. Receiver: the Sailing. */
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

    /** FR-ADM-05. Receiver: the Ship. The bookings of its sailings must still fit (as in FR-ADM-02). */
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

        /** Sets {@code to}; if the bookings of a sailing do not fit, puts back {@code back}. */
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

    private static int[] capacityOf(Ship ship) {
        return new int[] {ship.getDeckSeats(), ship.getNumberedSeats(), ship.getCarSpaces(),
                ship.getMotorcycleSpaces(), ship.getTruckSpaces()};
    }

    /** FR-ADM-06. Receiver: the Route. */
    private final class SetFareCommand implements AdminCommand {
        private final Route route;
        private final FareCategory category;
        private final Season season;
        private final double price;
        private Fare previousFare;   // null if the route had no fare for the category and season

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

    /** FR-ADM-07. Receiver: the Sailing. Customers and agencies are notified of the new time, also on undo. */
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
    // helpers
    // ------------------------------------------------------------------

    /** The bookings that still hold seats (Held or Paid). */
    private List<Booking> activeBookings(Sailing sailing) {
        List<Booking> result = new ArrayList<Booking>();
        for (Booking booking : sailing.getBookings()) {
            if (booking.holdsCapacity()) {
                result.add(booking);
            }
        }
        return result;
    }

    /** One notification per customer booking, and one call for the agencies of the sailing. */
    private void sendNotifications(NotificationType type, Sailing sailing, List<Booking> bookings, String text) {
        for (Booking booking : bookings) {
            if (booking.getCustomer() != null) {
                notificationService.notify(type, booking, text);
            }
        }
        notificationService.notifyAgencies(type, sailing, text);
    }
}
