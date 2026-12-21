package gr.tuc.tuclines.integration;

import java.util.function.Predicate;

import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.plh302.mock.MockServerException;

/**
 * Το ΜΟΝΑΔΙΚΟ σημείο του συστήματος που βλέπει τον MockServerClient.
 * Κάθε κλήση περνά από retry: ξαναδοκιμάζει μόνο σε transient σφάλματα
 * (timeout, 5xx, 408, 429) και σε άκυρο σώμα απάντησης.
 * <p>
 * Ο έλεγχος του σώματος γίνεται μέσα στην ίδια επανάληψη: ο adapter δίνει τον {@link Reader} του,
 * που πετά εξαίρεση όταν το σώμα δεν διαβάζεται (κομμένο ή άκυρο), και η κλήση ξαναγίνεται εδώ.
 * Έτσι υπάρχει ένα μόνο όριο προσπαθειών (retry.maxAttempts) και οι adapters δεν ξαναδοκιμάζουν.
 * <p>
 * Στις χρεώσεις και στις επιστροφές χρημάτων κάθε επανάληψη στέλνει το ίδιο Idempotency-Key
 * (PelagosPay) ή τον ίδιο monadikos_kodikos (ErmisGate), άρα δεν χρεώνει δεύτερη φορά (οδηγός §5.1).
 * Οι adapters (καιρός, πρακτορεία, πληρωμές, legacy) χτίζονται πάνω σε αυτή την κλάση.
 */
public class NetDataManager {

    /**
     * Διαβάζει και ελέγχει το σώμα μιας απάντησης. Για άκυρο ή κομμένο σώμα πετά RuntimeException
     * (π.χ. IllegalArgumentException), ώστε η κλήση να ξαναγίνει.
     */
    @FunctionalInterface
    public interface Reader<T> {
        T read(String body);
    }

    @FunctionalInterface
    private interface Call {
        String run() throws MockServerException;
    }

    private static final Reader<String> JSON_BODY = shape(
            body -> body.trim().startsWith("{") && body.trim().endsWith("}"));
    private static final Reader<String> JSON_ARRAY = shape(
            body -> body.trim().startsWith("[") && body.trim().endsWith("]"));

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
    public String getTeam() throws GatewayException { return call("getTeam", client::getTeam, JSON_BODY); }
    /** Λίστα JSON ([...]), όχι αντικείμενο. */
    public String getScenarios() throws GatewayException { return call("getScenarios", client::getScenarios, JSON_ARRAY); }
    public String setSession(String scenario, String anchor) throws GatewayException {
        return call("setSession", () -> client.setSession(scenario, anchor), JSON_BODY);
    }
    public String resetRun() throws GatewayException { return call("resetRun", client::resetRun, JSON_BODY); }

    // ---- Παλιό πρόγραμμα ----
    public String listLegacyExports() throws GatewayException {
        return call("listLegacyExports", client::listLegacyExports, JSON_BODY);
    }
    public String getLegacyExport(String fileName) throws GatewayException {
        return call("getLegacyExport " + fileName, () -> client.getLegacyExport(fileName),
                shape(body -> body.contains("#EOF")));
    }

    // ---- Agency Service ----
    public String getTimetable(String startDate, String endDate) throws GatewayException {
        return call("getTimetable", () -> client.getTimetable(startDate, endDate), JSON_BODY);
    }
    /** Τα αιτήματα του (from, to], διαβασμένα από τον reader του adapter μέσα στην επανάληψη. */
    public <T> T getAgencyRequests(String fromIso, String toIso, Reader<T> reader) throws GatewayException {
        return call("getAgencyRequests", () -> client.getAgencyRequests(fromIso, toIso), reader);
    }
    public String postResults(String resultsJson) throws GatewayException {
        return call("postResults", () -> client.postResults(resultsJson), JSON_BODY);
    }
    public String getResults() throws GatewayException {
        return call("getResults", client::getResults, JSON_BODY);
    }
    public String postSalesEvents(String eventsJson) throws GatewayException {
        return call("postSalesEvents", () -> client.postSalesEvents(eventsJson), JSON_BODY);
    }
    public String getSalesEvents() throws GatewayException {
        return call("getSalesEvents", client::getSalesEvents, JSON_BODY);
    }

    // ---- Weather Service ----
    public <T> T getMeteoBulletins(String fromIso, String toIso, Reader<T> reader) throws GatewayException {
        return call("getMeteoBulletins", () -> client.getMeteoBulletins(fromIso, toIso), reader);
    }
    public <T> T getHnmsDeltia(String apo, String eos, Reader<T> reader) throws GatewayException {
        return call("getHnmsDeltia", () -> client.getHnmsDeltia(apo, eos), reader);
    }

