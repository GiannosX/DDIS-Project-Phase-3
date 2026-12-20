package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/**
 * Chain of Responsibility (εργ. 7): κάθε κρίκος κάνει έναν έλεγχο. Ο πρώτος που
 * αποτυγχάνει δίνει τον λόγο απόρριψης. null σημαίνει ότι πέρασαν όλοι.
 */
public abstract class RequestCheck {

    private RequestCheck next;

    /** Συνδέει τον επόμενο κρίκο και τον επιστρέφει, για αλυσίδωση. */
    public RequestCheck linkWith(RequestCheck next) {
        this.next = next;
        return next;
    }

    public final String check(AgencyRequest request) {
        String reason = doCheck(request);
        if (reason != null) {
            return reason;
        }
        return next == null ? null : next.check(request);
    }

    /** @return λόγος απόρριψης, ή null αν ο έλεγχος πέρασε */
    protected abstract String doCheck(AgencyRequest request);
}
