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

    /** ΠΡΟΣΘΗΚΗ (δεν υπάρχει στο διάγραμμα): shipCode, π.χ. "KYD". Χρησιμοποιείται από τις υπηρεσίες και τα αρχεία .DAT. */
    private final String code;
    private String name;
    private int deckSeats;
    private int numberedSeats;
    private int carSpaces;
    private int motorcycleSpaces;
    private int truckSpaces;
    /** Ειδικό όριο ακύρωσης σε Bf (π.χ. 7 για το πλοίο Αράδαινα). 0 = χωρίς ειδικό όριο (BR-05). */
    private int cancelBeaufortLimit;

    /** Συσχέτιση: Ship 1 ◆— διαθέτει — 0..* Cabin (σύνθεση) */
    private final List<Cabin> cabins = new ArrayList<>();

    /** Δημιουργεί πλοίο με κωδικό, όνομα, χωρητικότητες και όριο Beaufort ακύρωσης. */
    public Ship(String code, String name, int deckSeats, int numberedSeats,
                int carSpaces, int motorcycleSpaces, int truckSpaces, int cancelBeaufortLimit) {
        this.code = Objects.requireNonNull(code, "code");
        this.name = Objects.requireNonNull(name, "name");
        setCapacity(deckSeats, numberedSeats, carSpaces, motorcycleSpaces, truckSpaces);
        setCancelBeaufortLimit(cancelBeaufortLimit);
    }

    /** Προσθέτει νέα καμπίνα (2 ή 4 κλινών) στο πλοίο. */
    public Cabin addCabin(String number, int beds) {
        boolean exists = cabins.stream().anyMatch(c -> c.getNumber().equals(number));
        if (exists) {
            throw new IllegalArgumentException("Cabin " + number + " already exists on " + name);
        }
        Cabin cabin = new Cabin(this, number, beds);
        cabins.add(cabin);
        return cabin;
    }

    /** Επιστρέφει τον συνολικό αριθμό καμπινών του πλοίου. */
    public int cabinCount() {
        return cabins.size();
    }

    /** Επιστρέφει τον αριθμό καμπινών για τη συγκεκριμένη {@link SeatCategory}. */
    public int cabinCount(SeatCategory category) {
        return (int) cabins.stream().filter(c -> c.category() == category).count();
    }

    /** Επιστρέφει τη χωρητικότητα του πλοίου για τη συγκεκριμένη κατηγορία θέσης/καμπίνας. */
    public int capacity(SeatCategory category) {
        switch (category) {
            case DECK: return deckSeats;
            case SEAT: return numberedSeats;
            default:   return cabinCount(category);
        }
    }

    /** Επιστρέφει τη χωρητικότητα του πλοίου για τον συγκεκριμένο τύπο οχήματος. */
    public int capacity(VehicleType type) {
        switch (type) {
            case CAR:  return carSpaces;
            case MOTO: return motorcycleSpaces;
            default:   return truckSpaces;
        }
    }

    /** Ελέγχει αν οι υπάρχουσες κρατήσεις του δρομολογίου χωρούν σε αυτό το πλοίο (FR-ADM-02, BR-07). */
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

    /** Επιστρέφει true αν το πλοίο έχει ειδικό όριο Beaufort ακύρωσης. */
    public boolean hasCancelBeaufortLimit() {
        return cancelBeaufortLimit > 0;
    }

    /** Ενημερώνει τις χωρητικότητες επιβατών και οχημάτων του πλοίου. */
    public final void setCapacity(int deckSeats, int numberedSeats, int carSpaces, int motorcycleSpaces, int truckSpaces) {
        if (deckSeats < 0 || numberedSeats < 0 || carSpaces < 0 || motorcycleSpaces < 0 || truckSpaces < 0) {
            throw new IllegalArgumentException("Capacities cannot be negative");
        }
        this.deckSeats = deckSeats;
        this.numberedSeats = numberedSeats;
        this.carSpaces = carSpaces;
        this.motorcycleSpaces = motorcycleSpaces;
        this.truckSpaces = truckSpaces;
    }

    /** Ορίζει το ειδικό όριο ανέμου σε κλίμακα Beaufort (0-12, όπου 0 = χωρίς όριο). */
    public final void setCancelBeaufortLimit(int cancelBeaufortLimit) {
        if (cancelBeaufortLimit < 0 || cancelBeaufortLimit > 12) {
            throw new IllegalArgumentException("The Beaufort scale is 0-12 (0 = no limit)");
        }
        this.cancelBeaufortLimit = cancelBeaufortLimit;
    }

    // Getters και setters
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
