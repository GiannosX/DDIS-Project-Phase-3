package gr.tuc.tuclines.persistence.dao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.weather.WeatherReport;

/** [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: ένας λιμένας και τα δελτία καιρού του. */
public class FsPortDao extends FsDao<Port> implements PortDAO {

    /** Δημιουργεί το DAO λιμένων με τον δοθέντα φάκελο αποθήκευσης. */
    public FsPortDao(FsFolder<Port> folder) {
        super(folder);
    }

    @Override
    public List<Port> loadPorts() {
        return loadAll();
    }

    @Override
    public Port loadPort(String code) {
        return load(code);
    }

    @Override
    public boolean storePort(Port port) {
        return store(port);
    }

    @Override
    public boolean deletePort(String code) {
        return delete(code);
    }

    @Override
    protected String entity() {
        return "Port";
    }

    @Override
    protected String keyOf(Port port) {
        return port.getCode();
    }

    @Override
    protected Map<String, Object> marshal(Port port) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", port.getCode());
        f.put("name", port.getName());
        List<Object> reports = new ArrayList<Object>();
        for (WeatherReport r : port.getWeatherReports()) {
            Map<String, Object> w = new LinkedHashMap<String, Object>();
            w.put("id", r.getBulletinId());
            w.put("receivedAt", r.getReceivedAt());
            w.put("validFrom", r.getValidFrom());
            w.put("validTo", r.getBanEndsAt());
            w.put("windForceBf", r.getWindForceBf());
            w.put("sailingBan", r.isSailingBan());
            reports.add(w);
        }
        f.put("weatherReports", reports);
        return f;
    }

    @Override
    protected Port unMarshal(Map<String, Object> f) {
        Port port = new Port(text(f, "code"), text(f, "name"));
        for (Map<String, Object> w : list(f, "weatherReports")) {
            port.addWeatherReport(new WeatherReport(text(w, "id"), port, time(w, "receivedAt"),
                    time(w, "validFrom"), time(w, "validTo"), integer(w, "windForceBf"), flag(w, "sailingBan")));
        }
        return port;
    }
}
