package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.schedule.Route;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα Route: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: κωδικοί λιμένα αναχώρησης-άφιξης, π.χ. CHQ-PIR.
 * Το κλειδί είναι μοναδικό μόνο εφόσον το GRAMMES.DAT περιέχει μία διαδρομή ανά ζεύγος λιμένων.
 */
public interface RouteDAO {
    /** Φορτώνει όλες τις αποθηκευμένες διαδρομές. */
    List<Route> loadRoutes();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει τη διαδρομή με τον δοθέντα κωδικό. */
    Route loadRoute(String code);

    /** Αποθηκεύει ή ενημερώνει μια διαδρομή. */
    boolean storeRoute(Route route);

    /** Διαγράφει τη διαδρομή με τον δοθέντα κωδικό. */
    boolean deleteRoute(String code);
}
