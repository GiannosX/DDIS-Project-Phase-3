package gr.tuc.tuclines.persistence.dao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Season;

/** [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: μία διαδρομή (Route) και τα ναύλα της. */
public class FsRouteDao extends FsDao<Route> implements RouteDAO {

    /** DAO λιμένων για την επίλυση λιμένων αναχώρησης και άφιξης. */
    private final PortDAO portDAO;

    /** Δημιουργεί το DAO διαδρομών με τον φάκελο αποθήκευσης και το {@link PortDAO}. */
    public FsRouteDao(FsFolder<Route> folder, PortDAO portDAO) {
        super(folder);
        this.portDAO = portDAO;
    }

    @Override
    public List<Route> loadRoutes() {
        return loadAll();
    }

    @Override
    public Route loadRoute(String code) {
        return load(code);
    }

    @Override
    public boolean storeRoute(Route route) {
        return store(route);
    }

    @Override
    public boolean deleteRoute(String code) {
        return delete(code);
    }

    @Override
    protected String entity() {
        return "Route";
    }

    @Override
    protected String keyOf(Route route) {
        return route.code();
    }

    @Override
    protected Map<String, Object> marshal(Route route) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", route.code());
        f.put("departurePort", route.getDeparturePort().getCode());
        f.put("arrivalPort", route.getArrivalPort().getCode());
        f.put("durationMinutes", route.getDurationMinutes());
        List<Object> fares = new ArrayList<Object>();
        for (Fare x : route.getFares()) {
            Map<String, Object> fare = new LinkedHashMap<String, Object>();
            fare.put("category", x.getCategory().name());
            fare.put("season", x.getSeason().name());
            fare.put("price", x.getPrice());
            fares.add(fare);
        }
        f.put("fares", fares);
        return f;
    }

    @Override
    protected Route unMarshal(Map<String, Object> f) {
        Route route = new Route(port(f, "departurePort"), port(f, "arrivalPort"), integer(f, "durationMinutes"));
        for (Map<String, Object> fare : list(f, "fares")) {
            route.setFare(new Fare(FareCategory.valueOf(text(fare, "category")), Season.valueOf(text(fare, "season")),
                    decimal(fare, "price")));
        }
        return route;
    }

    /** Ανακτά τον λιμένα που αντιστοιχεί στο πεδίο {@code name}, ελέγχοντας ότι υπάρχει. */
    private Port port(Map<String, Object> f, String name) {
        return found(portDAO.loadPort(text(f, name)), "port " + text(f, name));
    }
}
