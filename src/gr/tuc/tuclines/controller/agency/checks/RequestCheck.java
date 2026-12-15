package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/**
 * [Lab 7 — Chain of Responsibility] Κοινή βασική κλάση (αντίστοιχη της {@code BaseCheck}):
 * κάθε κρίκος κρατά τον επόμενο ({@code next}) και υλοποιεί μόνο {@link #apply(AgencyRequest)}
 * και {@link #failMessage()}. Αν ένας έλεγχος αποτύχει, η {@link #handle(AgencyRequest)} πετά
 * {@link IllegalStateException} και οι επόμενοι κρίκοι δεν εκτελούνται.
 */
public abstract class RequestCheck {

    private RequestCheck next;

    /** Ορίζει τον επόμενο κρίκο της αλυσίδας (Lab 7, Βήμα 3 & 5α). */
    public void setNext(RequestCheck next) {
        this.next = next;
    }

    /** Συνδέει τον επόμενο κρίκο και τον επιστρέφει, για ευκολία αλυσίδωσης. */
    public RequestCheck linkWith(RequestCheck next) {
        setNext(next);
        return next;
    }

    /**
     * Εκτελεί τον έλεγχο αυτού του κρίκου και, αν περάσει, προωθεί το αίτημα στον επόμενο (Lab 7, Βήμα 3).
     *
     * @throws IllegalStateException με το {@link #failMessage()} αν ο έλεγχος αποτύχει
     */
    public final void handle(AgencyRequest request) {
        if (!apply(request)) {
            throw new IllegalStateException(failMessage());
        }
        if (next != null) {
            next.handle(request);
        }
    }

    /**
     * Εναλλακτική κλήση που επιστρέφει τον λόγο απόρριψης ή {@code null} αν πέρασαν όλοι οι έλεγχοι.
     */
    public final String check(AgencyRequest request) {
        try {
            handle(request);
            return null;
        } catch (IllegalStateException e) {
            return e.getMessage();
        }
    }

    /** @return {@code true} αν ο έλεγχος πέτυχε, {@code false} αν απέτυχε (Lab 7, Βήμα 3-4) */
    protected abstract boolean apply(AgencyRequest request);

    /** @return μήνυμα απόρριψης όταν η {@link #apply(AgencyRequest)} επιστρέφει {@code false} */
    protected abstract String failMessage();
}
