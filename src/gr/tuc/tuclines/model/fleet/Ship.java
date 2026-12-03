package gr.tuc.tuclines.model.fleet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.schedule.Sailing;

/** «entity» Ship — πλοίο και χωρητικότητες ανά κατηγορία (PLOIA.DAT, FR-ADM-05). */
public class Ship {

    /** ΠΡΟΣΘΗΚΗ (όχι στο diagram): shipCode, π.χ. "KYD". Το χρησιμοποιούν οι υπηρεσίες και τα αρχεία .DAT. */
    private final String code;
    private String name;
    private int deckSeats;
    private int numberedSeats;
    private int carSpaces;
    private int motorcycleSpaces;
    private int truckSpaces;
    /** Ειδικό όριο ακύρωσης σε Bf (π.χ. 7 για την «Αράδαινα»). 0 = κανένα ειδικό όριο (BR-05). */
    private int cancelBeaufortLimit;

    /** Ship 1 ◆— has — 0..* Cabin (σύνθεση) */
    private final List<Cabin> cabins = new ArrayList<>();

    public Ship(String code, String name, int deckSeats, int numberedSeats,
                int carSpaces, int motorcycleSpaces, int truckSpaces, int cancelBeaufortLimit) {
        this.code = Objects.requireNonNull(code, "code");
        this.name = Objects.requireNonNull(name, "name");
        setCapacity(deckSeats, numberedSeats, carSpaces, motorcycleSpaces, truckSpaces);
        setCancelBeaufortLimit(cancelBeaufortLimit);
    }

    public Cabin addCabin(String number, int beds) {
        boolean exists = cabins.stream().anyMatch(c -> c.getNumber().equals(number));
        if (exists) {
            throw new IllegalArgumentException("Υπάρχει ήδη καμπίνα " + number + " στο " + name);
        }
        Cabin cabin = new Cabin(this, number, beds);
        cabins.add(cabin);
        return cabin;
    }

    public int cabinCount() {
        return cabins.size();
    }

    public int cabinCount(SeatCategory category) {
        return (int) cabins.stream().filter(c -> c.category() == category).count();
    }

    public int capacity(SeatCategory category) {
        switch (category) {
            case DECK: return deckSeats;
            case SEAT: return numberedSeats;
            default:   return cabinCount(category);
        }
    }

    public int capacity(VehicleType type) {
        switch (type) {
            case CAR:  return carSpaces;
            case MOTO: return motorcycleSpaces;
            default:   return truckSpaces;
        }
    }

    /** Χωρούν οι υπάρχουσες κρατήσεις του δρομολογίου σε αυτό το πλοίο; (FR-ADM-02, BR-07) */
    public boolean fitsBookings(Sailing sailing) {
        for (SeatCategory c : SeatCategory.values()) {
            if (sailing.bookedUnits(c) > capacity(c)) {
                return false;
            }
        }
        for (VehicleType t : VehicleType.values()) {
            if (sailing.bookedUnits(t) > capacity(t)) {
                return false;
            }
        }
        return true;
    }

    public boolean hasCancelBeaufortLimit() {
        return cancelBeaufortLimit > 0;
    }

    public final void setCapacity(int deckSeats, int numberedSeats, int carSpaces, int motorcycleSpaces, int truckSpaces) {
        if (deckSeats < 0 || numberedSeats < 0 || carSpaces < 0 || motorcycleSpaces < 0 || truckSpaces < 0) {
            throw new IllegalArgumentException("Οι χωρητικότητες δεν μπορεί να είναι αρνητικές");
        }
        this.deckSeats = deckSeats;
        this.numberedSeats = numberedSeats;
        this.carSpaces = carSpaces;
        this.motorcycleSpaces = motorcycleSpaces;
        this.truckSpaces = truckSpaces;
    }

    public final void setCancelBeaufortLimit(int cancelBeaufortLimit) {
        if (cancelBeaufortLimit < 0 || cancelBeaufortLimit > 12) {
            throw new IllegalArgumentException("Η κλίμακα Beaufort είναι 0–12 (0 = κανένα όριο)");
        }
        this.cancelBeaufortLimit = cancelBeaufortLimit;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public int getDeckSeats() { return deckSeats; }
    public int getNumberedSeats() { return numberedSeats; }
    public int getCarSpaces() { return carSpaces; }
    public int getMotorcycleSpaces() { return motorcycleSpaces; }
    public int getTruckSpaces() { return truckSpaces; }
    public int getCancelBeaufortLimit() { return cancelBeaufortLimit; }
    public List<Cabin> getCabins() { return Collections.unmodifiableList(cabins); }

    @Override
    public String toString() {
        return code + " (" + name + ")";
    }
}
