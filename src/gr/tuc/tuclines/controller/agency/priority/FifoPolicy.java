package gr.tuc.tuclines.controller.agency.priority;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/** Προεπιλογή (BR-06): με τη σειρά δημιουργίας (FIFO). */
public class FifoPolicy implements PriorityPolicy {

    /** Ταξινομεί τα αιτήματα με αύξουσα σειρά χρόνου δημιουργίας (FIFO). */
    @Override
    public List<AgencyRequest> order(List<AgencyRequest> requests) {
        List<AgencyRequest> ordered = new ArrayList<>(requests);
        ordered.sort(Comparator.comparing(
                AgencyRequest::getCreatedAt,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return ordered;
    }
}
