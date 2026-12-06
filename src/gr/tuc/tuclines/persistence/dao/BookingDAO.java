package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 6 — DAO] DAO interface for Booking: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: booking code.
 */
public interface BookingDAO {

    List<Booking> loadBookings();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    Booking loadBooking(String code);

    boolean storeBooking(Booking booking);

    /**
     * Only for correcting data. Cancelling a booking is a state transition of Booking,
     * not a delete, and financial transactions are never deleted (NFR-09).
     */
    boolean deleteBooking(String code);
}
