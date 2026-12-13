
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

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.weather.WeatherReport;

public class HnmsAdapter implements WeatherService {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm")
                    .withResolverStyle(ResolverStyle.STRICT);

    private final NetDataManager gateway;
    private final Function<String, Port> ports;

    public HnmsAdapter(NetDataManager gateway) {

        this(gateway, WeatherBulletin::resolvePort);
    }

    public HnmsAdapter(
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

        String xml = gateway.getHnmsDeltia(
                from.format(FORMAT),
                to.format(FORMAT));

        try {

            DocumentBuilderFactory factory =
                    DocumentBuilderFactory.newInstance();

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

            Element root = factory.newDocumentBuilder()
                    .parse(new InputSource(
                            new StringReader(xml)))
                    .getDocumentElement();

            if (!"deltia".equals(root.getTagName())) {

                throw new IllegalArgumentException(
                        "Invalid XML root.");
            }

            NodeList nodes = root.getChildNodes();

            List<WeatherReport> reports = new ArrayList<>();

            for (int i = 0; i < nodes.getLength(); i++) {

                Node node = nodes.item(i);

                if (!(node instanceof Element b)) {
                    continue;
                }

                if (!"deltio".equals(b.getTagName())) {

                    throw new IllegalArgumentException(
                            "Unexpected XML element.");
                }

                String kind = required(b, "eidos");

                boolean ban = switch (kind) {

                    case "PROGNOSI_ANEMOY" -> false;

                    case "APAGOREFTIKO" -> true;

                    default -> throw new IllegalArgumentException(
                            "Unknown bulletin kind: " + kind);
                };

                String windText = b.getAttribute("mpofor");

                int wind = windText.isBlank() && ban
                        ? -1
                        : Integer.parseInt(windText);

                reports.add(WeatherBulletin.create(
                        ports,
                        required(b, "kodikos"),
                        required(b, "limani"),
                        LocalDateTime.parse(
                                required(b, "ekdosi"), FORMAT),
                        LocalDateTime.parse(
                                required(b, "isxys_apo"), FORMAT),
                        LocalDateTime.parse(
                                required(b, "isxys_eos"), FORMAT),
                        wind,
                        ban,
                        b.getAttribute("antikathista"),
                        from,
                        to
                ));
            }

            return List.copyOf(reports);

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Invalid HNMS response.", e);
        }
    }

    private static String required(
            Element element, String attribute) {

        String value = element.getAttribute(attribute);

        if (value.isBlank()) {

            throw new IllegalArgumentException(
                    "Missing attribute: " + attribute);
        }

        return value;
    }
}
