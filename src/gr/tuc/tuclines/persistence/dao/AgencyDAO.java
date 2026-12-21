package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.agency.Agency;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα Agency: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: κωδικός πρακτορείου, π.χ. AEGH.
 */
public interface AgencyDAO {

    /** Φορτώνει όλα τα αποθηκευμένα πρακτορεία. */
    List<Agency> loadAgencies();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει το πρακτορείο με τον δοθέντα κωδικό. */
    Agency loadAgency(String code);

    /** Αποθηκεύει ή ενημερώνει ένα πρακτορείο. */
    boolean storeAgency(Agency agency);

    /** Διαγράφει το πρακτορείο με τον δοθέντα κωδικό. */
    boolean deleteAgency(String code);
}