    // ---- Πάροχος πληρωμών PelagosPay (JSON, ποσά σε λεπτά) ----

    /** Χρέωση. Η επανάληψη στέλνει το ίδιο Idempotency-Key: ο πάροχος επιστρέφει την αρχική απάντηση. */
    public <T> T pelagosCreateCharge(String chargeJson, String idempotencyKey, Reader<T> reader) throws GatewayException {
        return call("pelagosCreateCharge", () -> client.pelagosCreateCharge(chargeJson, idempotencyKey), reader);
    }
    public <T> T pelagosGetCharge(String chargeId, Reader<T> reader) throws GatewayException {
        return call("pelagosGetCharge", () -> client.pelagosGetCharge(chargeId), reader);
    }
    /** Οι χρεώσεις με αυτή την αναφορά: όταν δεν ξέρουμε αν η χρέωση έγινε (timeout, κομμένη απάντηση). */
    public <T> T pelagosFindCharges(String reference, Reader<T> reader) throws GatewayException {
        return call("pelagosFindCharges", () -> client.pelagosFindCharges(reference), reader);
    }
    public <T> T pelagosCreateRefund(String refundJson, String idempotencyKey, Reader<T> reader) throws GatewayException {
        return call("pelagosCreateRefund", () -> client.pelagosCreateRefund(refundJson, idempotencyKey), reader);
    }

    // ---- Πάροχος πληρωμών ErmisGate (XML, κάρτες και IRIS) ----

    /** Νέα πληρωμή. Η επανάληψη με τον ίδιο monadikos_kodikos επιστρέφει την ίδια συναλλαγή. */
    public <T> T ermisCreatePayment(String pliromiXml, Reader<T> reader) throws GatewayException {
        return call("ermisCreatePayment", () -> client.ermisCreatePayment(pliromiXml), reader);
    }
    /**
     * Ένας έλεγχος κατάστασης (polling), με ΜΙΑ προσπάθεια: για IRIS κάθε κλήση μετρά ως έλεγχος,
     * και μια αποτυχία ή κομμένη απάντηση σημαίνει «άγνωστη κατάσταση, ξανά στον επόμενο έλεγχο» (§5.4).
     */
    public <T> T ermisCheckPayment(String kodikos, Reader<T> reader) throws GatewayException {
        return call("ermisGetPayment", () -> client.ermisGetPayment(kodikos), reader, 1);
    }
    public <T> T ermisFindPayment(String monadikosKodikos, Reader<T> reader) throws GatewayException {
        return call("ermisFindPayment", () -> client.ermisFindPayment(monadikosKodikos), reader);
    }
    public <T> T ermisRefund(String kodikos, String epistrofiXml, Reader<T> reader) throws GatewayException {
        return call("ermisRefund", () -> client.ermisRefund(kodikos, epistrofiXml), reader);
    }

    // ---- Επαναλήψεις ----

    private <T> T call(String what, Call call, Reader<T> reader) throws GatewayException {
        return call(what, call, reader, maxAttempts);
    }

    /**
     * Καλεί τον server έως {@code attempts} φορές. Μια απάντηση επιστρέφεται μόνο αν τη διάβασε ο reader:
     * ένα κομμένο σώμα δεν επεξεργάζεται ποτέ μερικώς, και το διάστημα (last, t] ΔΕΝ προχωρά.
     */
    private <T> T call(String what, Call call, Reader<T> reader, int attempts) throws GatewayException {
        GatewayException last = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            String body;
            try {
                body = call.run();
            } catch (MockServerException e) {
                last = new GatewayException(e.getMessage(), e.getStatus(), e.isTransient(), e.getBody(), e);
                if (!e.isTransient()) {
                    throw last; // 4xx: δεν έχει νόημα να ξαναδοκιμάσουμε
                }
                log(what, attempt, attempts, e.getMessage());
                continue;
            }
            try {
                if (body == null) {
                    throw new IllegalArgumentException("Κενή απάντηση");
                }
                return reader.read(body);
            } catch (RuntimeException e) {
                last = new GatewayException(what + ": άκυρη ή κομμένη απάντηση (" + e.getMessage() + ")",
                        200, true, body, e);
                log(what, attempt, attempts, "άκυρη απάντηση: " + e.getMessage());
            }
        }
        throw last;
    }

    private static void log(String what, int attempt, int attempts, String message) {
        System.err.println("[NetDataManager] " + what + " " + attempt + "/" + attempts + ": " + message);
    }

    /** Γρήγορος έλεγχος σχήματος, για απαντήσεις που τις διαβάζει αργότερα ο καλών. */
    private static Reader<String> shape(Predicate<String> looksValid) {
        return body -> {
            if (!looksValid.test(body)) {
                throw new IllegalArgumentException("Κομμένο σώμα");
            }
            return body;
        };
    }
}
