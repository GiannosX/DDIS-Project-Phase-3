package gr.tuc.tuclines.model.policy;

/**
 * Σταθεροί κανόνες της Αναφοράς (BR-01..BR-07) που ΔΕΝ ρυθμίζει ο διαχειριστής.
 * Τα ρυθμιζόμενα όρια βρίσκονται στο {@link OperatingPolicy}.
 */
public final class BusinessRules {

    private BusinessRules() {
    }

    /** Πάγιο τέλος ανά εισιτήριο (FR-BK-03, BR-04). Τα βρέφη δεν το πληρώνουν (BR-01). */
    public static final double TICKET_FEE = 1.50;

    /** 1–9 επιβάτες ανά κράτηση (BR-03, FR-BK-06). */
    public static final int MAX_PASSENGERS_PER_BOOKING = 9;

    /** Το check-in ανοίγει 3 ώρες πριν (BR-07, FR-CHK-01). */
    public static final int CHECK_IN_OPENS_HOURS_BEFORE = 3;

    /** Κλείσιμο πωλήσεων/check-in επιβατών 30' πριν (FR-CHK-03). */
    public static final int PASSENGER_SALES_CLOSE_MINUTES = 30;

    /** Κλείσιμο πωλήσεων/check-in οχημάτων 1 ώρα πριν (FR-CHK-04). */
    public static final int VEHICLE_SALES_CLOSE_MINUTES = 60;

    /** Δέσμευση πρακτορείου: 24 ώρες μετά την κράτηση (BR-06). */
    public static final int AGENCY_HOLD_HOURS = 24;

    /** ... αλλά το πολύ έως 6 ώρες πριν την αναχώρηση (BR-06). */
    public static final int AGENCY_HOLD_HOURS_BEFORE_DEPARTURE = 6;

    /** Ποσοστά επιστροφής ναύλου σε ακύρωση από τον πελάτη (BR-04, παραδοχή ενότητας 2). */
    public static final double REFUND_MORE_THAN_7_DAYS = 0.90;
    public static final double REFUND_7_DAYS_TO_24_HOURS = 0.50;
    public static final double REFUND_LESS_THAN_24_HOURS = 0.0;

    /** Όριο πίστωσης πρακτορείων (BR-06). */
    public static final double MIN_AGENCY_CREDIT_LIMIT = 5_000;
    public static final double MAX_AGENCY_CREDIT_LIMIT = 20_000;

    /** Στρογγυλοποίηση ποσών σε λεπτά του ευρώ. */
    public static double round2(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }
}
