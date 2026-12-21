package gr.tuc.tuclines.persistence.dao;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.policy.SystemSettings;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.users.Customer;

/**
 * [Lab 7 — Abstract Factory] ConcreteFactory: the {@code FsDAOFactory} of the lab. Its DAOs keep
 * the data in text files, so they are still there when the program starts again.
 * <p>
 * Like {@code recipsFolder = "recipes"}, the folders are {@code static final} fields, and every
 * {@code getXxxDAO()} creates a new DAO on top of one of them.
 */
public class FsDAOFactory extends DAOFactory {

    private static final String DB = "data/db/";

    private static final FsFolder<Agency> agencyFolder = new FsFolder<Agency>(DB + "agencies");
    private static final FsFolder<Booking> bookingFolder = new FsFolder<Booking>(DB + "bookings");
    private static final FsFolder<Customer> customerFolder = new FsFolder<Customer>(DB + "customers");
    private static final FsFolder<Sailing> sailingFolder = new FsFolder<Sailing>(DB + "sailings");
    private static final FsFolder<Port> portFolder = new FsFolder<Port>(DB + "ports");
    private static final FsFolder<Ship> shipFolder = new FsFolder<Ship>(DB + "ships");
    private static final FsFolder<Route> routeFolder = new FsFolder<Route>(DB + "routes");
    private static final FsFolder<SailingTemplate> sailingTemplateFolder =
            new FsFolder<SailingTemplate>(DB + "templates");
    private static final FsFolder<SystemSettings> settingsFolder = new FsFolder<SystemSettings>(DB + "settings");
    private static final FsFolder<FsOutboxDao.Pending> outboxFolder = new FsFolder<FsOutboxDao.Pending>(DB + "outbox");

    @Override
    public AgencyDAO getAgencyDAO() {
        return new FsAgencyDao(agencyFolder, getSailingDAO());
    }

    @Override
    public BookingDAO getBookingDAO() {
        return new FsBookingDao(bookingFolder, getSailingDAO(), getCustomerDAO(), getAgencyDAO(), getShipDAO());
    }

    @Override
    public CustomerDAO getCustomerDAO() {
        return new FsCustomerDao(customerFolder, getSailingDAO());
    }

    @Override
    public SailingDAO getSailingDAO() {
        return new FsSailingDao(sailingFolder, getRouteDAO(), getShipDAO(), getSailingTemplateDAO());
    }

    @Override
    public PortDAO getPortDAO() {
        return new FsPortDao(portFolder);
    }

    @Override
    public ShipDAO getShipDAO() {
        return new FsShipDao(shipFolder);
    }

    @Override
    public RouteDAO getRouteDAO() {
        return new FsRouteDao(routeFolder, getPortDAO());
    }

    @Override
    public SailingTemplateDAO getSailingTemplateDAO() {
        return new FsSailingTemplateDao(sailingTemplateFolder, getRouteDAO(), getShipDAO());
    }

    @Override
    public SettingsDAO getSettingsDAO() {
        return new FsSettingsDao(settingsFolder);
    }

    @Override
    public OutboxDAO getOutboxDAO() {
        return new FsOutboxDao(outboxFolder);
    }

    @Override
    public void clear() {
        settingsFolder.clear();   // first: without settings the rest do not count as saved data
        outboxFolder.clear();     // a new start is a new run on the server too
        bookingFolder.clear();
        customerFolder.clear();
        agencyFolder.clear();
        sailingFolder.clear();
        sailingTemplateFolder.clear();
        routeFolder.clear();
        shipFolder.clear();
        portFolder.clear();
    }
}
