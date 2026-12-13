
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

public class MeteoSubAdapter implements WeatherService {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern(
                    "uuuu-MM-dd'T'HH:mm:ss");

    private final NetDataManager gateway;
    private final Function<String, Port> ports;

    public MeteoSubAdapter(NetDataManager gateway) {

        this(gateway, WeatherBulletin::resolvePort);
    }

    public MeteoSubAdapter(
            NetDataManager gateway,
            Function<String, Port> ports) {

        this.gateway = Objects.requireNonNull(gateway);
        this.ports = Objects.requireNonNull(ports);
    }

    @Override
    public List<WeatherReport> fetch(
            LocalDateTime from,
            LocalDateTime to) throws GatewayException {

        if (!from.isBefore(to)) {
            throw new IllegalArgumentException(
                    "Invalid time interval.");
        }

        String json = gateway.getMeteoBulletins(
                from.format(FORMAT),
                to.format(FORMAT));

        try {

            Object parsed = new JsonParser(json).parse();

            if (!(parsed instanceof Map<?, ?> root)
                    || !(root.get("bulletins")
                            instanceof List<?> bulletins)) {

                throw new IllegalArgumentException(
                        "Missing bulletins array.");
            }

            List<WeatherReport> reports = new ArrayList<>();

            for (Object item : bulletins) {

                if (!(item instanceof Map<?, ?> b)) {
                    throw new IllegalArgumentException(
                            "Invalid bulletin.");
                }

                String kind = required(b, "kind");

                boolean ban = switch (kind) {

                    case "WIND_FORECAST" -> false;

                    case "SAILING_BAN" -> true;

                    default -> throw new IllegalArgumentException(
                            "Unknown bulletin kind: " + kind);
                };

                Object windValue = b.get("wind_bft");

                int wind;

                if (windValue == null && ban) {

                    wind = -1;

                } else if (windValue instanceof Integer value) {

                    wind = value;

                } else {

                    throw new IllegalArgumentException(
                            "Invalid wind_bft.");
                }

                Object replacement = b.get("supersedes");

                if (replacement != null
                        && !(replacement instanceof String)) {

                    throw new IllegalArgumentException(
                            "Invalid supersedes.");
                }

                reports.add(WeatherBulletin.create(
                        ports,
                        required(b, "bulletin_id"),
                        required(b, "port_code"),
                        LocalDateTime.parse(
                                required(b, "issued_at")),
                        LocalDateTime.parse(
                                required(b, "valid_from")),
                        LocalDateTime.parse(
                                required(b, "valid_to")),
                        wind,
                        ban,
                        (String) replacement,
                        from,
                        to
                ));
            }

            return List.copyOf(reports);

        } catch (RuntimeException e) {

            throw new IllegalStateException(
                    "Invalid MeteoSub response.", e);
        }
    }

    private static String required(
            Map<?, ?> map, String key) {

        Object value = map.get(key);

        if (!(value instanceof String text)
                || text.isBlank()) {

            throw new IllegalArgumentException(
                    "Missing field: " + key);
        }

        return text;
    }

    /**
     * Μικρός JSON parser για τη δομή των δελτίων.
     */
    private static class JsonParser {

        private final String source;
        private int pos;

        JsonParser(String source) {
            this.source = Objects.requireNonNull(source);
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

            return switch (source.charAt(pos)) {

                case '{' -> object();
                case '[' -> array();
                case '"' -> string();
                case 'n' -> literal("null", null);
                case 't' -> literal("true", true);
                case 'f' -> literal("false", false);
                default -> number();
            };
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

                result.put(key, value());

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

                char c = source.charAt(pos++);

                if (c == '"') {
                    return result.toString();
                }

                if (c == '\\') {

                    if (pos >= source.length()) {
                        throw invalid();
                    }

                    char escaped = source.charAt(pos++);

                    switch (escaped) {

                        case '"', '\\', '/' ->
                            result.append(escaped);

                        case 'b' -> result.append('\b');
                        case 'f' -> result.append('\f');
                        case 'n' -> result.append('\n');
                        case 'r' -> result.append('\r');
                        case 't' -> result.append('\t');

                        case 'u' -> {

                            if (pos + 4 > source.length()) {
                                throw invalid();
                            }

                            result.append((char) Integer.parseInt(
                                    source.substring(pos, pos + 4),
                                    16));

                            pos += 4;
                        }

                        default -> throw invalid();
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

            return Integer.valueOf(
                    source.substring(start, pos));
        }

        private Object literal(String text, Object value) {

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
