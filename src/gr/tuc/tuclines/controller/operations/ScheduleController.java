package gr.tuc.tuclines.controller.operations;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.controller.payment.PaymentController;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationType;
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
 */
public class ScheduleController {

    // [Lab 6 — DAO] like RecipeManager: the factory comes from getDAOFactory()
    private DAOFactory daoFactory;
    private SailingDAO sailingDAO;
    private SailingTemplateDAO templateDAO;
    private ShipDAO shipDAO;
    private RouteDAO routeDAO;

    // classes of role 5 and role 4, given by whoever creates this controller (App)
    private NotificationService notificationService;
    private PaymentController paymentController;

    public ScheduleController(NotificationService notificationService, PaymentController paymentController) {
        daoFactory = DAOFactory.getDAOFactory();
        sailingDAO = daoFactory.getSailingDAO();
        templateDAO = daoFactory.getSailingTemplateDAO();
        shipDAO = daoFactory.getShipDAO();
        routeDAO = daoFactory.getRouteDAO();
        this.notificationService = notificationService;
        this.paymentController = paymentController;
    }

    // ------------------------------------------------------------------
    // FR-ADM-01: bulk creation from a template
    // ------------------------------------------------------------------

    /**
     * [Lab 8 — Prototype] Client: copies the template {@code prototypeCode} with clone(),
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
            templateDAO.storeSailingTemplate(copy);
            for (Sailing sailing : copy.generateSailings(from, to)) {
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
        if (!sailing.changeShip(ship)) {
            System.out.println("Ship of " + sailingId + " not changed: the bookings do not fit in "
                    + shipCode + " or the sailing has left.");
            return false;
        }
        sailingDAO.storeSailing(sailing);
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
        int oldDeck = ship.getDeckSeats();
        int oldNumbered = ship.getNumberedSeats();
        int oldCar = ship.getCarSpaces();
        int oldMoto = ship.getMotorcycleSpaces();
        int oldTruck = ship.getTruckSpaces();
        try {
            ship.setCapacity(deckSeats, numberedSeats, carSpaces, motorcycleSpaces, truckSpaces);
        } catch (IllegalArgumentException e) {
            System.out.println("Capacity of " + shipCode + " not changed: capacities cannot be negative.");
            return false;
        }
        for (Sailing sailing : sailingDAO.loadSailings()) {
            if (sailing.getShip() == ship && !ship.fitsBookings(sailing)) {
                ship.setCapacity(oldDeck, oldNumbered, oldCar, oldMoto, oldTruck);
                System.out.println("Capacity of " + shipCode + " not changed: the bookings of "
                        + sailing.getId() + " do not fit.");
                return false;
            }
        }
        shipDAO.storeShip(ship);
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
        try {
            route.setFare(new Fare(category, season, price));
        } catch (IllegalArgumentException e) {
            System.out.println("Fare not changed: the price cannot be negative.");
            return false;
        }
        routeDAO.storeRoute(route);
        System.out.println("Fare " + routeCode + " " + category + " " + season + " = " + price + ".");
        return true;
    }

    // ------------------------------------------------------------------
    // FR-ADM-07: departure time change
    // ------------------------------------------------------------------

    /** Changes the departure time of one sailing and notifies customers and agencies. */
    public boolean changeDepartureTime(String sailingId, LocalDateTime newDeparture) {
        Sailing sailing = sailingDAO.loadSailing(sailingId);
        if (sailing == null) {
            System.out.println("Could not find sailing " + sailingId + ".");
            return false;
        }
        try {
            sailing.changeTime(newDeparture);
        } catch (IllegalStateException e) {
            System.out.println("Time of " + sailingId + " not changed: the sailing is " + sailing.getStatus() + ".");
            return false;
        }
        sailingDAO.storeSailing(sailing);
        String text = "Sailing " + sailingId + " (" + sailing.getRoute().code() + ") will depart at "
                + newDeparture + ".";
        sendNotifications(NotificationType.TIME_CHANGE, sailing, activeBookings(sailing), text);
        System.out.println("Sailing " + sailingId + " now departs at " + newDeparture + ".");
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
        paymentController.refundAll(sailing);
        String text = "Sailing " + sailingId + " (" + sailing.getRoute().code() + ") on "
                + sailing.getScheduledDeparture() + " is cancelled. You get a full refund.";
        sendNotifications(NotificationType.CANCELLATION, sailing, bookings, text);
        System.out.println("Sailing " + sailingId + " cancelled.");
        return true;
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
