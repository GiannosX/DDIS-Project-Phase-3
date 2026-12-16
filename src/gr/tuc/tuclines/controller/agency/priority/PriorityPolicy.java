package gr.tuc.tuclines.controller.agency.priority;

import java.util.List;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/** [Lab 8 — Strategy] Η σειρά επεξεργασίας των αιτημάτων πρακτορείων (FR-ADM-04). */
public interface PriorityPolicy {

    /** Επιστρέφει νέα λίστα με τα αιτήματα στη σειρά επεξεργασίας. */
    List<AgencyRequest> order(List<AgencyRequest> requests);
}
