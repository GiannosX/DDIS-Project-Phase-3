package gr.tuc.tuclines.integration.weather;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.integration.MockGateway;
import gr.tuc.tuclines.integration.MockGateway.GatewayException;
import gr.tuc.tuclines.model.weather.WeatherReport;

/** Adapter: ΕΜΥ (XML, ελληνικές ετικέτες, dd/MM/yyyy HH:mm). */
public class HnmsAdapter implements WeatherService {

    private final MockGateway gateway;

    public HnmsAdapter(MockGateway gateway) {
        this.gateway = Objects.requireNonNull(gateway);
    }

    @Override
    public List<WeatherReport> fetch(LocalDateTime from, LocalDateTime to) throws GatewayException {
        // TODO: κλήση του gateway, parsing, έλεγχος, μετατροπή σε WeatherReport
        throw new UnsupportedOperationException("TODO");
    }
}
