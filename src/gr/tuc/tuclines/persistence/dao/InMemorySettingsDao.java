package gr.tuc.tuclines.persistence.dao;

import java.util.Map;

import gr.tuc.tuclines.model.policy.SystemSettings;

/**
 * [Lab 7 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * The limits need nothing here: the OperatingPolicy is a Singleton and already stays in memory.
 */
public class InMemorySettingsDao implements SettingsDAO {

    private static final String KEY = "settings";

    private Map<String, SystemSettings> settingsStore;

    public InMemorySettingsDao(Map<String, SystemSettings> settingsStore) {
        this.settingsStore = settingsStore;
    }

    @Override
    public SystemSettings loadSettings() {
        return settingsStore.get(KEY);
    }

    @Override
    public boolean storeSettings(SystemSettings settings) {
        settingsStore.put(KEY, settings);
        return true;
    }
}
