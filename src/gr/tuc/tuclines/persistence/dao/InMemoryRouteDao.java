package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.Route;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemoryRouteDao implements RouteDAO {

    /** In-memory αποθήκη διαδρομών με κλειδί τον κωδικό διαδρομής. */
    private Map<String, Route> routeStore;

    /** Δημιουργεί το DAO διαδρομών πάνω στο καθορισμένο {@code Map}. */
    public InMemoryRouteDao(Map<String, Route> routeStore) {
        this.routeStore = routeStore;
    }

    // Μέθοδοι CRUD του interface RouteDAO

    @Override
    public List<Route> loadRoutes() {
        List<Route> r = new LinkedList<Route>();
        for (Route route : routeStore.values()) {
            r.add(route);
        }
        return r;
    }

    @Override
    public Route loadRoute(String code) {
        return routeStore.get(code);
    }

    @Override
    public boolean storeRoute(Route route) {
        routeStore.put(route.code(), route);
        return true;
    }

    @Override
    public boolean deleteRoute(String code) {
        if (routeStore.containsKey(code)) {
            routeStore.remove(code);
            System.out.println("Route " + code + " deleted.");
            return true;
        } else {
            System.out.println("Could not find route " + code + " to delete.");
            return false;
        }
    }
}
