
package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.weather.WeatherReport;

/**
 * Adapter Design Pattern.
 * Προσαρμόζει τα δεδομένα JSON του MeteoSub Pro
 * στην κοινή διεπαφή WeatherService.
 */
public class MeteoSubAdapter implements WeatherService {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern(
                    "uuuu-MM-dd'T'HH:mm:ss");

    /** Πόσες φορές ζητείται ξανά μια απάντηση που δεν διαβάζεται (κομμένη ή άκυρη). */
    private static final int MAX_ATTEMPTS = 3;

    private final NetDataManager gateway;
    private final Function<String, Port> ports;

    /** Δημιουργεί adapter για MeteoSub χρησιμοποιώντας το προεπιλεγμένο DAO λιμανιών. */
    public MeteoSubAdapter(NetDataManager gateway) {

        this(gateway, WeatherBulletin::resolvePort);
    }

    /** Δημιουργεί adapter για MeteoSub με προσαρμοσμένη συνάρτηση επίλυσης λιμανιών. */
    public MeteoSubAdapter(
            NetDataManager gateway,
            Function<String, Port> ports) {

        this.gateway = Objects.requireNonNull(gateway);
        this.ports = Objects.requireNonNull(ports);
    }

    /**
     * Ανάκτηση και μετατροπή δελτίων καιρού.
     */
    @Override
    public List<WeatherReport> fetch(
            LocalDateTime from,
            LocalDateTime to) throws GatewayException {

        if (!from.isBefore(to)) {

            throw new IllegalArgumentException(
                    "Invalid time interval.");
        }

        // Ανάκτηση και έλεγχος μέσα στην ίδια επανάληψη: μια κομμένη ή
        // άκυρη απάντηση δεν επεξεργάζεται ποτέ μερικώς (οδηγός §5).

        Exception lastError = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            String body = gateway.getMeteoBulletins(
                    from.format(FORMAT),
                    to.format(FORMAT));

            try {

                return parseReports(body, from, to);

            } catch (RuntimeException e) {

                lastError = e;

                System.err.println(
                        "Invalid MeteoSub response (attempt "
                        + attempt + "/" + MAX_ATTEMPTS + "): "
                        + e.getMessage());
            }
        }

        // Όπως μια βλάβη της υπηρεσίας: το διάστημα ζητείται ξανά στο επόμενο βήμα.

