
package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.util.function.Function;

import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.weather.WeatherReport;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.PortDAO;

/**
 * Επέκταση του WeatherReport για την υποστήριξη
 * αντικατάστασης παλαιότερων δελτίων (supersedes).
 */
public class WeatherBulletin extends WeatherReport {

    private final String supersedes;

    /** Δημιουργεί δελτίο καιρού με προαιρετική αναφορά σε προηγούμενο δελτίο που αντικαθιστά. */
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

        if (supersedes == null || supersedes.isBlank()) {

            this.supersedes = null;

        } else {

            this.supersedes = supersedes;
        }

        if (id.equals(this.supersedes)) {

            throw new IllegalArgumentException(
                    "Bulletin cannot replace itself.");
        }
    }

    // ---- Getter ----

    public String getSupersedes() {

        return supersedes;
    }

    /**
     * Αναζήτηση λιμανιού μέσω DAO.
     */
    static Port resolvePort(String code) {

        DAOFactory factory = DAOFactory.getDAOFactory();

        PortDAO portDAO = factory.getPortDAO();

        return portDAO.loadPort(code);
    }

    /**
     * Έλεγχος εγκυρότητας και δημιουργία δελτίου.
     */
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

        // Έλεγχος αναγνωριστικών.

        if (id.isBlank() || code.isBlank()) {

            throw new IllegalArgumentException(
                    "Missing bulletin ID or port code.");
        }

        // Αναζήτηση του υπάρχοντος λιμανιού.

        Port port = ports.apply(code);

        if (port == null || !code.equals(port.getCode())) {

            throw new IllegalArgumentException(
                    "Unknown port: " + code);
        }

        // Έλεγχος χρονικού παραθύρου (from, to].

        if (!issuedAt.isAfter(from)
                || issuedAt.isAfter(to)) {

            throw new IllegalArgumentException(
                    "Bulletin outside requested interval.");
        }

        // Έλεγχος έντασης ανέμου.

        int minimumWind = 0;

        if (ban) {

            minimumWind = -1;
        }

        if (wind < minimumWind || wind > 12) {

            throw new IllegalArgumentException(
                    "Invalid wind force: " + wind);
        }

        return new WeatherBulletin(
                id,
                port,
                issuedAt,
                validFrom,
                validTo,
                wind,
                ban,
                supersedes);
    }
}
