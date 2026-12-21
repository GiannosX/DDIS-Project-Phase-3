package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.fleet.Ship;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemoryShipDao implements ShipDAO {

    /** In-memory αποθήκη πλοίων με κλειδί τον κωδικό πλοίου. */
    private Map<String, Ship> shipStore;

    /** Δημιουργεί το DAO πλοίων πάνω στο καθορισμένο {@code Map}. */
    public InMemoryShipDao(Map<String, Ship> shipStore) {
        this.shipStore = shipStore;
    }

    // Μέθοδοι CRUD του interface ShipDAO

    @Override
    public List<Ship> loadShips() {
        List<Ship> r = new LinkedList<Ship>();
        for (Ship ship : shipStore.values()) {
            r.add(ship);
        }
        return r;
    }

    @Override
    public Ship loadShip(String code) {
        return shipStore.get(code);
    }

    @Override
    public boolean storeShip(Ship ship) {
        shipStore.put(ship.getCode(), ship);
        return true;
    }

    @Override
    public boolean deleteShip(String code) {
        if (shipStore.containsKey(code)) {
            shipStore.remove(code);
            System.out.println("Ship " + code + " deleted.");
            return true;
        } else {
            System.out.println("Could not find ship " + code + " to delete.");
            return false;
        }
    }
}
