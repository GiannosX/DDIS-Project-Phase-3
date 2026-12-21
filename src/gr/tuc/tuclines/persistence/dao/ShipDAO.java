package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.fleet.Ship;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα Ship: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: κωδικός πλοίου, π.χ. KYD.
 */
public interface ShipDAO {
    /** Φορτώνει όλα τα αποθηκευμένα πλοία. */
    List<Ship> loadShips();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει το πλοίο με τον δοθέντα κωδικό. */
    Ship loadShip(String code);

    /** Αποθηκεύει ή ενημερώνει ένα πλοίο. */
    boolean storeShip(Ship ship);

    /** Διαγράφει το πλοίο με τον δοθέντα κωδικό. */
    boolean deleteShip(String code);
}
