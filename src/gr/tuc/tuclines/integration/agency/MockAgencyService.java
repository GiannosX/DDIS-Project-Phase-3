package gr.tuc.tuclines.integration.agency;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyResult;

/** Υλοποίηση πάνω στον mock server, μέσω MockGateway και AgencyJsonMapper. */
public class MockAgencyService implements AgencyService {

    private final NetDataManager gateway;

    public MockAgencyService(NetDataManager gateway) {
        this.gateway = Objects.requireNonNull(gateway);
    }

    @Override
    public List<AgencyRequest> fetchRequests(LocalDateTime from, LocalDateTime to) throws GatewayException {
        // TODO
        throw new UnsupportedOperationException("TODO");
    }

    @Override
    public void submitResults(List<AgencyResult> results) throws GatewayException {
        // TODO
        throw new UnsupportedOperationException("TODO");
    }
}
