package gr.tuc.tuclines.controller.gui;

import gr.tuc.tuclines.model.booking.PassengerCategory;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.fleet.Cabin;

/**
 * Τα στοιχεία ενός επιβάτη όπως τα γράφει ο χρήστης στη BookingView. Το Passenger (entity)
 * φτιάχνεται μόνο όταν δημιουργηθεί η κράτηση, γιατί ανήκει σε αυτή (σύνθεση).
 */
public class PassengerData {

    /** Στοιχεία επιβάτη από τη φόρμα κράτησης. */
    public final String fullName;
    public final String idNumber;
    public final PassengerCategory category;
    public final SeatCategory seatCategory;
    public final String discountDocNumber;
    public final boolean needsAssistance;
    /** Μόνο για CABIN_2 / CABIN_4 (FR-BK-08), αλλιώς null. */
    public final Cabin cabin;

    /** Δημιουργεί ένα DTO με τα στοιχεία επιβάτη πριν την οριστική δημιουργία κράτησης. */
    public PassengerData(String fullName, String idNumber, PassengerCategory category, SeatCategory seatCategory,
                         String discountDocNumber, boolean needsAssistance, Cabin cabin) {
        this.fullName = fullName;
        this.idNumber = idNumber;
        this.category = category;
        this.seatCategory = seatCategory;
        this.discountDocNumber = discountDocNumber;
        this.needsAssistance = needsAssistance;
        this.cabin = cabin;
    }

    @Override
    public String toString() {
        String s = fullName + " – " + category + ", " + seatCategory;
        if (cabin != null) {
            s += " (καμπίνα " + cabin.getNumber() + ")";
        }
        return needsAssistance ? s + ", ΑμΕΑ/βοήθεια" : s;
    }
}
