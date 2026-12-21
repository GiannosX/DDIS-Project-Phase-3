package gr.tuc.tuclines.model.fleet;

import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * «entity» Cabin — καμπίνα πλοίου (THESEIS.DAT). Πωλείται μόνο ολόκληρη (BR-03).
 * Δημιουργείται μόνο από τη μέθοδο {@link Ship#addCabin(String, int)} (σύνθεση).
 */
public class Cabin {

    private final Ship ship;
    private final String number;
    private final int beds;

    /** Δημιουργεί καμπίνα για το συγκεκριμένο {@link Ship} με 2 ή 4 κλίνες (package-private constructor). */
    Cabin(Ship ship, String number, int beds) {
        if (beds != 2 && beds != 4) {
            throw new IllegalArgumentException("Cabins have 2 or 4 beds");
        }
        this.ship = Objects.requireNonNull(ship, "ship");
        this.number = Objects.requireNonNull(number, "number");
        this.beds = beds;
    }

    /** Ελέγχει αν χωρούν {@code passengers} επιβάτες στην καμπίνα (FR-BK-08). */
    public boolean fits(int passengers) {
        return passengers > 0 && passengers <= beds;
    }

    /**
     * Ελέγχει αν η καμπίνα είναι ελεύθερη στο δρομολόγιο. Κατειλημμένη θεωρείται όταν
     * επιβάτης μιας κράτησης σε κατάσταση Held ή Paid διαμένει σε αυτήν
     * (επιβάτης του οποίου το εισιτήριο ακυρώθηκε δεν την καταλαμβάνει πλέον).
     */
    public boolean isAvailable(Sailing sailing) {
        return sailing.getBookings().stream()
                .filter(Booking::holdsCapacity)
                .flatMap(b -> b.getActivePassengers().stream())
                .noneMatch(p -> p.getCabin() == this);
    }

    /** Επιστρέφει την αντίστοιχη {@link SeatCategory} της καμπίνας (CABIN_2 ή CABIN_4). */
    public SeatCategory category() {
        return beds == 2 ? SeatCategory.CABIN_2 : SeatCategory.CABIN_4;
    }

    // Getters
    public Ship getShip() { return ship; }
    public String getNumber() { return number; }
    public int getBeds() { return beds; }

    @Override
    public String toString() {
        return "Cabin " + number + " (" + beds + " beds)";
    }
}
