package gr.tuc.tuclines.controller.agency.checks;

import java.time.LocalDateTime;
import java.util.function.Supplier;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.Type;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/**
 * [Lab 8 — CoR ConcreteHandler] Υπάρχει το δρομολόγιο, δεν έχει ακυρωθεί, και είναι ανοικτές οι πωλήσεις;
 * [Lab 7 — DAO] Ανακτά δρομολόγια και πρακτορεία μέσω {@link SailingDAO} / {@link AgencyDAO}.
 */
public class SailingCheck extends BaseCheck {

    private final SailingDAO sailingDAO;
    private final AgencyDAO agencyDAO;
    private final Supplier<LocalDateTime> clock;
    private String lastFailMessage = "Invalid sailing";

    /** Προεπιλεγμένος constructor με {@link SailingDAO}, {@link AgencyDAO} και τρέχουσα ώρα συστήματος. */
    public SailingCheck() {
        this(DAOFactory.getDAOFactory().getSailingDAO(),
             DAOFactory.getDAOFactory().getAgencyDAO(),
             LocalDateTime::now);
    }

    /** Δημιουργεί έλεγχο δρομολογίου με ρητά DAO και clock προσομοίωσης. */
    public SailingCheck(SailingDAO sailingDAO, AgencyDAO agencyDAO, Supplier<LocalDateTime> clock) {
        this.sailingDAO = sailingDAO;
        this.agencyDAO = agencyDAO;
        this.clock = clock;
    }

    /** Αντιστοιχίζει το αίτημα σε δρομολόγιο με sailingId ή (fromPort, toPort, departure) (§3.1). */
    public static Sailing resolveSailing(SailingDAO sailingDAO, AgencyRequest request) {
        if (request.getSailingId() != null && !request.getSailingId().isBlank()) {
            Sailing byId = sailingDAO.loadSailing(request.getSailingId());
            if (byId != null) {
                return byId;
            }
        }
        if (request.getFromPort() != null && request.getToPort() != null && request.getDeparture() != null) {
            for (Sailing s : sailingDAO.loadSailings()) {
                if (s.getRoute().getDeparturePort().getCode().equals(request.getFromPort())
                        && s.getRoute().getArrivalPort().getCode().equals(request.getToPort())
                        && s.getScheduledDeparture().equals(request.getDeparture())) {
                    return s;
                }
            }
        }
        return null;
    }

    /** Ελέγχει την κατάσταση δρομολογίου, τα χρονικά όρια πωλήσεων και την εγκυρότητα κράτησης για RESERVE/ISSUE. */
    @Override
    protected boolean apply(AgencyRequest request) {
        LocalDateTime now = clock.get();
        if (request.getType() == Type.RESERVE) {
            Sailing sailing = resolveSailing(sailingDAO, request);
            if (sailing == null) {
                return fail("Unknown sailing: " + request.getSailingId());
            }
            if (sailing.getStatus() == SailingStatus.CANCELLED) {
                return fail("Sailing " + sailing.getId() + " has been cancelled");
            }
            boolean hasVehicles = !request.getVehicles().isEmpty();
            if (!sailing.salesOpen(now, hasVehicles)) {
                return fail("Sales are closed for sailing " + sailing.getId()
                        + " (status: " + sailing.getStatus() + ")");
            }
            LocalDateTime holdLimit = sailing.getEstimatedDeparture()
                    .minusHours(BusinessRules.AGENCY_HOLD_HOURS_BEFORE_DEPARTURE);
            if (!holdLimit.isAfter(now)) {
                return fail("Agency holds are not allowed within "
                        + BusinessRules.AGENCY_HOLD_HOURS_BEFORE_DEPARTURE
                        + " hours of departure (BR-06)");
            }
            Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
            if (agency != null && agency.findBooking(request.getAgencyRef()) != null) {
                return fail("Duplicate agencyRef: " + request.getAgencyRef());
            }
            return true;
        }

        if (request.getType() == Type.ISSUE) {
            Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
            Booking booking = agency == null ? null : agency.findBooking(request.getAgencyRef());
            if (booking == null) {
                return fail("No reservation found for agencyRef: " + request.getAgencyRef());
            }
            if (booking.getStatus() != BookingStatus.HELD) {
                return fail("Booking " + booking.getCode() + " is not HELD (status: " + booking.getStatus() + ")");
            }
            if (booking.isExpired(now)) {
                return fail("Hold expired for agencyRef: " + request.getAgencyRef());
            }
            Sailing sailing = booking.getSailing();
            if (sailing.getStatus() == SailingStatus.CANCELLED) {
                return fail("Sailing " + sailing.getId() + " has been cancelled");
            }
            boolean hasVehicles = !request.getIssueVehicles().isEmpty();
            if (!sailing.salesOpen(now, hasVehicles)) {
                return fail("Sales are closed for sailing " + sailing.getId());
            }
            return true;
        }

        return true;
    }

    @Override
    protected String failMessage() {
        return lastFailMessage;
    }

    private boolean fail(String message) {
        this.lastFailMessage = message;
        return false;
    }
}
