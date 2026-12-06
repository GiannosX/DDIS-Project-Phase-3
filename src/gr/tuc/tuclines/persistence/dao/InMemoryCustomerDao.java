package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.users.Customer;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemoryCustomerDao implements CustomerDAO {

    private Map<String, Customer> customerStore;

    public InMemoryCustomerDao(Map<String, Customer> customerStore) {
        this.customerStore = customerStore;
    }

    @Override
    public List<Customer> loadCustomers() {
        List<Customer> r = new LinkedList<Customer>();
        for (Customer customer : customerStore.values()) {
            r.add(customer);
        }
        return r;
    }

    @Override
    public Customer loadCustomer(String email) {
        // as in User.setEmail: emails are stored in lower case
        return customerStore.get(email.toLowerCase());
    }

    @Override
    public boolean storeCustomer(Customer customer) {
        customerStore.put(customer.getEmail(), customer);
        return true;
    }

    @Override
    public boolean deleteCustomer(String email) {
        if (customerStore.containsKey(email.toLowerCase())) {
            customerStore.remove(email.toLowerCase());
            System.out.println("Customer " + email + " deleted.");
            return true;
        } else {
            System.out.println("Could not find customer " + email + " to delete.");
            return false;
        }
    }
}
