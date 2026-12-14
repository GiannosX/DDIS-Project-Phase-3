package gr.tuc.tuclines.controller.agency.priority;

import java.util.List;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/** Strategy (εργ. 7): η σειρά επεξεργασίας των αιτημάτων πρακτορείων (FR-ADM-04). */
public interface PriorityPolicy {

    /** Επιστρέφει νέα λίστα με τα αιτήματα στη σειρά επεξεργασίας. */
    List<AgencyRequest> order(List<AgencyRequest> requests);
}
