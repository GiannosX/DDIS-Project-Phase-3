package gr.tuc.tuclines.integration.agency;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.integration.Outbox;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyResult;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SalesChannel;

/**
 * Υλοποίηση {@link AgencyService} πάνω στον mock server, μέσω {@link NetDataManager},
 * {@link AgencyJsonMapper} και {@link Outbox} (FR-AGN-01..05, NFR-05).
 */
public class MockAgencyService implements AgencyService {

    private static final int MAX_PARSE_RETRIES = 3;

    private final NetDataManager gateway;
    private final AgencyJsonMapper mapper;
    private final Outbox<AgencyResult> resultOutbox = new Outbox<>();
    private final Outbox<Map<String, Object>> salesEventOutbox = new Outbox<>();
    private final AtomicLong eventCounter = new AtomicLong(1);

    public MockAgencyService(NetDataManager gateway) {
        this(gateway, new AgencyJsonMapper());
    }

    public MockAgencyService(NetDataManager gateway, AgencyJsonMapper mapper) {
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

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

    @Override
    public void submitResults(List<AgencyResult> results) throws GatewayException {
        if (results != null && !results.isEmpty()) {
            resultOutbox.addAll(results);
        }
        flushResults();
    }

    @Override
    public void declareSale(Booking booking) throws GatewayException {
        Objects.requireNonNull(booking, "booking");
        if (booking.getSalesChannel() == SalesChannel.AGENCY) {
            return; // Only non-agency sales (WEB / TICKET_OFFICE) are declared (§3.4)
        }
        String eventId = "E-" + booking.getCode() + "-" + booking.getStatus().name()
                + "-" + eventCounter.getAndIncrement();
        LocalDateTime occurredAt = booking.getCreatedAt() != null ? booking.getCreatedAt() : LocalDateTime.now();
        Map<String, Object> event = mapper.buildSalesEvent(booking, eventId, occurredAt);
        salesEventOutbox.add(event);
        flushSalesEvents();
    }

    /** Overload allowing the caller to pass the exact simulation timestamp for the sales event. */
    public void declareSale(Booking booking, LocalDateTime occurredAt) throws GatewayException {
        Objects.requireNonNull(booking, "booking");
        if (booking.getSalesChannel() == SalesChannel.AGENCY) {
            return;
        }
        String eventId = "E-" + booking.getCode() + "-" + booking.getStatus().name()
                + "-" + eventCounter.getAndIncrement();
        LocalDateTime ts = occurredAt != null ? occurredAt : LocalDateTime.now();
        Map<String, Object> event = mapper.buildSalesEvent(booking, eventId, ts);
        salesEventOutbox.add(event);
        flushSalesEvents();
    }

    @Override
    public void flushOutbox() {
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

    private void flushResults() throws GatewayException {
        List<AgencyResult> batch = resultOutbox.pending();
        if (batch.isEmpty()) {
            return;
        }
        String payload = mapper.toResultsJson(batch);
        String reply = gateway.postResults(payload);
        try {
            Map<String, Object> parsed = mapper.parseReplyObject(reply);
            logPostReplyWarnings("postResults", parsed, "unknownRequestIds", "errors");
            resultOutbox.markSent(batch);
        } catch (IllegalArgumentException e) {
            throw new GatewayException("Invalid JSON reply from postResults: " + e.getMessage(), 200, true, e);
        }
    }

    private void flushSalesEvents() throws GatewayException {
        List<Map<String, Object>> batch = salesEventOutbox.pending();
        if (batch.isEmpty()) {
            return;
        }
        String payload = mapper.toSalesEventsJson(batch);
        String reply = gateway.postSalesEvents(payload);
        try {
            Map<String, Object> parsed = mapper.parseReplyObject(reply);
            logPostReplyWarnings("postSalesEvents", parsed, "unknownSailing", "duplicates");
            salesEventOutbox.markSent(batch);
        } catch (IllegalArgumentException e) {
            throw new GatewayException("Invalid JSON reply from postSalesEvents: " + e.getMessage(), 200, true, e);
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

    public int pendingResultsCount() {
        return resultOutbox.size();
    }

    public int pendingSalesEventsCount() {
        return salesEventOutbox.size();
    }
}
