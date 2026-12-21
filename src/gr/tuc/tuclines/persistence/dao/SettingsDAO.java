package gr.tuc.tuclines.persistence.dao;

import gr.tuc.tuclines.model.policy.SystemSettings;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για τις ρυθμίσεις του συστήματος: αντίστοιχη της
 * {@code lab.af.dao.dao.RecipeDAO}. Υπάρχει μόνο μία εγγραφή, επομένως δεν υπάρχει κλειδί.
 */
public interface SettingsDAO {

    /** Επιστρέφει τις αποθηκευμένες ρυθμίσεις, ή null. Επαναφέρει επίσης τα αποθηκευμένα όρια στην OperatingPolicy. */
    SystemSettings loadSettings();

    /** Αποθηκεύει τις ρυθμίσεις μαζί με τα όρια της OperatingPolicy. */
    boolean storeSettings(SystemSettings settings);
}
