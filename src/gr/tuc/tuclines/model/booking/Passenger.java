package gr.tuc.tuclines.model.booking;

import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.Season;

/** «entity» Passenger — επιβάτης μιας κράτησης (FR-BK-06). */
public class Passenger {

    private final String fullName;
    private final String idNumber;
    private final String discountDocNumber;
    private final SeatCategory seatCategory;
    private final boolean needsAssistance;
    private boolean boarded;

    /** Passenger 0..* — ανήκει σε — 1 PassengerCategory */
    private final PassengerCategory category;
    /** Passenger 0..* — διαμένει σε — 0..1 Cabin */
    private Cabin cabin;
    /** Booking 1 ◆— περιλαμβάνει — 1..* Passenger */
    private Booking booking;
    /** Vehicle 0..1 — οδηγείται από — 1 Passenger */
    private Vehicle drivenVehicle;

    /** Constructor επιβάτη με έλεγχο υποχρεωτικών στοιχείων ταυτοποίησης και δικαιολογητικών έκπτωσης. */
    public Passenger(String fullName, String idNumber, PassengerCategory category, SeatCategory seatCategory,
                     String discountDocNumber, boolean needsAssistance) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("A full name is required");
        }
        this.category = Objects.requireNonNull(category, "category");
        if (!category.isInfant() && (idNumber == null || idNumber.isBlank())) {
            throw new IllegalArgumentException("An ID card/passport number is required (FR-BK-06)");
        }
        if (category.isRequiresDocument() && (discountDocNumber == null || discountDocNumber.isBlank())) {
            throw new IllegalArgumentException("Category " + category + " needs a document number (FR-BK-02)");
        }
        this.fullName = fullName;
        this.idNumber = idNumber;
        this.seatCategory = Objects.requireNonNull(seatCategory, "seatCategory");
        this.discountDocNumber = discountDocNumber;
        this.needsAssistance = needsAssistance;
    }

    /** Τα βρέφη ταξιδεύουν χωρίς δική τους θέση (BR-01). */
    public boolean occupiesSeat() {
        return !category.isInfant();
    }

    /** Βασικός ναύλος πριν τις εκπτώσεις. */
    public double baseFare() {
        Sailing sailing = requireBooking().getSailing();
        Season season = Season.of(sailing.getScheduledDeparture().toLocalDate());
        return sailing.getRoute().findFare(FareCategory.of(seatCategory), season).getPrice();
    }

    /**
     * Ναύλος μετά τις εκπτώσεις, χωρίς το τέλος έκδοσης (BR-01, BR-02): ισχύει η μεγαλύτερη έκπτωση.
     * Εξαίρεση: ο μόνιμος κάτοικος (RESIDENT) λαμβάνει επιπλέον τον προωθητικό κωδικό επί του εναπομένοντος ποσού.
     */
    public double calculateFare() {
        Booking b = requireBooking();
        double base = baseFare();
        double rate = category.appliesToSeat(seatCategory) ? category.getDiscountRate() : 0.0;
        double withCategory = base * (1 - rate);

        PromoCode promo = b.getPromoCode();
        if (promo == null || !promo.isActive(b.getCreatedAt().toLocalDate()) || category.isInfant()) {
            return BusinessRules.round2(withCategory);
        }
        if (category.isResident()) {
            return BusinessRules.round2(promo.apply(withCategory));
        }
        return BusinessRules.round2(Math.min(withCategory, promo.apply(base)));
    }

    /** Τέλος 1.50 EUR ανά εισιτήριο. Τα βρέφη δεν το πληρώνουν (BR-01). */
    public double fee() {
        return occupiesSeat() ? BusinessRules.TICKET_FEE : 0.0;
    }

    /** Επιβίβαση στο λιμάνι (FR-CHK-02): μόνο για πληρωμένη κράτηση με ανοιχτό check-in. */
    public void checkIn() {
        Booking b = requireBooking();
        if (b.getStatus() != BookingStatus.PAID) {
            throw new IllegalStateException("Booking " + b.getCode() + " is not paid");
        }
        if (b.getSailing().getStatus() != SailingStatus.CHECK_IN_OPEN) {
            throw new IllegalStateException("Check-in is not open");
        }
        boarded = true;
    }

    /** Επιστρέφει true αν ο επιβάτης είναι οδηγός οχήματος στην κράτηση. */
    public boolean isDriver() {
        return drivenVehicle != null;
    }

    /** Αναθέτει ολόκληρη καμπίνα ως ενιαία μονάδα (FR-BK-08). */
    public void assignCabin(Cabin cabin) {
        Booking b = requireBooking();
        if (!seatCategory.isCabin() || cabin.category() != seatCategory) {
            throw new IllegalArgumentException("The cabin does not match the accommodation category " + seatCategory);
        }
        if (cabin.getShip() != b.getSailing().getShip()) {
            throw new IllegalArgumentException("The cabin belongs to another ship");
        }
        boolean takenByOther = !cabin.isAvailable(b.getSailing())
                && b.getPassengers().stream().noneMatch(p -> p.cabin == cabin);
        if (takenByOther) {
            throw new IllegalStateException(cabin + " is not available");
        }
        long occupants = b.getPassengers().stream().filter(p -> p.cabin == cabin && p.occupiesSeat()).count();
        if (occupiesSeat() && !cabin.fits((int) occupants + 1)) {
            throw new IllegalStateException(cabin + " is full");
        }
        this.cabin = cabin;
    }

    /**
     * [Lab 7 — DAO] Χρησιμοποιείται μόνο από το FsBookingDao: επαναφέρει την καμπίνα και την επιβίβαση όπως αποθηκεύτηκαν.
     * Ελέγχθηκαν όταν πραγματοποιήθηκαν, οπότε δεν ελέγχονται ξανά.
     */
    public void restore(Cabin cabin, boolean boarded) {
        this.cabin = cabin;
        this.boarded = boarded;
    }

    void attachTo(Booking booking) {
        if (this.booking != null && this.booking != booking) {
            throw new IllegalStateException("The passenger already belongs to another booking");
        }
        this.booking = booking;
    }

    /** Καλείται από το {@link Booking#clearContents()}: ο επιβάτης δεν ανήκει πλέον στην κράτηση. */
    void detach() {
        this.booking = null;
        this.cabin = null;
        this.drivenVehicle = null;
    }

    void setDrivenVehicle(Vehicle vehicle) {
        if (drivenVehicle != null && vehicle != null) {
            throw new IllegalStateException(fullName + " is already the driver of another vehicle (BR-03)");
        }
        this.drivenVehicle = vehicle;
    }

    private Booking requireBooking() {
        if (booking == null) {
            throw new IllegalStateException("The passenger has not been added to a booking");
        }
        return booking;
    }

    // Getters επιβάτη
    public String getFullName() { return fullName; }
    public String getIdNumber() { return idNumber; }
    public String getDiscountDocNumber() { return discountDocNumber; }
    public SeatCategory getSeatCategory() { return seatCategory; }
    public boolean isNeedsAssistance() { return needsAssistance; }
    public boolean isBoarded() { return boarded; }
    public PassengerCategory getCategory() { return category; }
    public Cabin getCabin() { return cabin; }
    public Booking getBooking() { return booking; }
    public Vehicle getDrivenVehicle() { return drivenVehicle; }

    @Override
    public String toString() {
        return fullName + " [" + category + ", " + seatCategory + "]";
    }
}
