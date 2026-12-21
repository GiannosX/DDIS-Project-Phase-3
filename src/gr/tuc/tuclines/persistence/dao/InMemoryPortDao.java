package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.fleet.Port;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemoryPortDao implements PortDAO {

    /** In-memory αποθήκη λιμανιών με κλειδί τον κωδικό λιμανιού. */
    private Map<String, Port> portStore;

    /** Δημιουργεί το DAO λιμανιών πάνω στο καθορισμένο {@code Map}. */
    public InMemoryPortDao(Map<String, Port> portStore) {
        this.portStore = portStore;
    }

    // Μέθοδοι CRUD του interface PortDAO

    @Override
    public List<Port> loadPorts() {
        List<Port> r = new LinkedList<Port>();
        for (Port port : portStore.values()) {
            r.add(port);
        }
        return r;
    }

    @Override
    public Port loadPort(String code) {
        return portStore.get(code);
    }

    @Override
    public boolean storePort(Port port) {
        portStore.put(port.getCode(), port);
        return true;
    }

    @Override
    public boolean deletePort(String code) {
        if (portStore.containsKey(code)) {
            portStore.remove(code);
            System.out.println("Port " + code + " deleted.");
            return true;
        } else {
            System.out.println("Could not find port " + code + " to delete.");
            return false;
        }
    }
}
