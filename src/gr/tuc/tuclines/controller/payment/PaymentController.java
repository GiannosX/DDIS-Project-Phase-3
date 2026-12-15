package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.integration.agency.AgencyService;
import gr.tuc.tuclines.integration.payment.PaymentProvider;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.TransactionType;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.BookingDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * «control» Χρεώσεις και επιστροφές μέσω PaymentProvider (FR-PAY-01..04, NFR-09).
 */
public class PaymentController {

    private final PaymentProvider paymentProvider;
    private final BookingDAO bookingDAO;
    private final AgencyDAO agencyDAO;
    private final RefundPolicy refundPolicy;
    private final AgencyService agencyService;             // προαιρετικό μέχρι να μπει το declareSale (Ρόλος 2)
    private final NotificationService notificationService; // προαιρετικό μέχρι να μπει το notify (Ρόλος 5)

    /** Default constructor για συμβατότητα με demos/tests (π.χ. ScheduleControllerDemo). */
    public PaymentController() {
        this(new PaymentProvider() {
            @Override
            public String charge(PaymentMethod method, double amount, String bookingCode) {
                System.out.println("[Stub PaymentProvider] charge " + amount + " for " + bookingCode);
                return "STUB-CHG-" + bookingCode;
            }

            @Override
            public String refund(PaymentMethod method, double amount, String bookingCode) {
                System.out.println("[Stub PaymentProvider] refund " + amount + " for " + bookingCode);
                return "STUB-REF-" + bookingCode;
            }
        }, DAOFactory.getDAOFactory(), null, null);
    }

    public PaymentController(PaymentProvider paymentProvider, DAOFactory daoFactory,
                             AgencyService agencyService, NotificationService notificationService) {
        this.paymentProvider = Objects.requireNonNull(paymentProvider, "paymentProvider");
        Objects.requireNonNull(daoFactory, "daoFactory");
        this.bookingDAO = daoFactory.getBookingDAO();
        this.agencyDAO = daoFactory.getAgencyDAO();
        this.refundPolicy = new RefundPolicy();
        this.agencyService = agencyService;
        this.notificationService = notificationService;
    }

    /** Συμβόλαιο (Ρόλος 5): Πληρωμή κράτησης πελάτη (FR-PAY-01, FR-BK-09). */
    public boolean pay(Booking booking, PaymentMethod method) {
        return pay(booking, method, LocalDateTime.now());
    }

    public boolean pay(Booking booking, PaymentMethod method, LocalDateTime now) {
        Objects.requireNonNull(booking, "booking");
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(now, "now");

        if (booking.getStatus() != BookingStatus.HELD) {
            throw new IllegalStateException("Η κράτηση " + booking.getCode() + " δεν είναι σε κατάσταση HELD");
        }
        if (booking.isExpired(now)) {
            booking.expire();
            bookingDAO.storeBooking(booking);
            return false;
        }
        if (!booking.getSailing().salesOpen(now, !booking.getVehicles().isEmpty())) {
            throw new IllegalStateException("Οι πωλήσεις έχουν κλείσει για το δρομολόγιο " + booking.getSailing().getId());
        }

        double amount = booking.calculateTotal();
        String providerRef = paymentProvider.charge(method, amount, booking.getCode());
        if (providerRef == null) {
            // Απόρριψη πληρωμής: η κράτηση μένει HELD όσο ισχύει η δέσμευση
            return false;
        }

        booking.confirmPayment(now);
        new FinancialTransaction(TransactionType.PAYMENT, amount, now,
                "Πληρωμή κράτησης " + booking.getCode(), providerRef, booking, null);
        bookingDAO.storeBooking(booking);

        // TODO (Ρόλος 2 - συμβόλαιο): if (agencyService != null) agencyService.declareSale(booking);
        // TODO (Ρόλος 5 - συμβόλαιο): if (notificationService != null) notificationService.notify(NotificationType.E_TICKET, booking, ...);
        return true;
    }

