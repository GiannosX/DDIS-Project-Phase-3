package gr.tuc.tuclines.persistence.dao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: ένα αρχείο για κάθε outbox. */
public class FsOutboxDao extends FsDao<FsOutboxDao.Pending> implements OutboxDAO {

    /** Ένα outbox: το όνομά του και τα μηνύματα που περιμένουν σε αυτό. */
    static final class Pending {
        private final String name;
        private final List<Map<String, Object>> messages;

        Pending(String name, List<Map<String, Object>> messages) {
            this.name = name;
            this.messages = new ArrayList<Map<String, Object>>(messages);
        }
    }

    public FsOutboxDao(FsFolder<Pending> folder) {
        super(folder);
    }

    @Override
    public List<Map<String, Object>> loadPending(String outbox) {
        Pending pending = load(outbox);
        return pending == null ? new ArrayList<Map<String, Object>>() : new ArrayList<Map<String, Object>>(pending.messages);
    }

    @Override
    public boolean storePending(String outbox, List<Map<String, Object>> messages) {
        return store(new Pending(outbox, messages));
    }

    @Override
    protected String entity() {
        return "Outbox";
    }

    @Override
    protected String keyOf(Pending pending) {
        return pending.name;
    }

    @Override
    protected Map<String, Object> marshal(Pending pending) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", pending.name);
        f.put("messages", pending.messages);
        return f;
    }

    @Override
    protected Pending unMarshal(Map<String, Object> f) {
        return new Pending(text(f, "code"), list(f, "messages"));
    }
}
