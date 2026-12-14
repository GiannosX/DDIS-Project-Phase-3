package gr.tuc.tuclines.persistence.dao;

/**
 * [Lab 6 — Abstract Factory] AbstractFactory: counterpart of {@code lab.af.dao.dao.DAOFactory}.
 * One abstract getXxxDAO() per entity, like getRecipeDAO() and getOtherEntityDAO() on slide 20.
 * <p>
 * Clients use it like the lab's {@code RecipeManager}:
 * <pre>
 *   DAOFactory daoFactory = DAOFactory.getDAOFactory();
 *   SailingDAO sailingDAO = daoFactory.getSailingDAO();
 * </pre>
 */
public abstract class DAOFactory {

    // [Lab 6 — Abstract Factory] like the lab's ENV ("FS" / "NET")
    private static final String ENV = "MEMORY";

    public static DAOFactory getDAOFactory() {
        if (ENV.equalsIgnoreCase("MEMORY")) {
            return new InMemoryDAOFactory();
        } else {
            throw new RuntimeException("Unknown Factory Type");
        }
    }

    public abstract AgencyDAO getAgencyDAO();

    public abstract BookingDAO getBookingDAO();

    public abstract CustomerDAO getCustomerDAO();

    public abstract SailingDAO getSailingDAO();

    public abstract PortDAO getPortDAO();

    public abstract ShipDAO getShipDAO();

    public abstract RouteDAO getRouteDAO();

    public abstract SailingTemplateDAO getSailingTemplateDAO();

}
