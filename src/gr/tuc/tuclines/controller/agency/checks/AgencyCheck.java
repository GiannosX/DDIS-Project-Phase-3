package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.Type;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * [Lab 8 — CoR ConcreteHandler] Υπάρχει το πρακτορείο και είναι έγκυρα τα βασικά πεδία του αιτήματος;
 * [Lab 7 — DAO] Ανακτά το πρακτορείο μέσω {@link AgencyDAO}.
 */
public class AgencyCheck extends BaseCheck {

    private final AgencyDAO agencyDAO;
    private String lastFailMessage = "Invalid agency";

    /** Προεπιλεγμένος constructor με {@link AgencyDAO} από το {@link DAOFactory}. */
    public AgencyCheck() {
        this(DAOFactory.getDAOFactory().getAgencyDAO());
    }

    /** Δημιουργεί έλεγχο πρακτορείου με ρητό {@link AgencyDAO}. */
    public AgencyCheck(AgencyDAO agencyDAO) {
        this.agencyDAO = agencyDAO;
    }

    /** Ελέγχει εγκυρότητα αιτήματος, ύπαρξη πρακτορείου και παρουσία agencyRef (εκτός SETTLEMENT). */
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
