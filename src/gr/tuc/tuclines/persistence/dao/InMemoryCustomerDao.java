package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.users.Customer;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemoryCustomerDao implements CustomerDAO {

    /** In-memory αποθήκη πελατών με κλειδί το email σε πεζούς χαρακτήρες. */
    private Map<String, Customer> customerStore;

    /** Δημιουργεί το DAO πελατών πάνω στο καθορισμένο {@code Map}. */
    public InMemoryCustomerDao(Map<String, Customer> customerStore) {
        this.customerStore = customerStore;
    }

    // Μέθοδοι CRUD του interface CustomerDAO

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
        // Όπως στη User.setEmail: τα emails αποθηκεύονται με πεζούς χαρακτήρες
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
