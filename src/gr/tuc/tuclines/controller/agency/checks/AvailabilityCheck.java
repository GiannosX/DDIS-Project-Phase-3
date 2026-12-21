package gr.tuc.tuclines.controller.agency.checks;

import java.util.EnumMap;
import java.util.Map;

import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.AccommodationItem;
import gr.tuc.tuclines.model.agency.AgencyRequest.Type;
import gr.tuc.tuclines.model.agency.AgencyRequest.VehicleItem;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/**
 * [Lab 8 — CoR ConcreteHandler] Υπάρχει διαθεσιμότητα στις κατηγορίες του αιτήματος; (NFR-07, BR-03)
 * [Lab 7 — DAO] Ανακτά το δρομολόγιο μέσω {@link SailingDAO}.
 */
public class AvailabilityCheck extends BaseCheck {

    private final SailingDAO sailingDAO;
    private String lastFailMessage = "Insufficient availability";

    /** Προεπιλεγμένος constructor με {@link SailingDAO} από το {@link DAOFactory}. */
    public AvailabilityCheck() {
        this(DAOFactory.getDAOFactory().getSailingDAO());
    }

    /** Δημιουργεί έλεγχο διαθεσιμότητας με ρητό {@link SailingDAO}. */
    public AvailabilityCheck(SailingDAO sailingDAO) {
        this.sailingDAO = sailingDAO;
    }

    /** Ελέγχει τη διαθεσιμότητα θέσεων, καμπινών και χώρων οχημάτων για αιτήματα RESERVE. */
    @Override
    protected boolean apply(AgencyRequest request) {
        if (request.getType() != Type.RESERVE) {
            return true;
        }
        Sailing sailing = SailingCheck.resolveSailing(sailingDAO, request);
        if (sailing == null) {
            return fail("Unknown sailing: " + request.getSailingId());
        }
        if (request.getAccommodations().isEmpty()) {
            return fail("At least one accommodation item is required");
        }
        if (request.getInfantsWithoutSeat() < 0) {
            return fail("Invalid infantsWithoutSeat: " + request.getInfantsWithoutSeat());
        }

        Map<SeatCategory, Integer> requestedSeats = new EnumMap<>(SeatCategory.class);
        int seatedPassengers = 0;

        for (AccommodationItem item : request.getAccommodations()) {
            SeatCategory cat = item.getCategory();
            if (cat == null) {
                return fail("Unknown seat category: " + item.getRawCategory());
            }
            if (item.getQuantity() <= 0) {
                return fail("Accommodation quantity must be positive for " + cat);
            }
            if (cat.isCabin()) {
                int occ = item.getOccupantsPerCabin() != null ? item.getOccupantsPerCabin() : cat.beds();
                if (occ <= 0 || occ > cat.beds()) {
                    return fail("Invalid occupantsPerCabin (" + occ + ") for " + cat + " (max " + cat.beds() + ")");
                }
                seatedPassengers += item.getQuantity() * occ;
            } else {
                seatedPassengers += item.getQuantity();
            }
            requestedSeats.merge(cat, item.getQuantity(), Integer::sum);
        }

        int totalPassengers = seatedPassengers + request.getInfantsWithoutSeat();
        if (totalPassengers < 1 || totalPassengers > BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            return fail("Total passengers (" + totalPassengers + ") must be between 1 and "
                    + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " (BR-03)");
        }

        for (Map.Entry<SeatCategory, Integer> entry : requestedSeats.entrySet()) {
            SeatCategory cat = entry.getKey();
            int needed = entry.getValue();
            int available = sailing.availableSeats(cat);
            if (available < needed) {
                return fail("Insufficient availability for " + cat
                        + ": requested " + needed + ", available " + available);
            }
        }

        Map<VehicleType, Integer> requestedVehicles = new EnumMap<>(VehicleType.class);
        int totalVehicles = 0;
        for (VehicleItem item : request.getVehicles()) {
            VehicleType vt = item.getCategory();
            if (vt == null) {
                return fail("Unknown vehicle category: " + item.getRawCategory());
            }
            if (item.getQuantity() <= 0) {
                return fail("Vehicle quantity must be positive for " + vt);
            }
            requestedVehicles.merge(vt, item.getQuantity(), Integer::sum);
            totalVehicles += item.getQuantity();
        }

        if (totalVehicles > seatedPassengers) {
            return fail("Vehicles (" + totalVehicles + ") exceed non-infant passengers (" + seatedPassengers + ") (BR-03)");
        }

        for (Map.Entry<VehicleType, Integer> entry : requestedVehicles.entrySet()) {
            VehicleType vt = entry.getKey();
            int needed = entry.getValue();
            int available = sailing.availableSpaces(vt);
            if (available < needed) {
                return fail("Insufficient vehicle space for " + vt
                        + ": requested " + needed + ", available " + available);
            }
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
