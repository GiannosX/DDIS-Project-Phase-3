package gr.tuc.tuclines.persistence;

import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.BookingDAO;
import gr.tuc.tuclines.persistence.dao.CustomerDAO;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/** Abstract Factory (εργ. 6): μια οικογένεια DAO ανά τρόπο αποθήκευσης. */
public abstract class DAOFactory {

    public abstract BookingDAO getBookingDAO();

    public abstract SailingDAO getSailingDAO();

    public abstract AgencyDAO getAgencyDAO();

    public abstract CustomerDAO getCustomerDAO();
}
