package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemoryBookingDao implements BookingDAO {

    private Map<String, Booking> bookingStore;

    public InMemoryBookingDao(Map<String, Booking> bookingStore) {
        this.bookingStore = bookingStore;
    }

    @Override
    public List<Booking> loadBookings() {
        List<Booking> r = new LinkedList<Booking>();
        for (Booking booking : bookingStore.values()) {
            r.add(booking);
        }
        return r;
    }

    @Override
    public Booking loadBooking(String code) {
        return bookingStore.get(code);
    }

    @Override
    public boolean storeBooking(Booking booking) {
        bookingStore.put(booking.getCode(), booking);
        return true;
    }

    @Override
    public boolean deleteBooking(String code) {
        if (bookingStore.containsKey(code)) {
            bookingStore.remove(code);
            System.out.println("Booking " + code + " deleted.");
            return true;
        } else {
            System.out.println("Could not find booking " + code + " to delete.");
            return false;
        }
    }
}
