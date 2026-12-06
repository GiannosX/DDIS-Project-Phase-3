package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.Route;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemoryRouteDao implements RouteDAO {

    private Map<String, Route> routeStore;

    public InMemoryRouteDao(Map<String, Route> routeStore) {
        this.routeStore = routeStore;
    }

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
