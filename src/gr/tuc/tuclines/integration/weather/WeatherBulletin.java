
package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.util.function.Function;

import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.weather.WeatherReport;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

public class WeatherBulletin extends WeatherReport {

    private final String supersedes;

    public WeatherBulletin(
            String id,
            Port port,
            LocalDateTime issuedAt,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            int wind,
            boolean ban,
            String supersedes) {

        super(id, port, issuedAt, validFrom,
                validTo, wind, ban);

        this.supersedes =
                supersedes == null || supersedes.isBlank()
                ? null : supersedes;

        if (id.equals(this.supersedes)) {

            throw new IllegalArgumentException(
                    "Bulletin cannot replace itself.");
        }
    }

    public String getSupersedes() {

        return supersedes;
    }

    static Port resolvePort(String code) {

        return DAOFactory.getDAOFactory()
                .getPortDAO().loadPort(code);
    }

    static WeatherBulletin create(
            Function<String, Port> ports,
            String id,
            String code,
            LocalDateTime issuedAt,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            int wind,
            boolean ban,
            String supersedes,
            LocalDateTime from,
            LocalDateTime to) {

        if (id.isBlank() || code.isBlank()) {

            throw new IllegalArgumentException(
                    "Missing bulletin ID or port code.");
        }

        Port port = ports.apply(code);

        if (port == null || !code.equals(port.getCode())) {

            throw new IllegalArgumentException(
                    "Unknown port: " + code);
        }

        if (!issuedAt.isAfter(from)
                || issuedAt.isAfter(to)) {

            throw new IllegalArgumentException(
                    "Bulletin outside requested interval.");
        }

        if (wind < (ban ? -1 : 0) || wind > 12) {

            throw new IllegalArgumentException(
                    "Invalid wind force: " + wind);
        }

        return new WeatherBulletin(
                id, port, issuedAt,
                validFrom, validTo,
                wind, ban, supersedes);
    }
}
