package gr.tuc.tuclines.controller.agency.priority;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * Εναλλακτική στρατηγική προτεραιότητας (FR-ADM-04): προηγούνται τα πρακτορεία
 * με μεγαλύτερο πιστωτικό όριο, με ισοβαθμία κατά σειρά δημιουργίας (FIFO).
 */
public class CreditLimitPriorityPolicy implements PriorityPolicy {

    private final AgencyDAO agencyDAO;

    /** Προεπιλεγμένος constructor με {@link AgencyDAO} από το {@link DAOFactory}. */
    public CreditLimitPriorityPolicy() {
        this(DAOFactory.getDAOFactory().getAgencyDAO());
    }

    /** Δημιουργεί πολιτική προτεραιότητας με ρητό {@link AgencyDAO}. */
    public CreditLimitPriorityPolicy(AgencyDAO agencyDAO) {
        this.agencyDAO = agencyDAO;
    }

    /** Ταξινομεί τα αιτήματα κατά φθίνον πιστωτικό όριο πρακτορείου και δευτερευόντως FIFO. */
    @Override
    public List<AgencyRequest> order(List<AgencyRequest> requests) {
        List<AgencyRequest> ordered = new ArrayList<>(requests);
        ordered.sort(Comparator
                .comparingDouble(this::creditLimitOf).reversed()
                .thenComparing(AgencyRequest::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())));
        return ordered;
    }

    private double creditLimitOf(AgencyRequest req) {
        if (req.getAgencyCode() == null) {
            return -1.0;
        }
        Agency agency = agencyDAO.loadAgency(req.getAgencyCode());
        return agency == null ? -1.0 : agency.getCreditLimit();
    }
}
