package gr.tuc.tuclines.controller.booking;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.users.Customer;

/**
 * «control» [Lab 9 — Builder] ConcreteBuilder, like {@code task.ThreadTaskBuilder}: makes a booking
 * of the web site or the ticket office, held for 15 minutes (FR-BK-05..08, BR-03).
 * Call {@link #forCustomer} first: the setters of {@link BookingBuilder} return the base type.
 */
public class CustomerBookingBuilder extends BookingBuilder {

    private Customer customer;
    private SalesChannel salesChannel = SalesChannel.WEB;

    /** The customer (null for a ticket office sale without an account) and the sales channel. */
    public CustomerBookingBuilder forCustomer(Customer customer, SalesChannel channel) {
        this.customer = customer;
        this.salesChannel = channel;
        return this;
    }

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
