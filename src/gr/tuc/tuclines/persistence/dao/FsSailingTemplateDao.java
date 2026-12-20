package gr.tuc.tuclines.persistence.dao;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.SailingTemplate;

/** [Lab 7 — DAO] File implementation, like {@code FsRecipeDao}: a sailing template. */
public class FsSailingTemplateDao extends FsDao<SailingTemplate> implements SailingTemplateDAO {

    private final RouteDAO routeDAO;
    private final ShipDAO shipDAO;

    public FsSailingTemplateDao(FsFolder<SailingTemplate> folder, RouteDAO routeDAO, ShipDAO shipDAO) {
        super(folder);
        this.routeDAO = routeDAO;
        this.shipDAO = shipDAO;
    }

    @Override
    public List<SailingTemplate> loadSailingTemplates() {
        return loadAll();
    }

    @Override
    public SailingTemplate loadSailingTemplate(String code) {
        return load(code);
    }

    @Override
    public boolean storeSailingTemplate(SailingTemplate sailingTemplate) {
        return store(sailingTemplate);
    }

    @Override
    public boolean deleteSailingTemplate(String code) {
        return delete(code);
    }

    @Override
    protected String entity() {
        return "Sailing template";
    }

    @Override
    protected String keyOf(SailingTemplate template) {
        return template.getCode();
    }

    @Override
    protected Map<String, Object> marshal(SailingTemplate t) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", t.getCode());
        f.put("route", t.getRoute().code());
        f.put("ship", t.getShip().getCode());
        f.put("departureTime", t.getDepartureTime());
        f.put("weekDays", t.getWeekDays());
        f.put("validFrom", t.getValidFrom());
        f.put("validTo", t.getValidTo());
        return f;
    }

    @Override
    protected SailingTemplate unMarshal(Map<String, Object> f) {
        return new SailingTemplate(text(f, "code"),
                found(routeDAO.loadRoute(text(f, "route")), "route " + text(f, "route")),
                found(shipDAO.loadShip(text(f, "ship")), "ship " + text(f, "ship")),
                LocalTime.parse(text(f, "departureTime")), text(f, "weekDays"),
                LocalDate.parse(text(f, "validFrom")), LocalDate.parse(text(f, "validTo")));
    }
}
