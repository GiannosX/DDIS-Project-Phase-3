package gr.tuc.tuclines.integration;

import java.util.function.Predicate;

import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.plh302.mock.MockServerException;

/**
 * Το ΜΟΝΑΔΙΚΟ σημείο του συστήματος που βλέπει τον MockServerClient.
 * Κάθε κλήση περνά από retry: ξαναδοκιμάζει μόνο σε transient σφάλματα
 * (timeout, 5xx, 408, 429) και σε άκυρο σώμα απάντησης.
 * Οι adapters (καιρός, πρακτορεία, legacy) χτίζονται πάνω σε αυτή την κλάση.
 */
public class NetDataManager {

    /** Αποτυχία μετά από όλες τις προσπάθειες, ή μη επαναλήψιμο σφάλμα (4xx). */
    public static class GatewayException extends Exception {
        private static final long serialVersionUID = 1L;
        private final int status;
        private final boolean isTransient;

        /** Δημιουργεί εξαίρεση gateway με μήνυμα, HTTP status, ένδειξη transient και αιτία. */
        public GatewayException(String message, int status, boolean isTransient, Throwable cause) {
            super(message, cause);
            this.status = status;
            this.isTransient = isTransient;
        }

        public int getStatus() { return status; }

        /** true: δοκιμάστε ξανά σε επόμενο βήμα. false: λάθος στο δικό μας αίτημα. */
        public boolean isTransient() { return isTransient; }

        /** Το σώμα της απάντησης του server, π.χ. {"detail": "..."} σε 422, ή null. */
        public String getBody() {
            return getCause() instanceof MockServerException ? ((MockServerException) getCause()).getBody() : null;
        }
    }

    @FunctionalInterface
    private interface Call {
        String run() throws MockServerException;
    }

    private static final Predicate<String> JSON_BODY =
            body -> body != null && body.trim().startsWith("{") && body.trim().endsWith("}");
    private static final Predicate<String> JSON_ARRAY =
            body -> body != null && body.trim().startsWith("[") && body.trim().endsWith("]");
    private static final Predicate<String> XML_BODY =
            body -> body != null && body.trim().startsWith("<") && body.trim().endsWith(">");
    private static final Predicate<String> ANY_BODY = body -> body != null;

    private final MockServerClient client;
    private final int maxAttempts;

    /** Δημιουργεί το gateway με το API key της ομάδας, το timeout και το μέγιστο πλήθος προσπαθειών. */
    public NetDataManager(String apiKey, int timeoutSeconds, int maxAttempts) {
        this(null, apiKey, timeoutSeconds, maxAttempts);
    }

    /** @param baseUrl η διεύθυνση του server· κενή ή null: ο κοινός server του μαθήματος */
    public NetDataManager(String baseUrl, String apiKey, int timeoutSeconds, int maxAttempts) {
        String url = baseUrl == null || baseUrl.isBlank() ? MockServerClient.DEFAULT_URL : baseUrl.trim();
        this.client = new MockServerClient(url, apiKey, timeoutSeconds);
        this.maxAttempts = Math.max(1, maxAttempts);
    }

    // ---- Ρυθμίσεις ομάδας ----
    public String getTeam() throws GatewayException { return call(client::getTeam, JSON_BODY); }
    /** Λίστα JSON ([...]), όχι αντικείμενο. */
    public String getScenarios() throws GatewayException { return call(client::getScenarios, JSON_ARRAY); }
    public String setSession(String scenario, String anchor) throws GatewayException {
        return call(() -> client.setSession(scenario, anchor), JSON_BODY);
    }
    public String resetRun() throws GatewayException { return call(client::resetRun, JSON_BODY); }

    // ---- Παλιό πρόγραμμα ----
    public String listLegacyExports() throws GatewayException { return call(client::listLegacyExports, JSON_BODY); }
    public String getLegacyExport(String fileName) throws GatewayException {
        return call(() -> client.getLegacyExport(fileName), body -> body != null && body.contains("#EOF"));
    }

    // ---- Agency Service ----
    public String getTimetable(String startDate, String endDate) throws GatewayException {
        return call(() -> client.getTimetable(startDate, endDate), JSON_BODY);
    }
    public String getAgencyRequests(String fromIso, String toIso) throws GatewayException {
        return call(() -> client.getAgencyRequests(fromIso, toIso), JSON_BODY);
    }
    public String postResults(String resultsJson) throws GatewayException {
        return call(() -> client.postResults(resultsJson), JSON_BODY);
    }
    public String getResults() throws GatewayException {
        return call(client::getResults, JSON_BODY);
    }
    public String postSalesEvents(String eventsJson) throws GatewayException {
        return call(() -> client.postSalesEvents(eventsJson), JSON_BODY);
    }
    public String getSalesEvents() throws GatewayException {
        return call(client::getSalesEvents, JSON_BODY);
    }

    // ---- Weather Service ----
    public String getMeteoBulletins(String fromIso, String toIso) throws GatewayException {
        return call(() -> client.getMeteoBulletins(fromIso, toIso), JSON_BODY);
    }
    public String getHnmsDeltia(String apo, String eos) throws GatewayException {
        return call(() -> client.getHnmsDeltia(apo, eos), XML_BODY);
    }

    /**
     * Γρήγορος έλεγχος σχήματος μόνο (κομμένο σώμα). Ο πλήρης έλεγχος δομής
     * γίνεται στον parser του adapter, που πρέπει επίσης να πετά εξαίρεση
     * ώστε το διάστημα (last, t] να ΜΗΝ προχωρήσει.
     */
    private String call(Call call, Predicate<String> looksValid) throws GatewayException {
        GatewayException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String body = call.run();
                if (looksValid.test(body)) {
                    return body;
                }
                last = new GatewayException("Άκυρη ή κομμένη απάντηση", 200, true, null);
            } catch (MockServerException e) {
                last = new GatewayException(e.getMessage(), e.getStatus(), e.isTransient(), e);
                if (!e.isTransient()) {
                    throw last; // 4xx: δεν έχει νόημα να ξαναδοκιμάσουμε
                }
            }
        }
        throw last;
    }
}
