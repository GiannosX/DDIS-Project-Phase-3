package gr.tuc.tuclines.persistence.dao;

import java.util.List;
import java.util.Map;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για ό,τι δεν έχει σταλεί ακόμη στον server: αποτελέσματα αιτημάτων
 * πρακτορείων, δηλώσεις πωλήσεων και επιστροφές χρημάτων. Αποθηκεύονται μαζί με τα υπόλοιπα δεδομένα,
 * ώστε να σταλούν και μετά από επανεκκίνηση και να μη χαθεί τίποτα (NFR-05).
 */
public interface OutboxDAO {

    /** Τα μηνύματα που περιμένουν σε ένα outbox (π.χ. "results"), με τη σειρά που μπήκαν. */
    List<Map<String, Object>> loadPending(String outbox);

    /** Αποθηκεύει ό,τι περιμένει τώρα σε ένα outbox. Κενή λίστα σημαίνει ότι στάλθηκαν όλα. */
    boolean storePending(String outbox, List<Map<String, Object>> messages);
}
