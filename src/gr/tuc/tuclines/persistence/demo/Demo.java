package gr.tuc.tuclines.persistence.demo;

import java.time.LocalDate;
import java.time.LocalTime;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.CustomerDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * [Lab 6 — DAO + Abstract Factory] Demo: counterpart of {@code lab.af.dao.demo.Demo}.
 * <p>
 * Like the lab, every call creates a new factory and a new DAO. The main check is therefore that a
 * new factory and a new DAO see what the previous one stored, just as a new {@code FsRecipeDao}
 * sees the files in the {@code recipes} folder.
 * Exits with code 1 if any check fails.
 */
public class Demo {

    private static int failures = 0;

    public static void main(String[] args) {
        try {
            // as in RecipeManager: factory from getDAOFactory(), DAO from the factory
            DAOFactory daoFactory = DAOFactory.getDAOFactory();
            AgencyDAO agencyDAO = daoFactory.getAgencyDAO();
            agencyDAO.storeAgency(new Agency("AEGH", "Test agency A", 0.08, 10_000, 0));
            agencyDAO.storeAgency(new Agency("KYDT", "Test agency B", 0.10, 20_000, 0));

            // new factory and new DAO, as on every call in the lab
            DAOFactory otherFactory = DAOFactory.getDAOFactory();
            AgencyDAO otherDAO = otherFactory.getAgencyDAO();

            System.out.println("\nAgencies (from a new factory and a new DAO):");
            for (Agency a : otherDAO.loadAgencies()) {
                System.out.println(a.getCode() + " " + a.getName());
            }
            System.out.println();

            check("New factory on every getDAOFactory(), as in the lab", daoFactory != otherFactory);
            check("New DAO on every getAgencyDAO(), like new FsRecipeDao(...)", agencyDAO != otherDAO);
            check("The new DAO sees both agencies", otherDAO.loadAgencies().size() == 2);
            check("loadAgency(\"AEGH\") finds the agency", otherDAO.loadAgency("AEGH") != null);
            check("loadAgency with an unknown code returns null", otherDAO.loadAgency("XXXX") == null);

            otherDAO.storeAgency(new Agency("AEGH", "New name", 0.08, 5_000, 0));
            check("storeAgency with the same code replaces it (2 remain)",
                    otherDAO.loadAgencies().size() == 2 && otherDAO.loadAgency("AEGH").getName().equals("New name"));

            check("deleteAgency of an existing code returns true", otherDAO.deleteAgency("KYDT"));
            check("deleteAgency again returns false", !otherDAO.deleteAgency("KYDT"));
            check("1 agency remains after the delete", DAOFactory.getDAOFactory().getAgencyDAO().loadAgencies().size() == 1);

            CustomerDAO customerDAO = DAOFactory.getDAOFactory().getCustomerDAO();
            customerDAO.storeCustomer(new Customer("Maria Papadaki", "Maria.P@Example.gr", "password123",
                    "6900000000", NotificationChannel.EMAIL));
            check("loadCustomer with the email as typed (mixed case)",
                    DAOFactory.getDAOFactory().getCustomerDAO().loadCustomer("Maria.P@Example.gr") != null);

            check("BookingDAO and SailingDAO start empty",
                    DAOFactory.getDAOFactory().getBookingDAO().loadBookings().isEmpty()
                            && DAOFactory.getDAOFactory().getSailingDAO().loadSailings().isEmpty());

            // Port, Ship, Route, SailingTemplate: store through one factory, load through a new one
            Port chq = new Port("CHQ", "Chania");
            Port pir = new Port("PIR", "Piraeus");
            Ship kyd = new Ship("KYD", "Test ship", 1200, 350, 200, 50, 20, 0);
            Route chqPir = new Route(chq, pir, 540);
            SailingTemplate t101 = new SailingTemplate("T101", chqPir, kyd, LocalTime.of(21, 0),
                    "1111111", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31));

            DAOFactory writer = DAOFactory.getDAOFactory();
            writer.getPortDAO().storePort(chq);
            writer.getPortDAO().storePort(pir);
            writer.getShipDAO().storeShip(kyd);
            writer.getRouteDAO().storeRoute(chqPir);
            writer.getSailingTemplateDAO().storeSailingTemplate(t101);

            DAOFactory reader = DAOFactory.getDAOFactory();
            check("PortDAO: 2 ports, loadPort(\"CHQ\") finds Chania",
                    reader.getPortDAO().loadPorts().size() == 2 && reader.getPortDAO().loadPort("CHQ") == chq);
            check("ShipDAO: loadShip(\"KYD\") finds the ship", reader.getShipDAO().loadShip("KYD") == kyd);
            check("RouteDAO: key is \"CHQ-PIR\"", reader.getRouteDAO().loadRoute("CHQ-PIR") == chqPir);
            check("SailingTemplateDAO: loadSailingTemplate(\"T101\") finds the template",
                    reader.getSailingTemplateDAO().loadSailingTemplate("T101") == t101);

            System.out.println();
            System.out.println(failures == 0 ? "All checks passed." : "Failures: " + failures);
        } catch (Exception e) {
            e.printStackTrace();
            failures++;
        }
        if (failures > 0) {
            System.exit(1);
        }
    }

    private static void check(String description, boolean ok) {
        System.out.println((ok ? "OK    " : "FAIL  ") + description);
        if (!ok) {
            failures++;
        }
    }
}
