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

    /** Passenger 0..* — belongs to — 1 PassengerCategory */
    private final PassengerCategory category;
    /** Passenger 0..* — stays in — 0..1 Cabin */
    private Cabin cabin;
    /** Booking 1 ◆— includes — 1..* Passenger */
    private Booking booking;
    /** Vehicle 0..1 — driven by — 1 Passenger */
    private Vehicle drivenVehicle;

    public Passenger(String fullName, String idNumber, PassengerCategory category, SeatCategory seatCategory,
                     String discountDocNumber, boolean needsAssistance) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Απαιτείται ονοματεπώνυμο");
        }
        this.category = Objects.requireNonNull(category, "category");
        if (!category.isInfant() && (idNumber == null || idNumber.isBlank())) {
            throw new IllegalArgumentException("Απαιτείται αριθμός ταυτότητας/διαβατηρίου (FR-BK-06)");
        }
        if (category.isRequiresDocument() && (discountDocNumber == null || discountDocNumber.isBlank())) {
            throw new IllegalArgumentException("Η κατηγορία " + category + " απαιτεί αριθμό δικαιολογητικού (FR-BK-02)");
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

    /** Ναύλος πριν τις εκπτώσεις. */
    public double baseFare() {
        Sailing sailing = requireBooking().getSailing();
        Season season = Season.of(sailing.getScheduledDeparture().toLocalDate());
        return sailing.getRoute().findFare(FareCategory.of(seatCategory), season).getPrice();
    }

    /**
     * Ναύλος μετά τις εκπτώσεις, χωρίς το τέλος (BR-01, BR-02): ισχύει η μεγαλύτερη
     * έκπτωση. Εξαίρεση: ο κάτοικος παίρνει και τον κωδικό προσφοράς επί του υπολοίπου.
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

    /** Τέλος 1,50 € ανά εισιτήριο. Τα βρέφη δεν το πληρώνουν (BR-01). */
    public double fee() {
        return occupiesSeat() ? BusinessRules.TICKET_FEE : 0.0;
    }

    /** Επιβίβαση στο λιμάνι (FR-CHK-02): μόνο για πληρωμένη κράτηση με ανοιχτό check-in. */
    public void checkIn() {
        Booking b = requireBooking();
        if (b.getStatus() != BookingStatus.PAID) {
            throw new IllegalStateException("Η κράτηση " + b.getCode() + " δεν είναι πληρωμένη");
        }
        if (b.getSailing().getStatus() != SailingStatus.CHECK_IN_OPEN) {
            throw new IllegalStateException("Το check-in δεν είναι ανοιχτό");
        }
        boarded = true;
    }

    public boolean isDriver() {
        return drivenVehicle != null;
    }

    /** Ανάθεση καμπίνας ως ολόκληρης μονάδας (FR-BK-08). */
    public void assignCabin(Cabin cabin) {
        Booking b = requireBooking();
        if (!seatCategory.isCabin() || cabin.category() != seatCategory) {
            throw new IllegalArgumentException("Η καμπίνα δεν ταιριάζει με την κατηγορία θέσης " + seatCategory);
        }
        if (cabin.getShip() != b.getSailing().getShip()) {
            throw new IllegalArgumentException("Η καμπίνα ανήκει σε άλλο πλοίο");
        }
        boolean takenByOther = !cabin.isAvailable(b.getSailing())
                && b.getPassengers().stream().noneMatch(p -> p.cabin == cabin);
        if (takenByOther) {
            throw new IllegalStateException(cabin + " δεν είναι διαθέσιμη");
        }
        long occupants = b.getPassengers().stream().filter(p -> p.cabin == cabin && p.occupiesSeat()).count();
        if (occupiesSeat() && !cabin.fits((int) occupants + 1)) {
            throw new IllegalStateException(cabin + " είναι γεμάτη");
        }
        this.cabin = cabin;
    }

    void attachTo(Booking booking) {
        if (this.booking != null && this.booking != booking) {
            throw new IllegalStateException("Ο επιβάτης ανήκει ήδη σε άλλη κράτηση");
        }
        this.booking = booking;
    }

    void setDrivenVehicle(Vehicle vehicle) {
        if (drivenVehicle != null && vehicle != null) {
            throw new IllegalStateException(fullName + " είναι ήδη οδηγός άλλου οχήματος (BR-03)");
        }
        this.drivenVehicle = vehicle;
    }

    private Booking requireBooking() {
        if (booking == null) {
            throw new IllegalStateException("Ο επιβάτης δεν έχει προστεθεί σε κράτηση");
        }
        return booking;
    }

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
