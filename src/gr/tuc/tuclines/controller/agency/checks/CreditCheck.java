package gr.tuc.tuclines.controller.agency.checks;

import java.util.function.Function;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.Type;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/** Επαρκεί το πιστωτικό όριο για το καθαρό ποσό; (FR-AGN-03, BR-06) */
public class CreditCheck extends RequestCheck {

    private final AgencyDAO agencyDAO;
    private final Function<AgencyRequest, Double> netAmountEstimator;

    public CreditCheck() {
        this(DAOFactory.getDAOFactory().getAgencyDAO(), null);
    }

    public CreditCheck(AgencyDAO agencyDAO, Function<AgencyRequest, Double> netAmountEstimator) {
        this.agencyDAO = agencyDAO;
        this.netAmountEstimator = netAmountEstimator;
    }

    @Override
    protected String doCheck(AgencyRequest request) {
        if (request.getType() != Type.ISSUE) {
            return null;
        }
        Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
        if (agency == null) {
            return "Unknown agency: " + request.getAgencyCode();
        }
        Double netAmount;
        if (netAmountEstimator != null) {
            try {
                netAmount = netAmountEstimator.apply(request);
            } catch (IllegalArgumentException | IllegalStateException e) {
                return e.getMessage();
            }
        } else {
            Booking booking = agency.findBooking(request.getAgencyRef());
            if (booking == null) {
                return "No reservation found for agencyRef: " + request.getAgencyRef();
            }
            double total = booking.calculateTotal();
            double fareAfterDiscounts = BusinessRules.round2(total - booking.totalFees());
            double commission = agency.calculateCommission(fareAfterDiscounts);
            netAmount = BusinessRules.round2(total - commission);
        }

        if (netAmount == null || netAmount < 0) {
            return "Could not compute net amount for ISSUE";
        }
        if (netAmount > agency.availableCredit()) {
            return "Insufficient credit limit: required " + netAmount
                    + " EUR, available " + agency.availableCredit() + " EUR (FR-AGN-03)";
        }
        return null;
    }
}
