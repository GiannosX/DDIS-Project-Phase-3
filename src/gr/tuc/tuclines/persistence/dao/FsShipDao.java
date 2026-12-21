package gr.tuc.tuclines.persistence.dao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.fleet.Ship;

/** [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: ένα πλοίο, οι χωρητικότητές του και οι καμπίνες του. */
public class FsShipDao extends FsDao<Ship> implements ShipDAO {

    /** Δημιουργεί το DAO πλοίων με τον καθορισμένο φάκελο αποθήκευσης. */
    public FsShipDao(FsFolder<Ship> folder) {
        super(folder);
    }

    // Μέθοδοι CRUD του interface ShipDAO

    @Override
    public List<Ship> loadShips() {
        return loadAll();
    }

    @Override
    public Ship loadShip(String code) {
        return load(code);
    }

    @Override
    public boolean storeShip(Ship ship) {
        return store(ship);
    }

    @Override
    public boolean deleteShip(String code) {
        return delete(code);
    }

    // Μετατροπή πλοίου και καμπινών από και προς Map για αποθήκευση σε αρχείο

    @Override
    protected String entity() {
        return "Ship";
    }

    @Override
    protected String keyOf(Ship ship) {
        return ship.getCode();
    }

    @Override
    protected Map<String, Object> marshal(Ship ship) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", ship.getCode());
        f.put("name", ship.getName());
        f.put("deckSeats", ship.getDeckSeats());
        f.put("numberedSeats", ship.getNumberedSeats());
        f.put("carSpaces", ship.getCarSpaces());
        f.put("motorcycleSpaces", ship.getMotorcycleSpaces());
        f.put("truckSpaces", ship.getTruckSpaces());
        f.put("cancelBeaufortLimit", ship.getCancelBeaufortLimit());
        List<Object> cabins = new ArrayList<Object>();
        for (Cabin c : ship.getCabins()) {
            Map<String, Object> cabin = new LinkedHashMap<String, Object>();
            cabin.put("number", c.getNumber());
            cabin.put("beds", c.getBeds());
            cabins.add(cabin);
        }
        f.put("cabins", cabins);
        return f;
    }

    @Override
    protected Ship unMarshal(Map<String, Object> f) {
        Ship ship = new Ship(text(f, "code"), text(f, "name"), integer(f, "deckSeats"), integer(f, "numberedSeats"),
                integer(f, "carSpaces"), integer(f, "motorcycleSpaces"), integer(f, "truckSpaces"),
                integer(f, "cancelBeaufortLimit"));
        for (Map<String, Object> cabin : list(f, "cabins")) {
            ship.addCabin(text(cabin, "number"), integer(cabin, "beds"));
        }
        return ship;
    }
}
