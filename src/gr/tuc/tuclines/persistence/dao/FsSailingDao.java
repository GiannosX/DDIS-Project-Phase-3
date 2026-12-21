package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.SailingTemplate;

/**
 * [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: ένα δρομολόγιο (Sailing) και η κατάστασή του.
 * Οι κρατήσεις του βρίσκονται στα δικά τους αρχεία: η {@link FsBookingDao} τις συνδέει με αυτό.
 */
public class FsSailingDao extends FsDao<Sailing> implements SailingDAO {

    // Εξαρτώμενα DAO για την επίλυση διαδρομής, πλοίου και προτύπου δρομολογίου
    private final RouteDAO routeDAO;
    private final ShipDAO shipDAO;
    private final SailingTemplateDAO templateDAO;

    /** Δημιουργεί το DAO δρομολογίων με τις απαραίτητες εξαρτήσεις DAO. */
    public FsSailingDao(FsFolder<Sailing> folder, RouteDAO routeDAO, ShipDAO shipDAO,
                        SailingTemplateDAO templateDAO) {
        super(folder);
        this.routeDAO = routeDAO;
        this.shipDAO = shipDAO;
        this.templateDAO = templateDAO;
    }

    @Override
    public List<Sailing> loadSailings() {
        return loadAll();
    }

    @Override
    public Sailing loadSailing(String sailingId) {
        return load(sailingId);
    }

    @Override
    public boolean storeSailing(Sailing sailing) {
        return store(sailing);
    }

    @Override
    public boolean deleteSailing(String sailingId) {
        return delete(sailingId);
    }

    @Override
    protected String entity() {
        return "Sailing";
    }

    @Override
    protected String keyOf(Sailing sailing) {
        return sailing.getId();
    }

    @Override
    protected Map<String, Object> marshal(Sailing s) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", s.getId());
        f.put("route", s.getRoute().code());
        f.put("ship", s.getShip().getCode());
        f.put("template", s.getTemplate() == null ? null : s.getTemplate().getCode());
        f.put("scheduledDeparture", s.getScheduledDeparture());
        f.put("estimatedDeparture", s.getEstimatedDeparture());
        f.put("status", s.getStatus().name());
        f.put("statusBeforeDelay", s.getStatusBeforeDelay() == null ? null : s.getStatusBeforeDelay().name());
        return f;
    }

    @Override
    protected Sailing unMarshal(Map<String, Object> f) {
        String templateCode = text(f, "template");
        SailingTemplate template = templateCode == null ? null : templateDAO.loadSailingTemplate(templateCode);
        Sailing sailing = new Sailing(text(f, "code"),
                found(routeDAO.loadRoute(text(f, "route")), "route " + text(f, "route")),
                found(shipDAO.loadShip(text(f, "ship")), "ship " + text(f, "ship")),
                template, time(f, "scheduledDeparture"));
        String before = text(f, "statusBeforeDelay");
        sailing.restore(SailingStatus.valueOf(text(f, "status")), time(f, "estimatedDeparture"),
                before == null ? null : SailingStatus.valueOf(before));
        return sailing;
    }
}
