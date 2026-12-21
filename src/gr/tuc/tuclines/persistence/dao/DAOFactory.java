package gr.tuc.tuclines.persistence.dao;

/**
 * [Lab 7 — Abstract Factory] AbstractFactory: αντίστοιχο της {@code lab.af.dao.dao.DAOFactory}.
 * Μία abstract μέθοδος getXxxDAO() ανά οντότητα, όπως getRecipeDAO() και getOtherEntityDAO() στη διαφάνεια 20.
 * <p>
 * Οι clients τη χρησιμοποιούν όπως το {@code RecipeManager} του εργαστηρίου:
 * <pre>
 *   DAOFactory daoFactory = DAOFactory.getDAOFactory();
 *   SailingDAO sailingDAO = daoFactory.getSailingDAO();
 * </pre>
 */
public abstract class DAOFactory {

    // [Lab 7 — Abstract Factory] Όπως το ENV ("FS" / "NET") του εργαστηρίου: ποια οικογένεια DAO χρησιμοποιείται
    private static String env = "MEMORY";

    /**
     * Επιλέγει την οικογένεια υλοποίησης: "FS" (αρχεία κειμένου) ή "MEMORY". Η κλάση App την καλεί
     * μία φορά, πριν ζητηθεί οποιοδήποτε DAO. Τα tests δεν την καλούν, οπότε εκτελούνται στη μνήμη
     * και δεν γράφουν αρχεία.
     */
    public static void setEnvironment(String environment) {
        env = environment;
    }

    /** Επιστρέφει το κατάλληλο {@link DAOFactory} ανάλογα με το τρέχον περιβάλλον. */
    public static DAOFactory getDAOFactory() {
        if (env.equalsIgnoreCase("FS")) {
            return new FsDAOFactory();
        } else if (env.equalsIgnoreCase("MEMORY")) {
            return new InMemoryDAOFactory();
        } else {
            throw new RuntimeException("Unknown Factory Type");
        }
    }

    // Μέθοδοι factory για τη δημιουργία των DAO κάθε οντότητας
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

    /** Διαγράφει όλα τα δεδομένα της οικογένειας, ώστε να ξεκινήσει ξανά από τα legacy αρχεία. */
    public abstract void clear();

}
