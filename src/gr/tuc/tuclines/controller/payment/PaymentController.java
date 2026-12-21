package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.integration.agency.AgencyService;
import gr.tuc.tuclines.integration.payment.PaymentProvider;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.TransactionType;
import gr.tuc.tuclines.model.policy.BusinessRules;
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
    private final AgencyService agencyService;             // προαιρετικό: null = δεν δηλώνονται πωλήσεις (π.χ. tests)
    private final NotificationService notificationService; // προαιρετικό: null = χωρίς ειδοποιήσεις (π.χ. tests)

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

    /** Αρχικοποιεί τον controller με τις εξαρτήσεις παρόχου πληρωμών, DAOFactory και υπηρεσιών. */
    public PaymentController(PaymentProvider paymentProvider, DAOFactory daoFactory,
                             AgencyService agencyService, NotificationService notificationService) {
        this.paymentProvider = Objects.requireNonNull(paymentProvider, "paymentProvider");
        Objects.requireNonNull(daoFactory, "daoFactory");
        this.bookingDAO = daoFactory.getBookingDAO();
        this.agencyDAO = daoFactory.getAgencyDAO();
        this.agencyService = agencyService;
        this.notificationService = notificationService;
    }

    /** Συμβόλαιο (Ρόλος 5): Πληρωμή κράτησης πελάτη (FR-PAY-01, FR-BK-09). */
    public boolean pay(Booking booking, PaymentMethod method) {
        return pay(booking, method, LocalDateTime.now());
    }

    /** Πληρωμή κράτησης πελάτη στη συγκεκριμένη χρονική στιγμή {@code now} (FR-PAY-01, FR-BK-09). */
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

        try {
            booking.confirmPayment(now);
        } catch (RuntimeException e) {
            // Η χρέωση έγινε αλλά τα εισιτήρια δεν εκδόθηκαν: επιστρέφουμε τα χρήματα (NFR-09)
            paymentProvider.refund(method, amount, booking.getCode());
            throw e;
        }
        new FinancialTransaction(TransactionType.PAYMENT, amount, now,
                "Πληρωμή κράτησης " + booking.getCode(), providerRef, booking, null);
        bookingDAO.storeBooking(booking);

        declareSale(booking, now);
        if (notificationService != null) {
            notificationService.notifyETicket(booking);
        }
        return true;
    }

    /** FR-PAY-02 & FR-PAY-04: Ακύρωση κράτησης από τον πελάτη με άμεση επιστροφή χρημάτων. */
    public double cancelAndRefund(Booking booking, PaymentMethod method, LocalDateTime now) {
        Objects.requireNonNull(booking, "booking");
        Objects.requireNonNull(now, "now");

        // [Lab 8 — Strategy] η factory διαλέγει τον κανόνα επιστροφής (BR-04 ή BR-05)
        double refundAmount = RefundStrategyFactory.getStrategyFor(booking).calculateRefund(booking, now);
        String ref = null;
        if (refundAmount > 0) {
            ref = paymentProvider.refund(method, refundAmount, booking.getCode());
            if (ref == null) {
                // Ο πάροχος απέρριψε την επιστροφή: η κράτηση δεν ακυρώνεται
                throw new IllegalStateException("Η επιστροφή για την κράτηση " + booking.getCode() + " απορρίφθηκε");
            }
        }
        booking.cancel();

        if (refundAmount > 0) {
            new FinancialTransaction(TransactionType.REFUND, refundAmount, now,
                    "Επιστροφή λόγω ακύρωσης πελάτη (" + booking.getCode() + ")", ref, booking, null);
            if (notificationService != null) {
                notificationService.notifyRefund(booking, refundAmount);
            }
        }

        bookingDAO.storeBooking(booking);
        declareSale(booking, now);
        return refundAmount;
    }

    /**
     * Συμβόλαιο (Ρόλος 3): Αυτόματη πλήρης επιστροφή 100% + τέλος 1,50€ σε όλες τις κρατήσεις
     * ακυρωμένου δρομολογίου (FR-PAY-03). Το {@code now} είναι η ώρα της προσομοίωσης, ώστε οι
     * επιστροφές να γράφονται στη σωστή ημέρα των αναφορών (FR-REP-02/05).
     * Το πρακτορείο παίρνει πίσω ό,τι χρεώθηκε: το ποσό χωρίς την προμήθειά του (BR-06).
     */
    public List<FinancialTransaction> refundAll(Sailing sailing, LocalDateTime now) {
        Objects.requireNonNull(sailing, "sailing");
        Objects.requireNonNull(now, "now");

        List<FinancialTransaction> transactions = new ArrayList<>();
        for (Booking b : sailing.getBookings()) {
            if (b.getStatus() == BookingStatus.PAID) {
                // [Lab 8 — Strategy] ακυρωμένο δρομολόγιο: η factory δίνει την FullRefundStrategy
                double refundAmount = RefundStrategyFactory.getStrategyFor(b).calculateRefund(b, now);
                double fees = b.activeFees();
                b.cancel();

                if (b.getAgency() != null) {
                    Agency agency = b.getAgency();
                    double commission = agency.calculateCommission(BusinessRules.round2(refundAmount - fees));
                    double netRefund = BusinessRules.round2(refundAmount - commission);
                    if (netRefund > 0) {
                        agency.credit(netRefund);
                        transactions.add(new FinancialTransaction(TransactionType.REFUND, netRefund, now,
                                "Αυτόματη επιστροφή ακυρωμένου δρομολογίου " + sailing.getId(),
                                "AGENCY-REF-" + b.getCode(), b, agency));
                    }
                    agencyDAO.storeAgency(agency);
                } else if (refundAmount > 0) {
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
    public boolean chargeAgency(Agency agency, Booking booking, double amount, LocalDateTime now) {
        Objects.requireNonNull(agency, "agency");
        Objects.requireNonNull(now, "now");

        if (amount <= 0 || !agency.charge(amount)) {
            return false;
        }
        new FinancialTransaction(TransactionType.AGENCY_CHARGE, amount, now,
                "Χρέωση πρακτορείου " + agency.getName(), null, booking, agency);
        agencyDAO.storeAgency(agency);
        return true;
    }

    /** Πίστωση πρακτορείου λόγω ακύρωσης εισιτηρίου (FR-AGN-04). */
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

    /** Εξόφληση υπολοίπου πρακτορείου (FR-AGN-05). */
    public void settleAgency(Agency agency, double amount, LocalDateTime paidAt, String paymentReference) {
        Objects.requireNonNull(agency, "agency");
        Objects.requireNonNull(paidAt, "paidAt");
        if (amount <= 0) {
            return;
        }
        agency.credit(amount);
        new FinancialTransaction(TransactionType.AGENCY_SETTLEMENT, amount, paidAt,
                "Εξόφληση πρακτορείου " + agency.getName(), paymentReference, null, agency);
        agencyDAO.storeAgency(agency);
    }

    /**
     * Δηλώνει πώληση ή ακύρωση εκτός πρακτορείων στο Agency Service (§3.4), με την ώρα της
     * προσομοίωσης. Αν ο server δεν απαντά, η δήλωση μένει στο Outbox και ξαναστέλνεται (NFR-05).
     */
    private void declareSale(Booking booking, LocalDateTime now) {
        if (agencyService == null) {
            return;
        }
        try {
            agencyService.declareSale(booking, now);
        } catch (GatewayException e) {
            System.err.println("[PaymentController] Sales event of " + booking.getCode()
                    + " kept in Outbox: " + e.getMessage());
        }
    }
}