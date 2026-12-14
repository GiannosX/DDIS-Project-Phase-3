package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.Type;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/** Υπάρχει το πρακτορείο και είναι έγκυρα τα βασικά πεδία του αιτήματος; */
public class AgencyCheck extends RequestCheck {

    private final AgencyDAO agencyDAO;

    public AgencyCheck() {
        this(DAOFactory.getDAOFactory().getAgencyDAO());
    }

    public AgencyCheck(AgencyDAO agencyDAO) {
        this.agencyDAO = agencyDAO;
    }

    @Override
    protected String doCheck(AgencyRequest request) {
        if (request == null) {
            return "Empty request";
        }
        if (request.getParseError() != null) {
            return request.getParseError();
        }
        if (request.getType() == null) {
            return "Missing request type";
        }
        String code = request.getAgencyCode();
        if (code == null || code.isBlank()) {
            return "Missing agencyCode";
        }
        Agency agency = agencyDAO.loadAgency(code);
        if (agency == null) {
            return "Unknown agency: " + code;
        }
        if (request.getType() != Type.SETTLEMENT
                && (request.getAgencyRef() == null || request.getAgencyRef().isBlank())) {
            return "Missing agencyRef for " + request.getType() + " request";
        }
        return null;
    }
}
