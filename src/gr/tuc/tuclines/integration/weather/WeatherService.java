
package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.util.List;

import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.weather.WeatherReport;

/**
 * Κοινή διεπαφή υπηρεσιών καιρού.
 * Adapter Design Pattern .
 *
 * Επιτρέπει την αλλαγή παρόχου καιρού χωρίς
 * αλλαγές στους controllers (NFR-11).
 */
public interface WeatherService {

    /**
     * Επιστρέφει τα δελτία καιρού που εκδόθηκαν
     * στο χρονικό διάστημα (from, to].
     */
    List<WeatherReport> fetch(
            LocalDateTime from,
            LocalDateTime to) throws GatewayException;
}
