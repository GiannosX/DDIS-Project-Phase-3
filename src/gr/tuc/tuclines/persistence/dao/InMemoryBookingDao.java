package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemoryBookingDao implements BookingDAO {

    /** In-memory αποθήκη κρατήσεων με κλειδί τον κωδικό κράτησης. */
    private Map<String, Booking> bookingStore;

    /** Δημιουργεί το DAO κρατήσεων πάνω στο καθορισμένο {@code Map}. */
    public InMemoryBookingDao(Map<String, Booking> bookingStore) {
        this.bookingStore = bookingStore;
    }

    // Μέθοδοι CRUD του interface BookingDAO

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
