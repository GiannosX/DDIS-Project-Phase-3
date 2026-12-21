package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
 * [Lab 7 — Abstract Factory] ConcreteFactory: counterpart of {@code lab.af.dao.dao.FsDAOFactory}.
 * <p>
 * {@code FsDAOFactory} keeps the location of the data in a {@code static final} field
 * ({@code recipsFolder = "recipes"}) and passes it to every new {@code FsRecipeDao}. Here the
 * {@code Map}s play that role: they are the DataSource of slide 13, and every {@code getXxxDAO()}
 * creates a new DAO on top of them.
 */
public class InMemoryDAOFactory extends DAOFactory {

    // [Lab 7 — DAO] DataSource, like FsDAOFactory's recipsFolder.
    // [Out of scope] The "recipes" folder stays on disk no matter how many new FsDAOFactory() are created.
    // In memory only static keeps the data; otherwise every getDAOFactory() would see empty data
    // (contract: "DAOFactory filled after TucresDataLoader").
    private static final Map<String, Agency> agencyStore = new LinkedHashMap<String, Agency>();
    private static final Map<String, Booking> bookingStore = new LinkedHashMap<String, Booking>();
    private static final Map<String, Customer> customerStore = new LinkedHashMap<String, Customer>();
    private static final Map<String, Sailing> sailingStore = new LinkedHashMap<String, Sailing>();
    private static final Map<String, Port> portStore = new LinkedHashMap<String, Port>();
    private static final Map<String, Ship> shipStore = new LinkedHashMap<String, Ship>();
    private static final Map<String, Route> routeStore = new LinkedHashMap<String, Route>();
    private static final Map<String, SailingTemplate> sailingTemplateStore = new LinkedHashMap<String, SailingTemplate>();
    private static final Map<String, SystemSettings> settingsStore = new LinkedHashMap<String, SystemSettings>();
    private static final Map<String, List<Map<String, Object>>> outboxStore =
            new LinkedHashMap<String, List<Map<String, Object>>>();

    @Override
    public AgencyDAO getAgencyDAO() {
        return new InMemoryAgencyDao(agencyStore);
    }

    @Override
    public BookingDAO getBookingDAO() {
        return new InMemoryBookingDao(bookingStore);
    }

    @Override
    public CustomerDAO getCustomerDAO() {
        return new InMemoryCustomerDao(customerStore);
    }

    @Override
    public SailingDAO getSailingDAO() {
        return new InMemorySailingDao(sailingStore);
    }

    @Override
    public PortDAO getPortDAO() {
        return new InMemoryPortDao(portStore);
    }

    @Override
    public ShipDAO getShipDAO() {
        return new InMemoryShipDao(shipStore);
    }

    @Override
    public RouteDAO getRouteDAO() {
        return new InMemoryRouteDao(routeStore);
    }

    @Override
    public SailingTemplateDAO getSailingTemplateDAO() {
        return new InMemorySailingTemplateDao(sailingTemplateStore);
    }

    @Override
    public SettingsDAO getSettingsDAO() {
        return new InMemorySettingsDao(settingsStore);
    }

    @Override
    public OutboxDAO getOutboxDAO() {
        return new InMemoryOutboxDao(outboxStore);
    }

    @Override
    public void clear() {
        agencyStore.clear();
        bookingStore.clear();
        customerStore.clear();
        sailingStore.clear();
        portStore.clear();
        shipStore.clear();
        routeStore.clear();
        sailingTemplateStore.clear();
        settingsStore.clear();
        synchronized (outboxStore) {
            outboxStore.clear();
        }
    }
}
