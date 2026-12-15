package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.Type;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * [Lab 7 — CoR ConcreteHandler] Υπάρχει το πρακτορείο και είναι έγκυρα τα βασικά πεδία του αιτήματος;
 * [Lab 6 — DAO] Ανακτά το πρακτορείο μέσω {@link AgencyDAO}.
 */
public class AgencyCheck extends RequestCheck {

    private final AgencyDAO agencyDAO;
    private String lastFailMessage = "Invalid agency";

    public AgencyCheck() {
        this(DAOFactory.getDAOFactory().getAgencyDAO());
    }

    public AgencyCheck(AgencyDAO agencyDAO) {
        this.agencyDAO = agencyDAO;
    }

    @Override
    protected boolean apply(AgencyRequest request) {
        if (request == null) {
            return fail("Empty request");
        }
        if (request.getParseError() != null) {
            return fail(request.getParseError());
        }
        if (request.getType() == null) {
            return fail("Missing request type");
        }
        String code = request.getAgencyCode();
        if (code == null || code.isBlank()) {
            return fail("Missing agencyCode");
        }
        Agency agency = agencyDAO.loadAgency(code);
        if (agency == null) {
            return fail("Unknown agency: " + code);
        }
        if (request.getType() != Type.SETTLEMENT
                && (request.getAgencyRef() == null || request.getAgencyRef().isBlank())) {
            return fail("Missing agencyRef for " + request.getType() + " request");
        }
        return true;
    }

    @Override
    protected String failMessage() {
        return lastFailMessage;
    }

    private boolean fail(String message) {
        this.lastFailMessage = message;
        return false;
    }
}
