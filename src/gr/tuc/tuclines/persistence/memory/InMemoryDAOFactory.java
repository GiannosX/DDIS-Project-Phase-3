package gr.tuc.tuclines.persistence.memory;

import gr.tuc.tuclines.persistence.DAOFactory;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.BookingDAO;
import gr.tuc.tuclines.persistence.dao.CustomerDAO;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/** Αποθήκευση στη μνήμη. Αργότερα: FileDAOFactory ή βάση, χωρίς αλλαγές αλλού. */
public class InMemoryDAOFactory extends DAOFactory {

    private final BookingDAO bookings = new InMemoryBookingDAO();
    private final SailingDAO sailings = new InMemorySailingDAO();
    private final AgencyDAO agencies = new InMemoryAgencyDAO();
    private final CustomerDAO customers = new InMemoryCustomerDAO();

    @Override public BookingDAO getBookingDAO() { return bookings; }
    @Override public SailingDAO getSailingDAO() { return sailings; }
    @Override public AgencyDAO getAgencyDAO() { return agencies; }
    @Override public CustomerDAO getCustomerDAO() { return customers; }
}
