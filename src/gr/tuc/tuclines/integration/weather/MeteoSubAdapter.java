package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.weather.WeatherReport;

/** Adapter: MeteoSub Pro (JSON, snake_case, ISO ημερομηνίες). */
public class MeteoSubAdapter implements WeatherService {

    private final NetDataManager gateway;

    public MeteoSubAdapter(NetDataManager gateway) {
        this.gateway = Objects.requireNonNull(gateway);
    }

    @Override
    public List<WeatherReport> fetch(LocalDateTime from, LocalDateTime to) throws GatewayException {
        // TODO: κλήση του gateway, parsing, έλεγχος, μετατροπή σε WeatherReport
        throw new UnsupportedOperationException("TODO");
    }
}
