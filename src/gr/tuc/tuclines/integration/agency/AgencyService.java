package gr.tuc.tuclines.integration.agency;

import java.time.LocalDateTime;
import java.util.List;

import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyResult;

/** Η διεπαφή προς την Υπηρεσία Ταξιδιωτικών Πρακτόρων. */
public interface AgencyService {

    /** Τα αιτήματα που δημιουργήθηκαν στο (from, to], ταξινομημένα κατά createdAt. */
    List<AgencyRequest> fetchRequests(LocalDateTime from, LocalDateTime to) throws GatewayException;

    void submitResults(List<AgencyResult> results) throws GatewayException;
}
