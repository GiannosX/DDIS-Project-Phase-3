package gr.tuc.tuclines.controller.operations;

/**
 * [Lab 10 — Command] Όπως το {@code lab.com_obs.calc.Command}: μία αλλαγή του διαχειριστή
 * (πλοίο, χωρητικότητα, ναύλος, ώρα αναχώρησης) με όλα τα απαραίτητα δεδομένα ώστε να μπορεί
 * να αναιρεθεί (undo). Ο Invoker είναι ο {@link ScheduleController}, ο οποίος διατηρεί
 * τις εκτελεσμένες εντολές στο ιστορικό του.
 */
public interface AdminCommand {

    /** Εκτελεί την αλλαγή. Πετάει IllegalStateException / IllegalArgumentException με την αιτία αν δεν επιτρέπεται. */
    void execute();

    /** Επαναφέρει την τιμή πριν από την {@link #execute()}. Πετάει IllegalStateException αν δεν επιτρέπεται πλέον. */
    void undo();
}
