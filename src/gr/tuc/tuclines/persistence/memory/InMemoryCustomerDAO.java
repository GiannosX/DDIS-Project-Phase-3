package gr.tuc.tuclines.persistence.memory;

import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.persistence.dao.CustomerDAO;

class InMemoryCustomerDAO extends InMemoryDAO<Customer, String> implements CustomerDAO {

    InMemoryCustomerDAO() {
        super(Customer::getEmail);
    }
}
