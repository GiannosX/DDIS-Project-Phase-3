package gr.tuc.tuclines.integration.agency;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.AccommodationItem;
import gr.tuc.tuclines.model.agency.AgencyRequest.IssueVehicleItem;
import gr.tuc.tuclines.model.agency.AgencyRequest.PassengerItem;
import gr.tuc.tuclines.model.agency.AgencyRequest.VehicleItem;
import gr.tuc.tuclines.model.agency.AgencyResult;
import gr.tuc.tuclines.model.agency.AgencyResult.SeatAssignment;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;

/**
 * Μετατροπή JSON ⇄ AgencyRequest / AgencyResult / SalesEvent (οδηγός §3.2–§3.4).
 * Περιλαμβάνει ελαφρύ pure-Java JSON parser/writer ώστε μόνο το NetDataManager
 * να εισάγει το πακέτο {@code gr.tuc.plh302.mock}.
 */
public class AgencyJsonMapper {

    public static final DateTimeFormatter ISO_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /**
     * Αναλύει το σώμα του {@code GET /agency-service/requests}.
     * Πετά {@link IllegalArgumentException} αν το JSON είναι κομμένο/άκυρο ή λείπει το {@code requests},
     * ώστε το διάστημα (from, to] να ΜΗΝ προχωρήσει (οδηγός §5.2, §7).
     */
    public List<AgencyRequest> parseRequests(String json) {
        Map<String, Object> root = parseObject(json);
        Object rawRequests = root.get("requests");
        if (!(rawRequests instanceof List<?>)) {
            throw new IllegalArgumentException("Missing or invalid 'requests' array in Agency Service response");
        }

        List<AgencyRequest> result = new ArrayList<>();
        for (Object item : (List<?>) rawRequests) {
            if (!(item instanceof Map<?, ?>)) {
                System.err.println("[AgencyJsonMapper] Skipping non-object entry in 'requests'");
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) item;
            AgencyRequest parsed = parseSingleRequest(map);
            if (parsed != null) {
                result.add(parsed);
            }
        }
        return result;
    }

