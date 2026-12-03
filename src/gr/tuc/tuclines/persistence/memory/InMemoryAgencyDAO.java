package gr.tuc.tuclines.persistence.memory;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;

class InMemoryAgencyDAO extends InMemoryDAO<Agency, String> implements AgencyDAO {

    InMemoryAgencyDAO() {
        super(Agency::getCode);
    }
}