    /** FR-PAY-02 & FR-PAY-04: Ακύρωση κράτησης από τον πελάτη με άμεση επιστροφή χρημάτων. */
    public double cancelAndRefund(Booking booking, PaymentMethod method, LocalDateTime now) {
        Objects.requireNonNull(booking, "booking");
        Objects.requireNonNull(now, "now");

        double refundAmount = refundPolicy.calculateRefund(booking, now);
        booking.cancel();

        if (refundAmount > 0) {
            String ref = paymentProvider.refund(method, refundAmount, booking.getCode());
            new FinancialTransaction(TransactionType.REFUND, refundAmount, now,
                    "Επιστροφή λόγω ακύρωσης πελάτη (" + booking.getCode() + ")", ref, booking, null);
            // TODO (Ρόλος 5): notificationService.notify(NotificationType.REFUND, booking, ...);
        }

        bookingDAO.storeBooking(booking);
        return refundAmount;
    }

    /** Συμβόλαιο (Ρόλος 3): Αυτόματη πλήρης επιστροφή 100% + τέλος 1,50€ σε όλες τις κρατήσεις ακυρωμένου δρομολογίου (FR-PAY-03). */
    public List<FinancialTransaction> refundAll(Sailing sailing) {
        return refundAll(sailing, LocalDateTime.now());
    }

    public List<FinancialTransaction> refundAll(Sailing sailing, LocalDateTime now) {
        Objects.requireNonNull(sailing, "sailing");
        Objects.requireNonNull(now, "now");

        List<FinancialTransaction> transactions = new ArrayList<>();
        for (Booking b : sailing.getBookings()) {
            if (b.getStatus() == BookingStatus.PAID) {
                double refundAmount = RefundPolicy.FULL_REFUND.calculate(b, now);
                b.cancel();

                if (b.getAgency() != null) {
                    b.getAgency().credit(refundAmount);
                    agencyDAO.storeAgency(b.getAgency());
                    transactions.add(new FinancialTransaction(TransactionType.REFUND, refundAmount, now,
                            "Αυτόματη επιστροφή ακυρωμένου δρομολογίου " + sailing.getId(),
                            "AGENCY-REF-" + b.getCode(), b, b.getAgency()));
                } else {
                    String ref = paymentProvider.refund(null, refundAmount, b.getCode());
                    transactions.add(new FinancialTransaction(TransactionType.REFUND, refundAmount, now,
                            "Αυτόματη επιστροφή ακυρωμένου δρομολογίου " + sailing.getId(),
                            ref, b, null));
                }
                bookingDAO.storeBooking(b);
            } else if (b.getStatus() == BookingStatus.HELD) {
                b.cancel();
                bookingDAO.storeBooking(b);
            }
        }
        return transactions;
    }

    /** Συμβόλαιο (Ρόλος 2): Χρέωση πρακτορείου στο πιστωτικό του όριο (FR-AGN-03). */
    public boolean chargeAgency(Agency agency, double amount) {
        return chargeAgency(agency, null, amount, LocalDateTime.now());
    }

    public boolean chargeAgency(Agency agency, Booking booking, double amount, LocalDateTime now) {
        Objects.requireNonNull(agency, "agency");
        Objects.requireNonNull(now, "now");

        if (amount <= 0 || !agency.charge(amount)) {
            return false;
        }
        new FinancialTransaction(TransactionType.PAYMENT, amount, now,
                "Χρέωση πρακτορείου " + agency.getName(), null, booking, agency);
        agencyDAO.storeAgency(agency);
        return true;
    }

    /** Πίστωση πρακτορείου (π.χ. σε ακύρωση εισιτηρίου ή εξόφληση υπολοίπου, FR-AGN-04/05). */
    public void creditAgency(Agency agency, Booking booking, double amount, LocalDateTime now, String reason) {
        Objects.requireNonNull(agency, "agency");
        Objects.requireNonNull(now, "now");
        if (amount <= 0) {
            return;
        }
        agency.credit(amount);
        new FinancialTransaction(TransactionType.REFUND, amount, now, reason, null, booking, agency);
        agencyDAO.storeAgency(agency);
    }
}