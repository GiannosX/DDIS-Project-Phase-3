package gr.tuc.tuclines.persistence.dao;

/**
 * [Lab 7 — Abstract Factory] AbstractFactory: counterpart of {@code lab.af.dao.dao.DAOFactory}.
 * One abstract getXxxDAO() per entity, like getRecipeDAO() and getOtherEntityDAO() on slide 20.
 * <p>
 * Clients use it like the lab's {@code RecipeManager}:
 * <pre>
 *   DAOFactory daoFactory = DAOFactory.getDAOFactory();
 *   SailingDAO sailingDAO = daoFactory.getSailingDAO();
 * </pre>
 */
public abstract class DAOFactory {

    // [Lab 7 — Abstract Factory] like the lab's ENV ("FS" / "NET"): which family of DAOs is used
    private static String env = "MEMORY";

    /**
     * Chooses the family: "FS" (text files) or "MEMORY". The App calls it once, before anything
     * asks for a DAO. The tests do not call it, so they run in memory and write no files.
     */
    public static void setEnvironment(String environment) {
        env = environment;
    }

    public static DAOFactory getDAOFactory() {
        if (env.equalsIgnoreCase("FS")) {
            return new FsDAOFactory();
        } else if (env.equalsIgnoreCase("MEMORY")) {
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

    public abstract SettingsDAO getSettingsDAO();
    public abstract OutboxDAO getOutboxDAO();

    /** Deletes all the data of the family, to start again from the legacy files. */
    public abstract void clear();

}
