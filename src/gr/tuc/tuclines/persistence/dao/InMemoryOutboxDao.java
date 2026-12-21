package gr.tuc.tuclines.persistence.dao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}. */
public class InMemoryOutboxDao implements OutboxDAO {

    private Map<String, List<Map<String, Object>>> outboxStore;

    public InMemoryOutboxDao(Map<String, List<Map<String, Object>>> outboxStore) {
        this.outboxStore = outboxStore;
    }

    @Override
    public List<Map<String, Object>> loadPending(String outbox) {
        synchronized (outboxStore) {
            List<Map<String, Object>> pending = outboxStore.get(outbox);
            return pending == null ? new ArrayList<Map<String, Object>>() : new ArrayList<Map<String, Object>>(pending);
        }
    }

    @Override
    public boolean storePending(String outbox, List<Map<String, Object>> messages) {
        synchronized (outboxStore) {
            outboxStore.put(outbox, new ArrayList<Map<String, Object>>(messages));
            return true;
        }
    }
}
