package gr.tuc.tuclines.persistence.dao;

import java.util.Map;

import gr.tuc.tuclines.model.policy.SystemSettings;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Τα όρια λειτουργίας δεν χρειάζονται αποθήκευση εδώ: το {@code OperatingPolicy} είναι Singleton και παραμένει ήδη στη μνήμη.
 */
public class InMemorySettingsDao implements SettingsDAO {

    /** Σταθερό κλειδί αποθήκευσης για τις ρυθμίσεις συστήματος. */
    private static final String KEY = "settings";

    /** In-memory αποθήκη ρυθμίσεων συστήματος. */
    private Map<String, SystemSettings> settingsStore;

    /** Δημιουργεί το DAO ρυθμίσεων πάνω στο καθορισμένο {@code Map}. */
    public InMemorySettingsDao(Map<String, SystemSettings> settingsStore) {
        this.settingsStore = settingsStore;
    }

    // Μέθοδοι φόρτωσης και αποθήκευσης του SettingsDAO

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
