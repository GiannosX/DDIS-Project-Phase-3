package gr.tuc.tuclines.integration.agency;

import java.time.LocalDateTime;
import java.util.List;

import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyResult;
import gr.tuc.tuclines.model.booking.Booking;

/** Η διεπαφή προς την Υπηρεσία Ταξιδιωτικών Πρακτόρων (FR-AGN-01..05, NFR-05). */
public interface AgencyService {

    /** Τα αιτήματα που δημιουργήθηκαν στο (from, to], ταξινομημένα κατά createdAt. */
    List<AgencyRequest> fetchRequests(LocalDateTime from, LocalDateTime to) throws GatewayException;

    /** Υποβάλλει τα αποτελέσματα επεξεργασίας αιτημάτων (με Outbox σε αποτυχία). */
    void submitResults(List<AgencyResult> results) throws GatewayException;

    /**
     * Κρατά τα αποτελέσματα για την επόμενη αποστολή ({@link #flushOutbox()}), χωρίς κλήση
     * δικτύου. Μια υλοποίηση χωρίς Outbox τα υποβάλλει αμέσως.
     */
    default void queueResults(List<AgencyResult> results) {
        try {
            submitResults(results);
        } catch (GatewayException e) {
            System.err.println("[AgencyService] Results not submitted: " + e.getMessage());
        }
    }

    /**
     * Δηλώνει πώληση, κράτηση ή ακύρωση εκτός πρακτορείων (WEB / TICKET_OFFICE)
     * στο Agency Service (§3.4), ώστε τα πρακτορεία να βλέπουν σωστή διαθεσιμότητα.
     * Η δήλωση καταγράφεται τοπικά «προς αποστολή» και στέλνεται στο παρασκήνιο, ώστε
     * η οθόνη που έκανε την πώληση να μην περιμένει τον server.
     *
     * @param occurredAt η ώρα της προσομοίωσης που έγινε η πώληση ή η ακύρωση
     */
    void declareSale(Booking booking, LocalDateTime occurredAt) throws GatewayException;

    /** Ξαναδοκιμάζει την αποστολή όσων αποτελεσμάτων/δηλώσεων εκκρεμούν στο Outbox (NFR-05). */
    default void flushOutbox() {
        // optional for stub implementations
    }
}
