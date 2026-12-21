package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.booking.Booking;

/**
 * [Lab 7 — DAO] Διεπαφή DAO για την οντότητα Booking: αντίστοιχη της {@code lab.af.dao.dao.RecipeDAO}.
 * Κλειδί: κωδικός κράτησης.
 */
public interface BookingDAO {

    /** Φορτώνει όλες τις αποθηκευμένες κρατήσεις. */
    List<Booking> loadBookings();

    // [Lab 7 — DAO] Αντίστοιχη της loadRecipe(code) από τη διαφάνεια 20· στον πλήρη κώδικα η αναζήτηση γίνεται στο RecipeManager.getRecipe
    /** Φορτώνει την κράτηση με τον δοθέντα κωδικό. */
    Booking loadBooking(String code);

    /** Αποθηκεύει ή ενημερώνει μια κράτηση. */
    boolean storeBooking(Booking booking);

    /**
     * Μόνο για διόρθωση δεδομένων. Η ακύρωση μιας κράτησης αποτελεί μετάβαση κατάστασης του Booking,
     * όχι διαγραφή, και οι οικονομικές συναλλαγές δεν διαγράφονται ποτέ (NFR-09).
     */
    boolean deleteBooking(String code);
}
