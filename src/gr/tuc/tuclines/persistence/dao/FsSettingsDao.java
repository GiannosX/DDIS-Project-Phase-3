package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedHashMap;
import java.util.Map;

import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.policy.SystemSettings;

/** [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: ένα αρχείο με τις ρυθμίσεις του συστήματος. */
public class FsSettingsDao extends FsDao<SystemSettings> implements SettingsDAO {

    /** Σταθερό κλειδί αρχείου για τις ρυθμίσεις του συστήματος. */
    private static final String KEY = "settings";

    /** Δημιουργεί το DAO ρυθμίσεων με τον καθορισμένο φάκελο αποθήκευσης. */
    public FsSettingsDao(FsFolder<SystemSettings> folder) {
        super(folder);
    }

    // Μέθοδοι φόρτωσης και αποθήκευσης του SettingsDAO

    @Override
    public SystemSettings loadSettings() {
        return load(KEY);
    }

    @Override
    public boolean storeSettings(SystemSettings settings) {
        return store(settings);
    }

    // Μετατροπή ρυθμίσεων και παραμέτρων του OperatingPolicy από και προς Map

    @Override
    protected String entity() {
        return "Settings";
    }

    @Override
    protected String keyOf(SystemSettings settings) {
        return KEY;
    }

    @Override
    protected Map<String, Object> marshal(SystemSettings settings) {
        OperatingPolicy policy = OperatingPolicy.getInstance();
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", KEY);
        f.put("currentTime", settings.getCurrentTime());
        f.put("simulationEnd", settings.getSimulationEnd());
        f.put("agencyFetchedUntil", settings.getAgencyFetchedUntil());
        f.put("weatherFetchedUntil", settings.getWeatherFetchedUntil());
        f.put("cancelDelayLimit", policy.getCancelDelayLimit());
        f.put("freeCancelDelayLimit", policy.getFreeCancelDelayLimit());
        f.put("warningBeaufortLimit", policy.getWarningBeaufortLimit());
        f.put("holdDuration", policy.getHoldDuration());
        f.put("agencyPriority", policy.getAgencyPriority());
        return f;
    }

    @Override
    protected SystemSettings unMarshal(Map<String, Object> f) {
        OperatingPolicy.getInstance().update(integer(f, "cancelDelayLimit"), integer(f, "freeCancelDelayLimit"),
                integer(f, "warningBeaufortLimit"), integer(f, "holdDuration"), text(f, "agencyPriority"));
        return new SystemSettings(time(f, "currentTime"), time(f, "simulationEnd"),
                time(f, "agencyFetchedUntil"), time(f, "weatherFetchedUntil"));
    }
}