    /** Αναλύει ένα μεμονωμένο αίτημα πρακτορείου από JSON map. */
    private AgencyRequest parseSingleRequest(Map<String, Object> map) {
        String requestId = asString(map.get("requestId"));
        if (requestId == null || requestId.isBlank()) {
            // Οδηγός §3.3: αιτήματα χωρίς requestId καταγράφονται μόνο στο log και δεν υποβάλλονται
            System.err.println("[AgencyJsonMapper] Ignoring malformed request without requestId: " + map);
            return null;
        }

        String agencyCode = asString(map.get("agencyCode"));
        String agencyRef = asString(map.get("agencyRef"));
        String rawType = asString(map.get("type"));
        String rawCreatedAt = asString(map.get("createdAt"));

        LocalDateTime createdAt = null;
        if (rawCreatedAt != null && !rawCreatedAt.isBlank()) {
            try {
                createdAt = LocalDateTime.parse(rawCreatedAt);
            } catch (DateTimeParseException e) {
                return AgencyRequest.malformed(requestId, agencyCode, null,
                        "Invalid createdAt timestamp: " + rawCreatedAt);
            }
        }

        AgencyRequest.Type type;
        if (rawType == null || rawType.isBlank()) {
            return AgencyRequest.malformed(requestId, agencyCode, createdAt, "Missing request type");
        }
        try {
            type = AgencyRequest.Type.valueOf(rawType.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return AgencyRequest.malformed(requestId, agencyCode, createdAt, "Unknown request type: " + rawType);
        }

        AgencyRequest req = new AgencyRequest(requestId, type, agencyCode, agencyRef, createdAt);
        try {
            switch (type) {
                case RESERVE:
                    parseReserveFields(map, req);
                    break;
                case ISSUE:
                    parseIssueFields(map, req);
                    break;
                case CANCEL:
                    parseCancelFields(map, req);
                    break;
                case SETTLEMENT:
                    parseSettlementFields(map, req);
                    break;
            }
        } catch (Exception e) {
            req.setParseError("Malformed " + type + " request: " + e.getMessage());
        }
        return req;
    }

    /** Αναλύει τα πεδία αιτήματος κράτησης (RESERVE). */
    @SuppressWarnings("unchecked")
    private void parseReserveFields(Map<String, Object> map, AgencyRequest req) {
        Object sailingObj = map.get("sailing");
        if (sailingObj instanceof Map<?, ?>) {
            Map<String, Object> s = (Map<String, Object>) sailingObj;
            req.setSailingId(asString(s.get("sailingId")));
            req.setRouteCode(asString(s.get("route")));
            req.setFromPort(asString(s.get("fromPort")));
            req.setToPort(asString(s.get("toPort")));
            req.setShipCode(asString(s.get("shipCode")));
            String dep = asString(s.get("departure"));
            if (dep != null && !dep.isBlank()) {
                req.setDeparture(LocalDateTime.parse(dep));
            }
        } else if (map.get("sailingId") != null) {
            req.setSailingId(asString(map.get("sailingId")));
        }

        Object accObj = map.get("accommodations");
        if (accObj instanceof List<?>) {
            List<AccommodationItem> list = new ArrayList<>();
            for (Object o : (List<?>) accObj) {
                if (!(o instanceof Map<?, ?>)) {
                    throw new IllegalArgumentException("Invalid accommodation entry");
                }
                Map<String, Object> a = (Map<String, Object>) o;
                String rawCat = asString(a.get("category"));
                SeatCategory cat = parseSeatCategory(rawCat);
                Integer qty = asInt(a.get("quantity"));
                if (qty == null) {
                    throw new IllegalArgumentException("Missing accommodation quantity");
                }
                Integer occ = asInt(a.get("occupantsPerCabin"));
                list.add(new AccommodationItem(cat, rawCat, qty, occ));
            }
            req.setAccommodations(list);
        }

        Object vehObj = map.get("vehicles");
        if (vehObj instanceof List<?>) {
            List<VehicleItem> list = new ArrayList<>();
            for (Object o : (List<?>) vehObj) {
                if (!(o instanceof Map<?, ?>)) {
                    throw new IllegalArgumentException("Invalid vehicle entry");
                }
                Map<String, Object> v = (Map<String, Object>) o;
                String rawCat = asString(v.get("category"));
                VehicleType vType = parseVehicleType(rawCat);
                Integer qty = asInt(v.get("quantity"));
                if (qty == null) {
                    throw new IllegalArgumentException("Missing vehicle quantity");
                }
                list.add(new VehicleItem(vType, rawCat, qty));
            }
            req.setVehicles(list);
        }

        Integer infants = asInt(map.get("infantsWithoutSeat"));
        if (infants != null) {
            req.setInfantsWithoutSeat(infants);
        }
    }

    /** Αναλύει τα πεδία αιτήματος έκδοσης εισιτηρίου (ISSUE). */
    @SuppressWarnings("unchecked")
    private void parseIssueFields(Map<String, Object> map, AgencyRequest req) {
        Object paxObj = map.get("passengers");
        if (paxObj instanceof List<?>) {
            List<PassengerItem> list = new ArrayList<>();
            int fallbackIndex = 0;
            for (Object o : (List<?>) paxObj) {
                if (!(o instanceof Map<?, ?>)) {
                    throw new IllegalArgumentException("Invalid passenger entry");
                }
                Map<String, Object> p = (Map<String, Object>) o;
                Integer idx = asInt(p.get("index"));
                int index = idx != null ? idx : fallbackIndex;
                fallbackIndex++;
                String firstName = asString(p.get("firstName"));
                String lastName = asString(p.get("lastName"));
                String sex = asString(p.get("sex"));
                String birthDate = asString(p.get("birthDate"));
                String nationality = asString(p.get("nationality"));
                String idDoc = asString(p.get("idDocument"));
                String discCat = asString(p.get("discountCategory"));
                String discDoc = asString(p.get("discountDocument"));
                Integer accIdx = asInt(p.get("accommodationIndex"));
                Integer cabinNo = asInt(p.get("cabinNo"));
                boolean needsHelp = Boolean.TRUE.equals(p.get("needsAssistance"));
                list.add(new PassengerItem(index, firstName, lastName, sex, birthDate, nationality,
                        idDoc, discCat, discDoc, accIdx, cabinNo, needsHelp));
            }
            req.setPassengers(list);
        }

        Object vehObj = map.get("vehicles");
        if (vehObj instanceof List<?>) {
            List<IssueVehicleItem> list = new ArrayList<>();
            int fallbackIndex = 0;
            for (Object o : (List<?>) vehObj) {
                if (!(o instanceof Map<?, ?>)) {
                    throw new IllegalArgumentException("Invalid issue vehicle entry");
                }
                Map<String, Object> v = (Map<String, Object>) o;
                Integer idx = asInt(v.get("index"));
                int index = idx != null ? idx : fallbackIndex;
                fallbackIndex++;
                String rawCat = asString(v.get("category"));
                VehicleType vType = parseVehicleType(rawCat);
                String plate = asString(v.get("plateNumber"));
                Integer driverIdx = asInt(v.get("driverIndex"));
                list.add(new IssueVehicleItem(index, vType, rawCat, plate, driverIdx));
            }
            req.setIssueVehicles(list);
        }

        Object contactObj = map.get("contact");
        if (contactObj instanceof Map<?, ?>) {
            Map<String, Object> c = (Map<String, Object>) contactObj;
            req.setContactEmail(asString(c.get("email")));
            req.setContactPhone(asString(c.get("phone")));
        }
    }

    /** Αναλύει τα πεδία αιτήματος ακύρωσης (CANCEL). */
    private void parseCancelFields(Map<String, Object> map, AgencyRequest req) {
        req.setPassengerIndexes(asIntList(map.get("passengerIndexes")));
        req.setVehicleIndexes(asIntList(map.get("vehicleIndexes")));
    }

    /** Αναλύει τα πεδία αιτήματος διακανονισμού (SETTLEMENT). */
    private void parseSettlementFields(Map<String, Object> map, AgencyRequest req) {
        req.setAmount(asDouble(map.get("amount")));
        req.setCurrency(asString(map.get("currency")));
        req.setPaymentReference(asString(map.get("paymentReference")));
        String rawPaidAt = asString(map.get("paidAt"));
        if (rawPaidAt != null && !rawPaidAt.isBlank()) {
            req.setPaidAt(LocalDateTime.parse(rawPaidAt));
        }
    }

    /** Μετατρέπει αποτελέσματα σε JSON για {@code POST /agency-service/results} (οδηγός §3.3). */
    public String toResultsJson(List<AgencyResult> results) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (AgencyResult r : results) {
            Map<String, Object> obj = toResultMap(r);
            if (obj != null) {
                list.add(obj);
            }
        }
        return resultsPayload(list);
    }

