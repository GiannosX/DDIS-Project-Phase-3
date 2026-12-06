package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.fleet.Ship;

/**
 * [Lab 6 — DAO] DAO interface for Ship: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: ship code, e.g. KYD.
 */
public interface ShipDAO {
    List<Ship> loadShips();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    Ship loadShip(String code);

    boolean storeShip(Ship ship);

    boolean deleteShip(String code);
}
