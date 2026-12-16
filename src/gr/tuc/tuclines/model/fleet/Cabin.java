package gr.tuc.tuclines.model.fleet;

import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * «entity» Cabin — ship cabin (THESEIS.DAT). It is sold only as a whole (BR-03).
 * It is created only by {@link Ship#addCabin(String, int)} (composition).
 */
public class Cabin {

    private final Ship ship;
    private final String number;
    private final int beds;

    Cabin(Ship ship, String number, int beds) {
        if (beds != 2 && beds != 4) {
            throw new IllegalArgumentException("Cabins have 2 or 4 beds");
        }
        this.ship = Objects.requireNonNull(ship, "ship");
        this.number = Objects.requireNonNull(number, "number");
        this.beds = beds;
    }

    /** Do {@code passengers} passengers fit? (FR-BK-08) */
    public boolean fits(int passengers) {
        return passengers > 0 && passengers <= beds;
    }

    /**
     * Is it free on the sailing? Taken = a passenger of a Held or Paid booking stays in it
     * (a passenger whose ticket was cancelled no longer does).
     */
    public boolean isAvailable(Sailing sailing) {
        return sailing.getBookings().stream()
                .filter(Booking::holdsCapacity)
                .flatMap(b -> b.getActivePassengers().stream())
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
        return "Cabin " + number + " (" + beds + " beds)";
    }
}
