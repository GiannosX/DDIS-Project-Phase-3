package gr.tuc.tuclines.model.policy;

/**
 * Σταθεροί επιχειρησιακοί κανόνες της αναφοράς (BR-01..BR-07) τους οποίους ΔΕΝ ρυθμίζει ο διαχειριστής.
 * Τα ρυθμιζόμενα όρια βρίσκονται στην κλάση {@link OperatingPolicy}.
 */
public final class BusinessRules {

    private BusinessRules() {
    }

    /** Πάγιο τέλος έκδοσης ανά εισιτήριο (FR-BK-03, BR-04). Τα βρέφη δεν το πληρώνουν (BR-01). */
    public static final double TICKET_FEE = 1.50;

    /** 1-9 επιβάτες ανά κράτηση (BR-03, FR-BK-06). */
    public static final int MAX_PASSENGERS_PER_BOOKING = 9;

    /** Το Check-in ανοίγει 3 ώρες πριν από τον απόπλου (BR-07, FR-CHK-01). */
    public static final int CHECK_IN_OPENS_HOURS_BEFORE = 3;

    /** Οι πωλήσεις/check-in επιβατών κλείνουν 30 λεπτά πριν από τον απόπλου (FR-CHK-03). */
    public static final int PASSENGER_SALES_CLOSE_MINUTES = 30;

    /** Οι πωλήσεις/check-in οχημάτων κλείνουν 1 ώρα πριν από τον απόπλου (FR-CHK-04). */
    public static final int VEHICLE_SALES_CLOSE_MINUTES = 60;

    /** Διάρκεια δέσμευσης πρακτορείου: 24 ώρες μετά την κράτηση (BR-06). */
    public static final int AGENCY_HOLD_HOURS = 24;

    /** ... αλλά το αργότερο έως 6 ώρες πριν από την αναχώρηση (BR-06). */
    public static final int AGENCY_HOLD_HOURS_BEFORE_DEPARTURE = 6;

    /** Ποσοστά επιστροφής ναύλου όταν ακυρώνει ο πελάτης (BR-04, παραδοχή ενότητας 2). */
    public static final double REFUND_MORE_THAN_7_DAYS = 0.90;
    public static final double REFUND_7_DAYS_TO_24_HOURS = 0.50;
    public static final double REFUND_LESS_THAN_24_HOURS = 0.0;

    /** Όριο πίστωσης πρακτορείου (BR-06). */
    public static final double MIN_AGENCY_CREDIT_LIMIT = 5_000;
    public static final double MAX_AGENCY_CREDIT_LIMIT = 20_000;

    /** Στρογγυλοποιεί ποσά σε λεπτά του ευρώ (2 δεκαδικά ψηφία). */
    public static double round2(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }
}
