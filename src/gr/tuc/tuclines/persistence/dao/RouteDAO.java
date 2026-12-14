package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.schedule.Route;

/**
 * [Lab 6 — DAO] DAO interface for Route: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: departure-arrival port codes, e.g. CHQ-PIR.
 * The key is unique only if GRAMMES.DAT has a single route per port pair:
*/
public interface RouteDAO {
    List<Route> loadRoutes();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    Route loadRoute(String code);

    boolean storeRoute(Route route);

    boolean deleteRoute(String code);
}
