package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.users.Customer;

/**
 * [Lab 6 — DAO] DAO interface for Customer: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: email in lower case, as stored by User.setEmail.
 */
public interface CustomerDAO {
    List<Customer> loadCustomers();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    Customer loadCustomer(String email);

    boolean storeCustomer(Customer customer);

    boolean deleteCustomer(String email);
}
