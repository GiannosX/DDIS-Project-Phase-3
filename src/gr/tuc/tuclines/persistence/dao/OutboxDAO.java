package gr.tuc.tuclines.persistence.dao;

import java.util.List;
import java.util.Map;

/**
 * [Lab 7 — DAO] DAO interface for what has not been sent to the Agency Service yet: results of
 * agency requests and sales events. They are kept with the other data, so that after a restart
 * they are sent too and nothing is lost (NFR-05).
 */
public interface OutboxDAO {

    /** The messages waiting in one outbox (e.g. "results"), in the order they were queued. */
    List<Map<String, Object>> loadPending(String outbox);

    /** Stores what waits now in one outbox. An empty list means that everything was sent. */
    boolean storePending(String outbox, List<Map<String, Object>> messages);
}
