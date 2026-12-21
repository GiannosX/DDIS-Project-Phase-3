package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/**
 * [Lab 8 — Chain of Responsibility] Handler, αντίστοιχο του {@code checks.TransferCheck}: κρίκος της αλυσίδας
 * ελέγχων ενός αιτήματος πρακτορείου. Ο κοινός κώδικας των κρίκων βρίσκεται στην {@link BaseCheck}.
 */
public interface RequestCheck {

    /** Ορίζει τον επόμενο κρίκο της αλυσίδας (Lab 8, Βήμα 3 και 5α). */
    void setNext(RequestCheck next);

    /** Εκτελεί τον έλεγχο και προωθεί το αίτημα στον επόμενο κρίκο· πετά exception αν αποτύχει. */
    void handle(AgencyRequest request) throws IllegalStateException;
}
