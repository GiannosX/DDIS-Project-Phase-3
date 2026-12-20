package gr.tuc.tuclines.model.fleet;

import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * «entity» Cabin — καμπίνα πλοίου (THESEIS.DAT). Διατίθεται μόνο ολόκληρη (BR-03).
 * Δημιουργείται μόνο από το {@link Ship#addCabin(String, int)} (σύνθεση).
 */
public class Cabin {

    private final Ship ship;
    private final String number;
    private final int beds;

    Cabin(Ship ship, String number, int beds) {
        if (beds != 2 && beds != 4) {
            throw new IllegalArgumentException("Οι καμπίνες είναι δίκλινες ή τετράκλινες");
        }
        this.ship = Objects.requireNonNull(ship, "ship");
        this.number = Objects.requireNonNull(number, "number");
        this.beds = beds;
    }

    /** Χωρούν {@code passengers} επιβάτες; (FR-BK-08) */
    public boolean fits(int passengers) {
        return passengers > 0 && passengers <= beds;
    }

    /** Είναι ελεύθερη στο δρομολόγιο; Πιασμένη = ανήκει σε κράτηση Held ή Paid. */
    public boolean isAvailable(Sailing sailing) {
        return sailing.getBookings().stream()
                .filter(Booking::holdsCapacity)
                .flatMap(b -> b.getPassengers().stream())
                .noneMatch(p -> p.getCabin() == this);
    }

    public SeatCategory category() {
        return beds == 2 ? SeatCategory.CABIN_2 : SeatCategory.CABIN_4;
    }

    public Ship getShip() { return ship; }
    public String getNumber() { return number; }
    public int getBeds() { return beds; }

    @Override
    public String toString() {
        return "Καμπίνα " + number + " (" + beds + " κλίνες)";
    }
}
