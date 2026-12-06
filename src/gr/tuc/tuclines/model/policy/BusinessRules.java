package gr.tuc.tuclines.model.policy;

/**
 * Fixed rules of the Report (BR-01..BR-07) that the administrator does NOT set.
 * The adjustable limits are in {@link OperatingPolicy}.
 */
public final class BusinessRules {

    private BusinessRules() {
    }

    /** Fixed fee per ticket (FR-BK-03, BR-04). Infants do not pay it (BR-01). */
    public static final double TICKET_FEE = 1.50;

    /** 1-9 passengers per booking (BR-03, FR-BK-06). */
    public static final int MAX_PASSENGERS_PER_BOOKING = 9;

    /** Check-in opens 3 hours before (BR-07, FR-CHK-01). */
    public static final int CHECK_IN_OPENS_HOURS_BEFORE = 3;

    /** Passenger sales/check-in close 30 minutes before (FR-CHK-03). */
    public static final int PASSENGER_SALES_CLOSE_MINUTES = 30;

    /** Vehicle sales/check-in close 1 hour before (FR-CHK-04). */
    public static final int VEHICLE_SALES_CLOSE_MINUTES = 60;

    /** Agency hold: 24 hours after the booking (BR-06). */
    public static final int AGENCY_HOLD_HOURS = 24;

    /** ... but at most until 6 hours before departure (BR-06). */
    public static final int AGENCY_HOLD_HOURS_BEFORE_DEPARTURE = 6;

    /** Fare refund rates when the customer cancels (BR-04, assumption of section 2). */
    public static final double REFUND_MORE_THAN_7_DAYS = 0.90;
    public static final double REFUND_7_DAYS_TO_24_HOURS = 0.50;
    public static final double REFUND_LESS_THAN_24_HOURS = 0.0;

    /** Agency credit limit (BR-06). */
    public static final double MIN_AGENCY_CREDIT_LIMIT = 5_000;
    public static final double MAX_AGENCY_CREDIT_LIMIT = 20_000;

    /** Rounds amounts to euro cents. */
    public static double round2(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }
}
