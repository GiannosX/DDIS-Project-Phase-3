package gr.tuc.tuclines.integration.agency;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.integration.Outbox;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyResult;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.OutboxDAO;

/**
 * Υλοποίηση {@link AgencyService} πάνω στον mock server, μέσω {@link NetDataManager},
 * {@link AgencyJsonMapper} και {@link Outbox} (FR-AGN-01..05, NFR-05).
 * <p>
 * Αποτελέσματα και δηλώσεις πωλήσεων καταγράφονται πρώτα τοπικά, «προς αποστολή», και
 * αποθηκεύονται με τα υπόλοιπα δεδομένα ({@link OutboxDAO}): ό,τι δεν στάλθηκε ξαναστέλνεται
 * στο επόμενο βήμα, ή την επόμενη φορά που θα ανοίξει η εφαρμογή, με την αρχική σειρά.
 */
public class MockAgencyService implements AgencyService {

    private static final int MAX_PARSE_RETRIES = 3;
    private static final String RESULTS = "results";
    private static final String SALES_EVENTS = "sales-events";

    private final NetDataManager gateway;
    private final AgencyJsonMapper mapper;
    private final OutboxDAO store;
    private final Outbox<Map<String, Object>> resultOutbox = new Outbox<>();
    private final Outbox<Map<String, Object>> salesEventOutbox = new Outbox<>();
    private final AtomicLong eventCounter = new AtomicLong(1);
    /** One sending at a time: the simulation's or the background one. */
    private final Object sendLock = new Object();
    /** The sales events are sent in the background, so that the screen that sold does not wait. */
    private final ExecutorService background = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "agency-sales-events");
        thread.setDaemon(true);
        return thread;
    });

    /** Δημιουργεί την υπηρεσία με προεπιλεγμένο {@link AgencyJsonMapper}. */
    public MockAgencyService(NetDataManager gateway) {
        this(gateway, new AgencyJsonMapper());
    }

    /** Δημιουργεί την υπηρεσία με συγκεκριμένο gateway και mapper. */
    public MockAgencyService(NetDataManager gateway, AgencyJsonMapper mapper) {
        this(gateway, mapper, DAOFactory.getDAOFactory().getOutboxDAO());
    }

    public MockAgencyService(NetDataManager gateway, AgencyJsonMapper mapper, OutboxDAO store) {
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.store = Objects.requireNonNull(store, "store");
        resultOutbox.addAll(store.loadPending(RESULTS));
        salesEventOutbox.addAll(store.loadPending(SALES_EVENTS));
        if (!resultOutbox.isEmpty() || !salesEventOutbox.isEmpty()) {
            System.out.println("[MockAgencyService] Pending from the last time: " + resultOutbox.size()
                    + " results, " + salesEventOutbox.size() + " sales events");
        }
    }

    /** Ανακτά αιτήματα πρακτορείων για το διάστημα (from, to] με retry σε άκυρο JSON. */
    @Override
    public List<AgencyRequest> fetchRequests(LocalDateTime from, LocalDateTime to) throws GatewayException {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        String fromIso = from.format(AgencyJsonMapper.ISO_FORMAT);
        String toIso = to.format(AgencyJsonMapper.ISO_FORMAT);

        IllegalArgumentException lastParseError = null;
        for (int attempt = 1; attempt <= MAX_PARSE_RETRIES; attempt++) {
            String body = gateway.getAgencyRequests(fromIso, toIso);
            try {
                return mapper.parseRequests(body);
            } catch (IllegalArgumentException e) {
                lastParseError = e;
                System.err.println("[MockAgencyService] Invalid JSON from getAgencyRequests (attempt "
                        + attempt + "/" + MAX_PARSE_RETRIES + "): " + e.getMessage());
            }
        }
        throw new GatewayException("Invalid Agency Service response after retries: " + lastParseError.getMessage(),
                200, true, lastParseError);
    }

    /** Προσθέτει τα αποτελέσματα στο Outbox και επιχειρεί άμεση αποστολή. */
    @Override
    public void submitResults(List<AgencyResult> results) throws GatewayException {
        queueResults(results);
        synchronized (sendLock) {
            flushResults();
        }
    }

    /** Δηλώνει πώληση ή ακύρωση εκτός πρακτορείων μέσω του Outbox. */
    @Override
    public void queueResults(List<AgencyResult> results) {
        if (results == null || results.isEmpty()) {
            return;
        }
        for (AgencyResult result : results) {
            Map<String, Object> message = mapper.toResultMap(result);
            if (message != null) {
                resultOutbox.add(message);
            }
        }
        keep(RESULTS, resultOutbox);
    }

    @Override
    public void declareSale(Booking booking, LocalDateTime occurredAt) {
        Objects.requireNonNull(booking, "booking");
        Objects.requireNonNull(occurredAt, "occurredAt");
        if (booking.getSalesChannel() == SalesChannel.AGENCY) {
            return; // Δηλώνονται μόνο πωλήσεις εκτός πρακτορείων (WEB / TICKET_OFFICE) (§3.4)
        }
        String eventId = "E-" + booking.getCode() + "-" + booking.getStatus().name()
                + "-" + eventCounter.getAndIncrement();
        salesEventOutbox.add(mapper.buildSalesEvent(booking, eventId, occurredAt));
        keep(SALES_EVENTS, salesEventOutbox);
        background.execute(this::flushSalesEventsQuietly);
    }

    /** Επιχειρεί αποστολή όλων των εκκρεμών αποτελεσμάτων και sales events από τα Outbox. */
    @Override
    public void flushOutbox() {
        synchronized (sendLock) {
            try {
                flushResults();
            } catch (GatewayException e) {
                System.err.println("[MockAgencyService] Pending results kept in Outbox ("
                        + resultOutbox.size() + "): " + e.getMessage());
            }
            try {
                flushSalesEvents();
            } catch (GatewayException e) {
                System.err.println("[MockAgencyService] Pending sales events kept in Outbox ("
                        + salesEventOutbox.size() + "): " + e.getMessage());
            }
        }
    }

    private void flushSalesEventsQuietly() {
        synchronized (sendLock) {
            try {
                flushSalesEvents();
            } catch (GatewayException e) {
                System.err.println("[MockAgencyService] Sales events kept for the next step ("
                        + salesEventOutbox.size() + "): " + e.getMessage());
            }
        }
    }

    /** Αποστέλλει τα εκκρεμή αποτελέσματα στον mock server και τα αφαιρεί από το Outbox. */
    private void flushResults() throws GatewayException {
        List<Map<String, Object>> batch = resultOutbox.pending();
        if (batch.isEmpty()) {
            return;
        }
        String reply;
        try {
            reply = gateway.postResults(mapper.resultsPayload(batch));
        } catch (GatewayException e) {
            if (refused(e)) {
                drop(RESULTS, resultOutbox, batch, e);
                return;
            }
            throw e;
        }
        try {
            Map<String, Object> parsed = mapper.parseReplyObject(reply);
            logPostReplyWarnings("postResults", parsed, "unknownRequestIds", "errors");
        } catch (IllegalArgumentException e) {
            throw new GatewayException("Invalid JSON reply from postResults: " + e.getMessage(), 200, true, e);
        }
        resultOutbox.markSent(batch);
        keep(RESULTS, resultOutbox);
    }

    /** Αποστέλλει τα εκκρεμή sales events στον mock server και τα αφαιρεί από το Outbox. */
    private void flushSalesEvents() throws GatewayException {
        List<Map<String, Object>> batch = salesEventOutbox.pending();
        if (batch.isEmpty()) {
            return;
        }
        String reply;
        try {
            reply = gateway.postSalesEvents(mapper.toSalesEventsJson(batch));
        } catch (GatewayException e) {
            if (refused(e)) {
                drop(SALES_EVENTS, salesEventOutbox, batch, e);
                return;
            }
            throw e;
        }
        try {
            Map<String, Object> parsed = mapper.parseReplyObject(reply);
            logPostReplyWarnings("postSalesEvents", parsed, "unknownSailing", "duplicates");
        } catch (IllegalArgumentException e) {
            throw new GatewayException("Invalid JSON reply from postSalesEvents: " + e.getMessage(), 200, true, e);
        }
        salesEventOutbox.markSent(batch);
        keep(SALES_EVENTS, salesEventOutbox);
    }

    /**
     * 400 or 422: the server says that what we sent is not valid. Sending it again cannot help,
     * and it would hold back everything queued after it (guide §5).
     */
    private static boolean refused(GatewayException e) {
        return !e.isTransient() && (e.getStatus() == 400 || e.getStatus() == 422);
    }

    private void drop(String outbox, Outbox<Map<String, Object>> pending, List<Map<String, Object>> batch,
                      GatewayException e) {
        System.err.println("[MockAgencyService] " + outbox + " refused by the server (" + e.getStatus()
                + "), not sent again: " + e.getBody());
        pending.markSent(batch);
        keep(outbox, pending);
    }

    /** Stores what waits now. Under the outbox's own lock, so a later state is never overwritten by an older one. */
    private void keep(String outbox, Outbox<Map<String, Object>> pending) {
        synchronized (pending) {
            store.storePending(outbox, pending.pending());
        }
    }

    private static void logPostReplyWarnings(String endpoint, Map<String, Object> reply, String... warnKeys) {
        for (String key : warnKeys) {
            Object val = reply.get(key);
            if (val instanceof List<?> && !((List<?>) val).isEmpty()) {
                System.err.println("[MockAgencyService] " + endpoint + " reported " + key + ": " + val);
            }
        }
    }

    // ---- Μετρητές εκκρεμοτήτων Outbox ----

    public int pendingResultsCount() {
        return resultOutbox.size();
    }

    public int pendingSalesEventsCount() {
        return salesEventOutbox.size();
    }
}
