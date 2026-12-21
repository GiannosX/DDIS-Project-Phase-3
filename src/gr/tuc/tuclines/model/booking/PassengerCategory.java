package gr.tuc.tuclines.model.booking;

import java.util.List;
import java.util.Objects;

/**
 * «entity» PassengerCategory — κατηγορία έκπτωσης επιβάτη (BR-01). Τα ονόματα ταυτίζονται με
 * το πεδίο discountCategory του Agency Service.
 */
public class PassengerCategory {

    public static final PassengerCategory NONE = new PassengerCategory("NONE", 0.00, false);
    public static final PassengerCategory INFANT = new PassengerCategory("INFANT", 1.00, false);
    public static final PassengerCategory CHILD = new PassengerCategory("CHILD", 0.50, true);
    public static final PassengerCategory STUDENT = new PassengerCategory("STUDENT", 0.25, true);
    public static final PassengerCategory RESIDENT = new PassengerCategory("RESIDENT", 0.30, true);
    public static final PassengerCategory LARGE_FAMILY = new PassengerCategory("LARGE_FAMILY", 0.50, true);
    public static final PassengerCategory DISABLED = new PassengerCategory("DISABLED", 0.50, true);
    public static final PassengerCategory DISABLED_COMPANION = new PassengerCategory("DISABLED_COMPANION", 0.50, false);

    private static final List<PassengerCategory> DEFAULTS = List.of(
            NONE, INFANT, CHILD, STUDENT, RESIDENT, LARGE_FAMILY, DISABLED, DISABLED_COMPANION);

    private final String name;
    private double discountRate;
    private boolean requiresDocument;

    /** Constructor κατηγορίας επιβάτη με ποσοστό έκπτωσης και απαίτηση δικαιολογητικού. */
    public PassengerCategory(String name, double discountRate, boolean requiresDocument) {
        this.name = Objects.requireNonNull(name, "name");
        setDiscountRate(discountRate);
        this.requiresDocument = requiresDocument;
    }

    /** Επιστρέφει τη λίστα των προκαθορισμένων κατηγοριών επιβάτη. */
    public static List<PassengerCategory> defaults() {
        return DEFAULTS;
    }

    /** Αναζήτηση βάσει του ονόματος του Agency Service, π.χ. "RESIDENT". Άγνωστο όνομα -> IllegalArgumentException. */
    public static PassengerCategory byName(String name) {
        return DEFAULTS.stream()
                .filter(c -> c.name.equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown passenger category: " + name));
    }

    /** Η φοιτητική έκπτωση ισχύει μόνο για κατάστρωμα (DECK) και αεροπορικές θέσεις (SEAT) (BR-01). */
    public boolean appliesToSeat(SeatCategory seat) {
        if (isStudent()) {
            return seat == SeatCategory.DECK || seat == SeatCategory.SEAT;
        }
        return true;
    }

    // Βοηθητικές μέθοδοι ελέγχου κατηγορίας, getters και setters
    public boolean isInfant() { return "INFANT".equals(name); }
    public boolean isStudent() { return "STUDENT".equals(name); }
    public boolean isResident() { return "RESIDENT".equals(name); }

    public String getName() { return name; }
    public double getDiscountRate() { return discountRate; }
    public boolean isRequiresDocument() { return requiresDocument; }
    public void setRequiresDocument(boolean requiresDocument) { this.requiresDocument = requiresDocument; }

    /** Ορίζει το ποσοστό έκπτωσης (0–1) με έλεγχο εγκυρότητας. */
    public final void setDiscountRate(double discountRate) {
        if (discountRate < 0 || discountRate > 1) {
            throw new IllegalArgumentException("The discount rate is 0-1");
        }
        this.discountRate = discountRate;
    }

    @Override
    public String toString() {
        return name;
    }
}
