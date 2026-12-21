package gr.tuc.tuclines.controller.booking;

import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «control» Ανάλυση κόστους: ναύλος, εκπτώσεις, τέλος (BR-01, BR-02, FR-BK-03).
 */
public class FareCalculator {

    /** Αναλυτική σύνοψη κόστους για εμφάνιση στο GUI (Οθόνη Σύνοψης - Πληρωμής). */
    public record Breakdown(double baseFare, double discount, double fees, double total) {}

    /** Υπολογίζει την αναλυτική σύνοψη κόστους (βασικός ναύλος, εκπτώσεις, τέλη, σύνολο) της κράτησης. */
    public Breakdown calculate(Booking booking) {
        Objects.requireNonNull(booking, "booking");

        double baseFare = 0.0;
        double netFare = 0.0;

        for (Passenger p : booking.getPassengers()) {
            baseFare += p.baseFare();
            netFare += p.calculateFare();
        }
        for (Vehicle v : booking.getVehicles()) {
            double vFare = v.calculateFare();
            baseFare += vFare;
            netFare += vFare;
        }

        double roundedBase = BusinessRules.round2(baseFare);
        double discount = BusinessRules.round2(Math.max(0.0, baseFare - netFare));
        double fees = booking.totalFees();
        double total = booking.calculateTotal();

        return new Breakdown(roundedBase, discount, fees, total);
    }

    /** Υπολογίζει το τελικό πληρωτέο σύνολο της κράτησης. */
    public double calculateTotal(Booking booking) {
        return Objects.requireNonNull(booking, "booking").calculateTotal();
    }
}