    /** Το JSON για {@code POST /agency-service/results} από έτοιμα αποτελέσματα (π.χ. του Outbox). */
    public String resultsPayload(List<Map<String, Object>> results) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("results", results);
        return writeJson(root);
    }

<<<<<<< HEAD
    /** Ένα αποτέλεσμα όπως το περιμένει ο server (guide §3.3), ή null χωρίς requestId. */
    public Map<String, Object> toResultMap(AgencyResult r) {
        if (r.getRequestId() == null || r.getRequestId().isBlank()) {
            return null;
        }
        Map<String, Object> obj = new LinkedHashMap<>();
        obj.put("requestId", r.getRequestId());
        obj.put("status", r.getStatus().name());
        if (r.getProcessedAt() != null) {
            obj.put("processedAt", r.getProcessedAt().format(ISO_FORMAT));
        }
        if (r.getReason() != null) {
            obj.put("reason", r.getReason());
        }
        if (r.getBookingCode() != null) {
            obj.put("bookingCode", r.getBookingCode());
        }
        if (r.getNetAmount() != null) {
            obj.put("netAmount", r.getNetAmount());
        }
        if (r.getWalletBalance() != null) {
            obj.put("walletBalance", r.getWalletBalance());
        }
        if (r.getAssignments() != null && !r.getAssignments().isEmpty()) {
            List<Map<String, Object>> assigns = new ArrayList<>();
            for (SeatAssignment sa : r.getAssignments()) {
                Map<String, Object> a = new LinkedHashMap<>();
                a.put("passengerIndex", sa.getPassengerIndex());
                a.put("seat", sa.getSeat());
                assigns.add(a);
            }
            obj.put("assignments", assigns);
        }
        return obj;
    }

    /** Δημιουργεί το map ενός event για {@code POST /agency-service/sales-events} (guide §3.4). */
