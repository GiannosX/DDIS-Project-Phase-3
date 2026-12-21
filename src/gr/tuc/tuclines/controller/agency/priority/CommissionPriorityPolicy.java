package gr.tuc.tuclines.controller.agency.priority;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * Εναλλακτική στρατηγική προτεραιότητας (FR-ADM-04, BR-06): προηγούνται τα πρακτορεία
 * με μεγαλύτερο ποσοστό προμήθειας (π.χ. οι 3 μεγάλοι συνεργάτες με 10% πριν το 8%),
 * με ισοβαθμία κατά σειρά δημιουργίας (FIFO).
 */
public class CommissionPriorityPolicy implements PriorityPolicy {

    private final AgencyDAO agencyDAO;

    /** Προεπιλεγμένος constructor με {@link AgencyDAO} από το {@link DAOFactory}. */
    public CommissionPriorityPolicy() {
        this(DAOFactory.getDAOFactory().getAgencyDAO());
    }

    /** Δημιουργεί πολιτική προτεραιότητας με ρητό {@link AgencyDAO}. */
    public CommissionPriorityPolicy(AgencyDAO agencyDAO) {
        this.agencyDAO = agencyDAO;
    }

    /** Ταξινομεί τα αιτήματα κατά φθίνουσα προμήθεια πρακτορείου και δευτερευόντως FIFO. */
    @Override
    public List<AgencyRequest> order(List<AgencyRequest> requests) {
        List<AgencyRequest> ordered = new ArrayList<>(requests);
        ordered.sort(Comparator
                .comparingDouble(this::commissionOf).reversed()
                .thenComparing(AgencyRequest::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())));
        return ordered;
    }

    private double commissionOf(AgencyRequest req) {
        if (req.getAgencyCode() == null) {
            return -1.0;
        }
        Agency agency = agencyDAO.loadAgency(req.getAgencyCode());
        return agency == null ? -1.0 : agency.getCommissionRate();
    }
}
