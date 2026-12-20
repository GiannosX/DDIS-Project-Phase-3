package gr.tuc.tuclines.persistence.dao;

import gr.tuc.tuclines.model.policy.SystemSettings;

/**
 * [Lab 7 — DAO] DAO interface for the settings of the system: counterpart of
 * {@code lab.af.dao.dao.RecipeDAO}. There is only one record, so there is no key.
 */
public interface SettingsDAO {

    /** The stored settings, or null. It also gives the stored limits to the OperatingPolicy. */
    SystemSettings loadSettings();

    /** Stores the settings together with the limits of the OperatingPolicy. */
    boolean storeSettings(SystemSettings settings);
}
