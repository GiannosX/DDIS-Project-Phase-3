package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.users.Customer;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα Customer: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: email σε πεζούς χαρακτήρες, όπως αποθηκεύεται από τη User.setEmail.
 */
public interface CustomerDAO {
    /** Φορτώνει όλους τους αποθηκευμένους πελάτες. */
    List<Customer> loadCustomers();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει τον πελάτη με το δοθέν email. */
    Customer loadCustomer(String email);

    /** Αποθηκεύει ή ενημερώνει έναν πελάτη. */
    boolean storeCustomer(Customer customer);

    /** Διαγράφει τον πελάτη με το δοθέν email. */
    boolean deleteCustomer(String email);
}