        throw new GatewayException(
                "Invalid MeteoSub response: "
                + lastError.getMessage(),
                200,
                true,
                lastError);
    }

    /**
     * Μετατροπή της απάντησης JSON σε λίστα δελτίων.
     */
    private List<WeatherReport> parseReports(
            String json,
            LocalDateTime from,
            LocalDateTime to) {

        JsonParser parser = new JsonParser(json);

        Object parsed = parser.parse();

        if (!(parsed instanceof Map<?, ?>)) {

            throw new IllegalArgumentException(
                    "Invalid JSON root.");
        }

        Map<?, ?> root = (Map<?, ?>) parsed;

        Object bulletinData = root.get("bulletins");

        if (!(bulletinData instanceof List<?>)) {

            throw new IllegalArgumentException(
                    "Missing bulletins array.");
        }

        List<?> bulletins = (List<?>) bulletinData;

        List<WeatherReport> reports = new ArrayList<>();

        for (Object item : bulletins) {

            // Άκυρη εγγραφή (Bft εκτός 0–12, άγνωστο λιμάνι,
            // valid_to ≤ valid_from): απορρίπτεται μόνο αυτή.

            try {

                if (!(item instanceof Map<?, ?>)) {

                    throw new IllegalArgumentException(
                            "Invalid bulletin.");
                }

                reports.add(convertBulletin(
                        (Map<?, ?>) item, from, to));

            } catch (RuntimeException e) {

                System.err.println(
                        "MeteoSub bulletin ignored: "
                        + e.getMessage());
            }
        }

        return List.copyOf(reports);
    }

    /**
     * Μετατροπή ενός δελτίου σε WeatherReport.
     */
    private WeatherReport convertBulletin(
            Map<?, ?> bulletin,
            LocalDateTime from,
            LocalDateTime to) {

        String kind = required(bulletin, "kind");

        boolean ban;

        if ("WIND_FORECAST".equals(kind)) {

            ban = false;

        } else if ("DEPARTURE_BAN".equals(kind)) {

            ban = true;

        } else {

            throw new IllegalArgumentException(
                    "Unknown bulletin kind: " + kind);
        }

        // Έλεγχος έντασης ανέμου.

        Object windValue = bulletin.get("wind_bft");

        int wind;

        if (windValue == null && ban) {

            wind = -1;

        } else if (windValue instanceof Integer) {

            wind = (Integer) windValue;

        } else {

            throw new IllegalArgumentException(
                    "Invalid wind_bft.");
        }

        // Έλεγχος αντικατάστασης παλαιότερου δελτίου.

        Object replacement = bulletin.get("supersedes");

        if (replacement != null
                && !(replacement instanceof String)) {

            throw new IllegalArgumentException(
                    "Invalid supersedes.");
        }

        String supersedes = (String) replacement;

        // Ανάγνωση των κοινών πεδίων.

        String id = required(bulletin, "bulletin_id");

        String portCode = required(bulletin, "port_code");

        LocalDateTime issuedAt = LocalDateTime.parse(
                required(bulletin, "issued_at"));

        LocalDateTime validFrom = LocalDateTime.parse(
                required(bulletin, "valid_from"));

        LocalDateTime validTo = LocalDateTime.parse(
                required(bulletin, "valid_to"));

        return WeatherBulletin.create(
                ports,
                id,
                portCode,
                issuedAt,
                validFrom,
                validTo,
                wind,
                ban,
                supersedes,
                from,
                to);
    }

    /**
     * Έλεγχος υποχρεωτικού πεδίου.
     */
    private static String required(
            Map<?, ?> map,
            String key) {

        Object value = map.get(key);

        if (!(value instanceof String)) {

            throw new IllegalArgumentException(
                    "Missing field: " + key);
        }

        String text = (String) value;

        if (text.isBlank()) {

            throw new IllegalArgumentException(
                    "Empty field: " + key);
        }

        return text;
    }

    /**
     * Βοηθητική κλάση ανάγνωσης JSON.
     * Χρησιμοποιείται για τη μορφή δεδομένων του Mock Server
     * χωρίς να απαιτείται εξωτερική βιβλιοθήκη.
     */
    private static class JsonParser {

        private final String source;
        private int pos;

        JsonParser(String source) {

            this.source = Objects.requireNonNull(source);
            this.pos = 0;
        }

        Object parse() {

            Object result = value();

            spaces();

            if (pos != source.length()) {

                throw invalid();
            }

            return result;
        }

        private Object value() {

            spaces();

            if (pos >= source.length()) {

                throw invalid();
            }

            char c = source.charAt(pos);

            switch (c) {

                case '{':
                    return object();

                case '[':
                    return array();

                case '"':
                    return string();

                case 'n':
                    return literal("null", null);

                case 't':
                    return literal("true", true);

                case 'f':
                    return literal("false", false);

                default:
                    return number();
            }
        }

        private Map<String, Object> object() {

            expect('{');

            Map<String, Object> result = new HashMap<>();

            if (take('}')) {

                return result;
            }

            do {

                String key = string();

                expect(':');

                if (result.containsKey(key)) {

                    throw invalid();
                }

                Object fieldValue = value();

                result.put(key, fieldValue);

            } while (take(','));

            expect('}');

            return result;
        }

        private List<Object> array() {

            expect('[');

            List<Object> result = new ArrayList<>();

            if (take(']')) {

                return result;
            }

            do {

                result.add(value());

            } while (take(','));

            expect(']');

            return result;
        }

        private String string() {

            expect('"');

            StringBuilder result = new StringBuilder();

            while (pos < source.length()) {

                char c = source.charAt(pos);

                pos++;

                if (c == '"') {

                    return result.toString();
                }

                if (c == '\\') {

                    if (pos >= source.length()) {

                        throw invalid();
                    }

                    char escaped = source.charAt(pos);

                    pos++;

                    switch (escaped) {

                        case '"':
                        case '\\':
                        case '/':
                            result.append(escaped);
                            break;

                        case 'b':
                            result.append('\b');
                            break;

                        case 'f':
                            result.append('\f');
                            break;

                        case 'n':
                            result.append('\n');
                            break;

                        case 'r':
                            result.append('\r');
                            break;

                        case 't':
                            result.append('\t');
                            break;

                        case 'u':

                            if (pos + 4 > source.length()) {

                                throw invalid();
                            }

                            String hex =
                                    source.substring(pos, pos + 4);

                            char unicode =
                                    (char) Integer.parseInt(hex, 16);

                            result.append(unicode);

                            pos += 4;

                            break;

                        default:
                            throw invalid();
                    }

                } else {

                    if (c < 32) {

                        throw invalid();
                    }

                    result.append(c);
                }
            }

            throw invalid();
        }

        private Integer number() {

            int start = pos;

            if (pos < source.length()
                    && source.charAt(pos) == '-') {

                pos++;
            }

            int digits = pos;

            while (pos < source.length()
                    && source.charAt(pos) >= '0'
                    && source.charAt(pos) <= '9') {

                pos++;
            }

            if (digits == pos) {

                throw invalid();
            }

            if (pos - digits > 1
                    && source.charAt(digits) == '0') {

                throw invalid();
            }

            String numberText =
                    source.substring(start, pos);

            return Integer.valueOf(numberText);
        }

        private Object literal(
                String text,
                Object value) {

            if (!source.startsWith(text, pos)) {

                throw invalid();
            }

            pos += text.length();

            return value;
        }

        private void spaces() {

            while (pos < source.length()) {

                char c = source.charAt(pos);

                if (c != ' ' && c != '\n'
                        && c != '\r' && c != '\t') {

                    break;
                }

                pos++;
            }
        }

        private boolean take(char c) {

            spaces();

            if (pos < source.length()
                    && source.charAt(pos) == c) {

                pos++;

                return true;
            }

            return false;
        }

        private void expect(char c) {

            if (!take(c)) {

                throw invalid();
            }
        }

        private IllegalArgumentException invalid() {

            return new IllegalArgumentException(
                    "Invalid JSON at position " + pos);
        }
    }
}
