package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.schedule.SailingTemplate;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα SailingTemplate: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: κωδικός προτύπου δρομολογίου, π.χ. T101.
 */
public interface SailingTemplateDAO {
    /** Φορτώνει όλα τα αποθηκευμένα πρότυπα δρομολογίων. */
    List<SailingTemplate> loadSailingTemplates();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει το πρότυπο δρομολογίου με τον δοθέντα κωδικό. */
    SailingTemplate loadSailingTemplate(String code);

    /** Αποθηκεύει ή ενημερώνει ένα πρότυπο δρομολογίου. */
    boolean storeSailingTemplate(SailingTemplate sailingTemplate);

    /** Διαγράφει το πρότυπο δρομολογίου με τον δοθέντα κωδικό. */
    boolean deleteSailingTemplate(String code);
}
