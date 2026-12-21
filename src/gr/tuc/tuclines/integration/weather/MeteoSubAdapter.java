
package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import gr.tuc.plh302.mock.SimpleJson;
import gr.tuc.tuclines.integration.GatewayException;
import gr.tuc.tuclines.integration.NetDataManager;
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

        // Ο έλεγχος γίνεται μέσα στην επανάληψη του NetDataManager: μια κομμένη ή άκυρη
        // απάντηση δεν επεξεργάζεται ποτέ μερικώς, και ζητείται ξανά εκεί (οδηγός §6).
        // Αν αποτύχουν όλες οι προσπάθειες, το διάστημα ζητείται ξανά στο επόμενο βήμα.

        return gateway.getMeteoBulletins(
                from.format(FORMAT),
                to.format(FORMAT),
                body -> parseReports(body, from, to));
    }

    /**
     * Μετατροπή της απάντησης JSON σε λίστα δελτίων.
     */
    private List<WeatherReport> parseReports(
            String json,
            LocalDateTime from,
            LocalDateTime to) {

        Object parsed = SimpleJson.parse(json);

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

        } else if (windValue instanceof Long
                && (Long) windValue >= Integer.MIN_VALUE
                && (Long) windValue <= Integer.MAX_VALUE) {

            wind = ((Long) windValue).intValue();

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
}
