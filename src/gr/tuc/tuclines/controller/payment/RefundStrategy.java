package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.policy.BusinessRules;

/**
 * «control» [Lab 8 — Strategy] Όπως η {@code fees.FeeStrategy}: καθορίζει το ποσό επιστροφής
 * όταν ακυρώνεται μια κράτηση (BR-04, BR-05, FR-PAY-02..04). Η {@link RefundStrategyFactory} επιλέγει τη στρατηγική.
 * <p>
 * Οι κανόνες επιστροφής υπάρχουν μόνο στις δύο στρατηγικές. Ο PaymentController τις χρησιμοποιεί για
 * ολόκληρη κράτηση, ενώ ο AgencyRequestProcessor και για μεμονωμένα εισιτήρια (μερική ακύρωση CANCEL, FR-AGN-04).
 */
public interface RefundStrategy {

    /** Το επιστρεφόμενο τμήμα του ναύλου {@code fare} (μετά τις εκπτώσεις, χωρίς το τέλος), για ακύρωση τη στιγμή {@code now}. */
    double refundFare(Booking booking, double fare, LocalDateTime now);

    /** Το επιστρεφόμενο τμήμα του τέλους {@code fee}. */
    double refundFee(double fee);

    /**
     * Η επιστροφή χρημάτων για ολόκληρη την κράτηση. Υπολογίζονται μόνο τα εισιτήρια που δεν έχουν
     * ακυρωθεί ακόμη, ώστε κανένα εισιτήριο να μην αποζημιώνεται διπλά. Κράτηση που δεν πληρώθηκε δεν έχει επιστροφή.
     */
    default double calculateRefund(Booking booking, LocalDateTime now) {
        if (booking.getStatus() != BookingStatus.PAID) {
            return 0.0;
        }
        double fees = booking.activeFees();
        double fare = booking.activeAmount() - fees;
        return BusinessRules.round2(refundFare(booking, fare, now) + refundFee(fees));
    }
}
