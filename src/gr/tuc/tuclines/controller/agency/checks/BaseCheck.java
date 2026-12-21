package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/**
 * [Lab 8 — Chain of Responsibility] Αντίστοιχη της {@code checks.BaseCheck}: κάθε κρίκος κρατά
 * τον επόμενο και υλοποιεί μόνο τις {@link #apply(AgencyRequest)} και {@link #failMessage()}. Αν ένας
 * έλεγχος αποτύχει, η {@link #handle(AgencyRequest)} πετά {@link IllegalStateException} και οι επόμενοι κρίκοι δεν εκτελούνται.
 */
public abstract class BaseCheck implements RequestCheck {

    private RequestCheck next;

    @Override
    public void setNext(RequestCheck next) {
        this.next = next;
    }

    @Override
    public void handle(AgencyRequest request) {
        if (!apply(request)) {
            throw new IllegalStateException(failMessage());
        }
        if (next != null) {
            next.handle(request);
        }
    }

    /** @return {@code true} αν ο έλεγχος πέρασε, {@code false} αν απέτυχε (Lab 8, Βήμα 3-4) */
    protected abstract boolean apply(AgencyRequest request);

    /**
     * @return ο λόγος απόρριψης όταν η {@link #apply(AgencyRequest)} επιστρέφει {@code false}.
     *         Οι κρίκοι κρατούν τον λόγο του τελευταίου αποτυχημένου ελέγχου, επειδή επιστρέφεται
     *         στο πρακτορείο με το αποτέλεσμα (π.χ. "requested 3, available 1").
     */
    protected abstract String failMessage();
}
