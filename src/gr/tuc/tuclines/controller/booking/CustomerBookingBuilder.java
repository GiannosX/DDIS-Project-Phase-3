package gr.tuc.tuclines.controller.booking;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.users.Customer;

/**
 * «control» [Lab 9 — Builder] ConcreteBuilder, αντίστοιχος του {@code task.ThreadTaskBuilder}: κατασκευάζει
 * κράτηση του web site ή του εκδοτηρίου, με προσωρινή δέσμευση 15 λεπτών (FR-BK-05..08, BR-03).
 * Καλέστε πρώτα την {@link #forCustomer}: οι setters της {@link BookingBuilder} επιστρέφουν τον βασικό τύπο.
 */
public class CustomerBookingBuilder extends BookingBuilder {

    private Customer customer;
    private SalesChannel salesChannel = SalesChannel.WEB;

    /** Ορίζει τον πελάτη (null για πώληση σε εκδοτήριο χωρίς λογαριασμό) και το κανάλι πώλησης. */
    public CustomerBookingBuilder forCustomer(Customer customer, SalesChannel channel) {
        this.customer = customer;
        this.salesChannel = channel;
        return this;
    }

    /** Δημιουργεί την HELD κράτηση πελάτη επικυρώνοντας το όριο επιβατών (BR-03). */
    @Override
    public Booking build() {
        requireSailing();
        if (passengers.isEmpty() || passengers.size() > BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalStateException(
                    "Η κράτηση πρέπει να έχει 1 έως " + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " επιβάτες (BR-03)");
        }
        Booking booking = Booking.forCustomer(bookingCode(), sailing, customer, salesChannel, timestamp());
        return addParts(booking);
    }
}
