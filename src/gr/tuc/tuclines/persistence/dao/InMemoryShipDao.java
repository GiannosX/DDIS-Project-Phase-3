package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.fleet.Ship;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemoryShipDao implements ShipDAO {

    private Map<String, Ship> shipStore;

    public InMemoryShipDao(Map<String, Ship> shipStore) {
        this.shipStore = shipStore;
    }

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
