package gr.tuc.tuclines.controller.agency.checks;

import java.util.function.Function;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.Type;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * [Lab 8 — CoR ConcreteHandler] Επαρκεί το πιστωτικό όριο για το καθαρό ποσό; (FR-AGN-03, BR-06)
 * [Lab 7 — DAO] Ανακτά το πρακτορείο μέσω {@link AgencyDAO}.
 */
public class CreditCheck extends BaseCheck {

    private final AgencyDAO agencyDAO;
    private final Function<AgencyRequest, Double> netAmountEstimator;
    private String lastFailMessage = "Insufficient credit limit";

    /** Προεπιλεγμένος constructor με {@link AgencyDAO} από το {@link DAOFactory}. */
    public CreditCheck() {
        this(DAOFactory.getDAOFactory().getAgencyDAO(), null);
    }

    /** Δημιουργεί έλεγχο πιστωτικού ορίου με ρητό {@link AgencyDAO} και προαιρετικό estimator καθαρού ποσού. */
    public CreditCheck(AgencyDAO agencyDAO, Function<AgencyRequest, Double> netAmountEstimator) {
        this.agencyDAO = agencyDAO;
        this.netAmountEstimator = netAmountEstimator;
    }

    /** Επαληθεύει ότι το διαθέσιμο πιστωτικό όριο καλύπτει το καθαρό ποσό ενός αιτήματος ISSUE. */
    @Override
    protected boolean apply(AgencyRequest request) {
        if (request.getType() != Type.ISSUE) {
            return true;
        }
        Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
        if (agency == null) {
            return fail("Unknown agency: " + request.getAgencyCode());
        }
        Double netAmount;
        if (netAmountEstimator != null) {
            try {
                netAmount = netAmountEstimator.apply(request);
            } catch (IllegalArgumentException | IllegalStateException e) {
                return fail(e.getMessage());
            }
        } else {
            Booking booking = agency.findBooking(request.getAgencyRef());
            if (booking == null) {
                return fail("No reservation found for agencyRef: " + request.getAgencyRef());
            }
            double total = booking.calculateTotal();
            double fareAfterDiscounts = BusinessRules.round2(total - booking.totalFees());
            double commission = agency.calculateCommission(fareAfterDiscounts);
            netAmount = BusinessRules.round2(total - commission);
        }

        if (netAmount == null || netAmount < 0) {
            return fail("Could not compute net amount for ISSUE");
        }
        if (netAmount > agency.availableCredit()) {
            return fail("Insufficient credit limit: required " + netAmount
                    + " EUR, available " + agency.availableCredit() + " EUR (FR-AGN-03)");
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
