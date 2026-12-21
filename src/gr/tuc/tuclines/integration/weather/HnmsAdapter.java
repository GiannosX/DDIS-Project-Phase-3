
package gr.tuc.tuclines.integration.weather;

import java.io.StringReader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.DocumentBuilder;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.weather.WeatherReport;

/**
 * Adapter Design Pattern.
 * Προσαρμόζει τα δεδομένα XML της HNMS
 * στην κοινή διεπαφή WeatherService.
 */
public class HnmsAdapter implements WeatherService {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm")
                    .withResolverStyle(ResolverStyle.STRICT);

    /** Πόσες φορές ζητείται ξανά μια απάντηση που δεν διαβάζεται (κομμένη ή άκυρη). */
    private static final int MAX_ATTEMPTS = 3;

    private final NetDataManager gateway;
    private final Function<String, Port> ports;

    /** Δημιουργεί adapter για HNMS χρησιμοποιώντας το προεπιλεγμένο DAO λιμανιών. */
    public HnmsAdapter(NetDataManager gateway) {

        this(gateway, WeatherBulletin::resolvePort);
    }

    /** Δημιουργεί adapter για HNMS με προσαρμοσμένη συνάρτηση επίλυσης λιμανιών. */
    public HnmsAdapter(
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

            String body = gateway.getHnmsDeltia(
                    from.format(FORMAT),
                    to.format(FORMAT));

            try {

                return parseReports(body, from, to);

            } catch (Exception e) {

                lastError = e;

                System.err.println(
                        "Invalid HNMS response (attempt "
                        + attempt + "/" + MAX_ATTEMPTS + "): "
                        + e.getMessage());
            }
        }

        // Όπως μια βλάβη της υπηρεσίας: το διάστημα ζητείται ξανά στο επόμενο βήμα.

        throw new GatewayException(
                "Invalid HNMS response: "
                + lastError.getMessage(),
                200,
                true,
                lastError);
    }

    /**
     * Ανάγνωση XML και δημιουργία λίστας δελτίων.
     */
    private List<WeatherReport> parseReports(
            String xml,
            LocalDateTime from,
            LocalDateTime to) throws Exception {

        DocumentBuilderFactory factory =
                DocumentBuilderFactory.newInstance();

        // Ρυθμίσεις ασφαλούς ανάγνωσης XML.

        factory.setFeature(
                XMLConstants.FEATURE_SECURE_PROCESSING,
                true);

        factory.setFeature(
                "http://apache.org/xml/features/disallow-doctype-decl",
                true);

        factory.setAttribute(
                XMLConstants.ACCESS_EXTERNAL_DTD, "");

        factory.setAttribute(
                XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

        factory.setExpandEntityReferences(false);

        DocumentBuilder builder =
                factory.newDocumentBuilder();

        StringReader reader = new StringReader(xml);

        InputSource source = new InputSource(reader);

        Element root = builder.parse(source)
                .getDocumentElement();

        if (!"deltia".equals(root.getTagName())) {

            throw new IllegalArgumentException(
                    "Invalid XML root.");
        }

        NodeList nodes = root.getChildNodes();

        List<WeatherReport> reports = new ArrayList<>();

        for (int i = 0; i < nodes.getLength(); i++) {

            Node node = nodes.item(i);

            if (!(node instanceof Element)) {

                continue;
            }

            Element bulletin = (Element) node;

            // Άκυρη εγγραφή (Bft εκτός 0–12, άγνωστο λιμάνι,
            // isxys_eos ≤ isxys_apo): απορρίπτεται μόνο αυτή.

            try {

                if (!"deltio".equals(bulletin.getTagName())) {

                    throw new IllegalArgumentException(
                            "Unexpected XML element.");
                }

                reports.add(convertBulletin(bulletin, from, to));

            } catch (RuntimeException e) {

                System.err.println(
                        "HNMS bulletin ignored: "
                        + e.getMessage());
            }
        }

        return List.copyOf(reports);
    }

    /**
     * Μετατροπή ενός δελτίου XML σε WeatherReport.
     */
    private WeatherReport convertBulletin(
            Element bulletin,
            LocalDateTime from,
            LocalDateTime to) {

        String kind = required(bulletin, "eidos");

        boolean ban;

        switch (kind) {

            case "PROGNOSI_ANEMOY":
                ban = false;
                break;

            case "APAGOREYSI_APOPLOY":
                ban = true;
                break;

            default:
                throw new IllegalArgumentException(
                        "Unknown bulletin kind: " + kind);
        }

        // Ανάγνωση έντασης ανέμου.

        String windText = bulletin.getAttribute("mpofor");

        int wind;

        if (windText.isBlank() && ban) {

            wind = -1;

        } else {

            wind = Integer.parseInt(windText);
        }

        // Ανάγνωση των κοινών πεδίων του δελτίου.

        String id = required(bulletin, "kodikos");

        String portCode = required(bulletin, "limani");

        LocalDateTime issuedAt = LocalDateTime.parse(
                required(bulletin, "ekdosi"), FORMAT);

        LocalDateTime validFrom = LocalDateTime.parse(
                required(bulletin, "isxys_apo"), FORMAT);

        LocalDateTime validTo = LocalDateTime.parse(
                required(bulletin, "isxys_eos"), FORMAT);

        String supersedes =
                bulletin.getAttribute("antikathista");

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
     * Έλεγχος υποχρεωτικού χαρακτηριστικού XML.
     */
    private static String required(
            Element element,
            String attribute) {

        String value = element.getAttribute(attribute);

        if (value.isBlank()) {

            throw new IllegalArgumentException(
                    "Missing attribute: " + attribute);
        }

        return value;
    }
}
