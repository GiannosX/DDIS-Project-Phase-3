package gr.tuc.tuclines.persistence.memory;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.persistence.dao.BookingDAO;

class InMemoryBookingDAO extends InMemoryDAO<Booking, String> implements BookingDAO {

    InMemoryBookingDAO() {
        super(Booking::getCode);
    }
}
