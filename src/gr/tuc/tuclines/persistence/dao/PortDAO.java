package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.fleet.Port;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα Port: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: κωδικός λιμένα, π.χ. CHQ.
 */
public interface PortDAO {
    /** Φορτώνει όλους τους αποθηκευμένους λιμένες. */
    List<Port> loadPorts();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει τον λιμένα με τον δοθέντα κωδικό. */
    Port loadPort(String code);

    /** Αποθηκεύει ή ενημερώνει έναν λιμένα. */
    boolean storePort(Port port);

    /** Διαγράφει τον λιμένα με τον δοθέντα κωδικό. */
    boolean deletePort(String code);
}
