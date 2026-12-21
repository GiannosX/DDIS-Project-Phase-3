package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα Sailing: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: sailingId, π.χ. T101-20270706 (ReadMe §3.1).
 */
public interface SailingDAO {
    // TODO: ειδικά ερωτήματα, π.χ. αναζήτηση κατά ημερομηνία ή λιμένα

    /** Φορτώνει όλα τα αποθηκευμένα δρομολόγια (Sailing). */
    List<Sailing> loadSailings();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει το δρομολόγιο με το δοθέν sailingId. */
    Sailing loadSailing(String sailingId);

    /** Αποθηκεύει ή ενημερώνει ένα δρομολόγιο. */
    boolean storeSailing(Sailing sailing);

    /** Διαγράφει το δρομολόγιο με το δοθέν sailingId. */
    boolean deleteSailing(String sailingId);
}
