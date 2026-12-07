package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.util.List;

import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.weather.WeatherReport;

/** Η διεπαφή καιρού που βλέπει το σύστημα. Αλλαγή παρόχου = άλλη υλοποίηση (NFR-11). */
public interface WeatherService {

    /** Τα δελτία που εκδόθηκαν στο (from, to]. */
    List<WeatherReport> fetch(LocalDateTime from, LocalDateTime to) throws GatewayException;
}