=======
    /** Δημιουργεί το map ενός event για {@code POST /agency-service/sales-events} (οδηγός §3.4). */
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
    public Map<String, Object> buildSalesEvent(Booking booking, String eventId, LocalDateTime occurredAt) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("eventId", eventId);
        event.put("occurredAt", occurredAt.format(ISO_FORMAT));
        event.put("type", mapBookingEventType(booking.getStatus()));
        event.put("sailingId", booking.getSailing().getId());
        event.put("channel", booking.getSalesChannel().name());

        List<Map<String, Object>> items = new ArrayList<>();
        for (SeatCategory cat : SeatCategory.values()) {
            int units = booking.unitsOf(cat);
            if (units > 0) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("category", cat.name());
                item.put("quantity", units);
                items.add(item);
            }
        }
        for (VehicleType vt : VehicleType.values()) {
            int units = booking.unitsOf(vt);
            if (units > 0) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("category", vt.name());
                item.put("quantity", units);
                items.add(item);
            }
        }
        event.put("items", items);
        return event;
    }

    /** Μετατρέπει λίστα sales events σε JSON για {@code POST /agency-service/sales-events} (οδηγός §3.4). */
    public String toSalesEventsJson(List<Map<String, Object>> events) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("events", events);
        return writeJson(root);
    }

    /** Ελέγχει ότι η απάντηση POST είναι έγκυρο JSON object και επιστρέφει το map της. */
    public Map<String, Object> parseReplyObject(String json) {
        return parseObject(json);
    }

    private static String mapBookingEventType(BookingStatus status) {
        switch (status) {
            case PAID:      return "SOLD";
            case HELD:      return "HELD";
            case CANCELLED:
            case EXPIRED:   return "CANCELLED";
            default:        return "SOLD";
        }
    }

    private static SeatCategory parseSeatCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return SeatCategory.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static VehicleType parseVehicleType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return VehicleType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String asString(Object o) {
        return o == null ? null : o.toString();
    }

    private static Integer asInt(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        return Integer.parseInt(o.toString().trim());
    }

    private static Double asDouble(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).doubleValue();
        }
        return Double.parseDouble(o.toString().trim());
    }

    private static List<Integer> asIntList(Object o) {
        if (!(o instanceof List<?>)) {
            return new ArrayList<>();
        }
        List<Integer> list = new ArrayList<>();
        for (Object item : (List<?>) o) {
            Integer val = asInt(item);
            if (val != null) {
                list.add(val);
            }
        }
        return list;
    }

    // ------------------------------------------------------------------
    // Ελαφρύς αυστηρός JSON parser & writer (χωρίς εξωτερικές εξαρτήσεις)
    // ------------------------------------------------------------------

    /** Αναλύει JSON κείμενο και επιβεβαιώνει ότι η ρίζα είναι JSON object. */
    @SuppressWarnings("unchecked")
    static Map<String, Object> parseObject(String text) {
        Object v = parseJson(text);
        if (!(v instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("Expected JSON object");
        }
        return (Map<String, Object>) v;
    }

    static Object parseJson(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Empty JSON");
        }
        int[] p = {0};
        skipWs(text, p);
        Object val = parseValue(text, p);
        skipWs(text, p);
        if (p[0] != text.length()) {
            throw new IllegalArgumentException("Trailing content at index " + p[0]);
        }
        return val;
    }

    private static void skipWs(String s, int[] p) {
        while (p[0] < s.length() && Character.isWhitespace(s.charAt(p[0]))) {
            p[0]++;
        }
    }

    private static char peek(String s, int[] p) {
        if (p[0] >= s.length()) {
            throw new IllegalArgumentException("Unexpected end of JSON");
        }
        return s.charAt(p[0]);
    }

    private static Object parseValue(String s, int[] p) {
        char c = peek(s, p);
        if (c == '{') {
            p[0]++;
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs(s, p);
            if (peek(s, p) == '}') {
                p[0]++;
                return map;
            }
            while (true) {
                skipWs(s, p);
                String key = parseString(s, p);
                skipWs(s, p);
                if (peek(s, p) != ':') {
                    throw new IllegalArgumentException("Expected ':' at " + p[0]);
                }
                p[0]++;
                skipWs(s, p);
                map.put(key, parseValue(s, p));
                skipWs(s, p);
                char sep = peek(s, p);
                p[0]++;
                if (sep == '}') {
                    return map;
                }
                if (sep != ',') {
                    throw new IllegalArgumentException("Expected ',' or '}' at " + (p[0] - 1));
                }
            }
        }
        if (c == '[') {
            p[0]++;
            List<Object> list = new ArrayList<>();
            skipWs(s, p);
            if (peek(s, p) == ']') {
                p[0]++;
                return list;
            }
            while (true) {
                skipWs(s, p);
                list.add(parseValue(s, p));
                skipWs(s, p);
                char sep = peek(s, p);
                p[0]++;
                if (sep == ']') {
                    return list;
                }
                if (sep != ',') {
                    throw new IllegalArgumentException("Expected ',' or ']' at " + (p[0] - 1));
                }
            }
        }
        if (c == '"') {
            return parseString(s, p);
        }
        if (s.startsWith("true", p[0])) {
            p[0] += 4;
            return Boolean.TRUE;
        }
        if (s.startsWith("false", p[0])) {
            p[0] += 5;
            return Boolean.FALSE;
        }
        if (s.startsWith("null", p[0])) {
            p[0] += 4;
            return null;
        }
        int start = p[0];
        while (p[0] < s.length() && "+-0123456789.eE".indexOf(s.charAt(p[0])) >= 0) {
            p[0]++;
        }
        String num = s.substring(start, p[0]);
        if (num.isEmpty()) {
            throw new IllegalArgumentException("Unexpected char '" + c + "' at " + start);
        }
        try {
            if (num.contains(".") || num.contains("e") || num.contains("E")) {
                return Double.valueOf(num);
            }
            return Long.valueOf(num);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number: " + num);
        }
    }

    private static String parseString(String s, int[] p) {
        if (peek(s, p) != '"') {
            throw new IllegalArgumentException("Expected '\"' at " + p[0]);
        }
        p[0]++;
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = peek(s, p);
            p[0]++;
            if (c == '"') {
                return sb.toString();
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char esc = peek(s, p);
            p[0]++;
            switch (esc) {
                case '"':  sb.append('"'); break;
                case '\\': sb.append('\\'); break;
                case '/':  sb.append('/'); break;
                case 'n':  sb.append('\n'); break;
                case 'r':  sb.append('\r'); break;
                case 't':  sb.append('\t'); break;
                case 'b':  sb.append('\b'); break;
                case 'f':  sb.append('\f'); break;
                case 'u':
                    if (p[0] + 4 > s.length()) {
                        throw new IllegalArgumentException("Incomplete unicode escape");
                    }
                    sb.append((char) Integer.parseInt(s.substring(p[0], p[0] + 4), 16));
                    p[0] += 4;
                    break;
                default:
                    sb.append(esc);
            }
        }
    }

    /** Σειριοποιεί αντικείμενο Java (Map, Collection, String, Number, Boolean) σε JSON. */
    static String writeJson(Object v) {
        StringBuilder sb = new StringBuilder();
        writeValue(sb, v);
        return sb.toString();
    }

    private static void writeValue(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            quote(sb, (String) v);
        } else if (v instanceof Number || v instanceof Boolean) {
            sb.append(v);
        } else if (v instanceof Map<?, ?>) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                quote(sb, String.valueOf(e.getKey()));
                sb.append(':');
                writeValue(sb, e.getValue());
            }
            sb.append('}');
        } else if (v instanceof Collection<?>) {
            sb.append('[');
            boolean first = true;
            for (Object item : (Collection<?>) v) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                writeValue(sb, item);
            }
            sb.append(']');
        } else {
            quote(sb, v.toString());
        }
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }
}
