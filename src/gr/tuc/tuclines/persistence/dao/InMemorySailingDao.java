package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemorySailingDao implements SailingDAO {

    private Map<String, Sailing> sailingStore;

    public InMemorySailingDao(Map<String, Sailing> sailingStore) {
        this.sailingStore = sailingStore;
    }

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
