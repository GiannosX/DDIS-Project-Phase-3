package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemorySailingDao implements SailingDAO {

    /** In-memory αποθήκη δρομολογίων με κλειδί το αναγνωριστικό (id) του δρομολογίου. */
    private Map<String, Sailing> sailingStore;

    /** Δημιουργεί το DAO δρομολογίων πάνω στο καθορισμένο {@code Map}. */
    public InMemorySailingDao(Map<String, Sailing> sailingStore) {
        this.sailingStore = sailingStore;
    }

    // Μέθοδοι CRUD του interface SailingDAO

    @Override
    public List<Sailing> loadSailings() {
        List<Sailing> r = new LinkedList<Sailing>();
        for (Sailing sailing : sailingStore.values()) {
            r.add(sailing);
        }
        return r;
    }

    @Override
    public Sailing loadSailing(String sailingId) {
        return sailingStore.get(sailingId);
    }

    @Override
    public boolean storeSailing(Sailing sailing) {
        sailingStore.put(sailing.getId(), sailing);
        return true;
    }

    @Override
    public boolean deleteSailing(String sailingId) {
        if (sailingStore.containsKey(sailingId)) {
            sailingStore.remove(sailingId);
            System.out.println("Sailing " + sailingId + " deleted.");
            return true;
        } else {
            System.out.println("Could not find sailing " + sailingId + " to delete.");
            return false;
        }
    }
}
