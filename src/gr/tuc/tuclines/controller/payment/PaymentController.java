package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.controller.payment.PaymentAttempt.State;
import gr.tuc.tuclines.integration.GatewayException;
import gr.tuc.tuclines.integration.agency.AgencyService;
import gr.tuc.tuclines.integration.payment.FakePaymentProvider;
import gr.tuc.tuclines.integration.payment.PaymentProvider;
import gr.tuc.tuclines.integration.payment.PaymentResult;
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
import gr.tuc.tuclines.persistence.dao.OutboxDAO;

/**
 * «control» Χρεώσεις και επιστροφές μέσω PaymentProvider (FR-PAY-01..04, NFR-09).
 * <p>
 * Η πληρωμή γίνεται σε τρία βήματα, ώστε η αναμονή του παρόχου να μην κρατά το κλείδωμα των
 * δεδομένων (ούτε το Swing thread):
 * <ol>
 *   <li>{@link #beginPayment}: έλεγχοι της κράτησης και νέα {@link PaymentAttempt} (με το κλείδωμα).</li>
 *   <li>{@link #charge} και, για IRIS, {@link #checkStatus} κάθε λίγα δευτερόλεπτα (δίκτυο, χωρίς κλείδωμα).</li>
 *   <li>{@link #apply}: το αποτέλεσμα στην κράτηση και στο καθολικό (με το κλείδωμα).</li>
 * </ol>
 * Όσο μια πληρωμή εκκρεμεί, η δέσμευση της κράτησης δεν λήγει ({@link #isPaymentPending}).
 * Η επιστροφή χρημάτων γίνεται πάντα στο μέσο της αρχικής πληρωμής, με την αναφορά του παρόχου
 * που κρατά το καθολικό (FinancialTransaction.providerReference).
 */
public class PaymentController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    /** Το Outbox των επιστροφών που δεν ολοκληρώθηκαν (ο πάροχος δεν απάντησε). */
    private static final String REFUNDS = "refunds";

    private final PaymentProvider paymentProvider;
    private final BookingDAO bookingDAO;
    private final AgencyDAO agencyDAO;
    private final OutboxDAO outboxDAO;
    private final AgencyService agencyService;             // προαιρετικό: null = δεν δηλώνονται πωλήσεις (π.χ. tests)
    private final NotificationService notificationService; // προαιρετικό: null = χωρίς ειδοποιήσεις (π.χ. tests)

    /** Οι πληρωμές που εκκρεμούν: οι κρατήσεις τους δεν λήγουν. */
    private final Map<Booking, PaymentAttempt> pending = new ConcurrentHashMap<>();
    /** Πόσες προσπάθειες κάθε κράτησης απορρίφθηκαν: η επόμενη παίρνει νέο κλειδί. */
    private final Map<String, Integer> declinedAttempts = new ConcurrentHashMap<>();
    /** Επιστροφές που περιμένουν τον πάροχο: κωδικός κράτησης, ποσό, αιτιολογία. */
    private final List<Map<String, Object>> pendingRefunds = new ArrayList<>();

    /** Default constructor για συμβατότητα με demos/tests (π.χ. ScheduleControllerDemo). */
    public PaymentController() {
        this(new FakePaymentProvider(), DAOFactory.getDAOFactory(), null, null);
    }

    /** Αρχικοποιεί τον controller με τις εξαρτήσεις παρόχου πληρωμών, DAOFactory και υπηρεσιών. */
    public PaymentController(PaymentProvider paymentProvider, DAOFactory daoFactory,
                             AgencyService agencyService, NotificationService notificationService) {
        this.paymentProvider = Objects.requireNonNull(paymentProvider, "paymentProvider");
        Objects.requireNonNull(daoFactory, "daoFactory");
        this.bookingDAO = daoFactory.getBookingDAO();
        this.agencyDAO = daoFactory.getAgencyDAO();
        this.outboxDAO = daoFactory.getOutboxDAO();
        this.agencyService = agencyService;
        this.notificationService = notificationService;
        pendingRefunds.addAll(outboxDAO.loadPending(REFUNDS));
    }

    // ------------------------------------------------------------------
    // Πληρωμή κράτησης πελάτη (FR-PAY-01, FR-BK-09)
    // ------------------------------------------------------------------

    /**
     * Βήμα 1 (με το κλείδωμα): έλεγχοι και νέα προσπάθεια πληρωμής. Αν η δέσμευση έχει λήξει, η
     * κράτηση γίνεται EXPIRED και η προσπάθεια επιστρέφεται ήδη σε κατάσταση {@link State#EXPIRED}.
     */
    public PaymentAttempt beginPayment(Booking booking, PaymentMethod method, LocalDateTime now) {
        Objects.requireNonNull(booking, "booking");
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(now, "now");

        if (booking.getStatus() != BookingStatus.HELD) {
            throw new IllegalStateException("Η κράτηση " + booking.getCode() + " δεν είναι σε κατάσταση HELD");
        }
        if (pending.containsKey(booking)) {
            throw new IllegalStateException("Η πληρωμή της κράτησης " + booking.getCode() + " εκκρεμεί ήδη.");
        }
        if (!paymentProvider.supports(method.getType())) {
            throw new IllegalArgumentException("Ο τρόπος πληρωμής " + method.getType() + " δεν υποστηρίζεται.");
        }
        double amount = booking.calculateTotal();
        PaymentAttempt attempt = new PaymentAttempt(booking, method, amount, paymentKey(booking, method, amount), now);
        if (booking.isExpired(now)) {
            booking.expire();
            bookingDAO.storeBooking(booking);
            attempt.update(State.EXPIRED, "Ο χρόνος δέσμευσης έληξε. Κάντε ξανά την κράτηση.");
            return attempt;
        }
        if (!booking.getSailing().salesOpen(now, !booking.getVehicles().isEmpty())) {
            throw new IllegalStateException("Οι πωλήσεις έχουν κλείσει για το δρομολόγιο " + booking.getSailing().getId());
        }
        pending.put(booking, attempt);
        return attempt;
    }

    /**
     * Βήμα 2 (δίκτυο, χωρίς κλείδωμα): η χρέωση στον πάροχο. Μια επανάληψη της ίδιας προσπάθειας
     * στέλνει το ίδιο κλειδί, άρα δεν χρεώνει δεύτερη φορά.
     *
     * @throws GatewayException ο πάροχος δεν απάντησε και η χρέωση δεν βρέθηκε: καλέστε {@link #unknownOutcome}
     */
    public PaymentResult charge(PaymentAttempt attempt, String cvv) throws GatewayException {
        return paymentProvider.charge(attempt.getMethod(), cvv, attempt.getAmount(),
                attempt.getBooking().getCode(), attempt.getKey());
    }

    /**
     * Ένας έλεγχος κατάστασης IRIS (δίκτυο, χωρίς κλείδωμα).
     *
     * @throws GatewayException άγνωστη κατάσταση: δεν σημαίνει απόρριψη, ξανά στον επόμενο έλεγχο
     */
    public PaymentResult checkStatus(PaymentAttempt attempt) throws GatewayException {
        attempt.countCheck();
        return paymentProvider.check(attempt.getReference());
    }

    /** Βήμα 3 (με το κλείδωμα): εφαρμόζει το αποτέλεσμα του παρόχου στην κράτηση και στο καθολικό. */
    public void apply(PaymentAttempt attempt, PaymentResult result, LocalDateTime now) {
        Objects.requireNonNull(result, "result");
        Booking booking = attempt.getBooking();
        if (result.getReference() != null) {
            attempt.setReference(result.getReference());
        }
        switch (result.getStatus()) {
            case PENDING:
                attempt.update(State.PENDING, "Εγκρίνετε την πληρωμή των " + money(attempt.getAmount())
                        + " στην εφαρμογή της τράπεζάς σας (IRIS " + attempt.getMethod().masked() + ").\n"
                        + "Οι θέσεις σας μένουν δεσμευμένες όσο περιμένουμε.");
                break;
            case APPROVED:
                pending.remove(booking);
                if (attempt.isAbandoned() || booking.getStatus() != BookingStatus.HELD) {
                    refundAbandoned(attempt, result, now);
                } else {
                    confirm(attempt, result, now);
                }
                break;
            default:
                pending.remove(booking);
                declinedAttempts.merge(booking.getCode(), 1, Integer::sum);
                String reason = declineMessage(result.getReason());
                System.out.println("[PaymentController] Payment of " + booking.getCode() + " declined: " + result
                        + (result.getProviderMessage() == null ? "" : " (" + result.getProviderMessage() + ")"));
                if (booking.getStatus() == BookingStatus.HELD && booking.isExpired(now)) {
                    booking.expire();
                    bookingDAO.storeBooking(booking);
                    attempt.update(State.EXPIRED, reason + "\nΟ χρόνος δέσμευσης έληξε: οι θέσεις αποδεσμεύτηκαν.");
                } else {
                    attempt.update(State.DECLINED, reason + (booking.getStatus() == BookingStatus.HELD
                            ? "\nΟι θέσεις μένουν δεσμευμένες ως τις " + booking.getHoldExpiresAt().format(TIME)
                                    + ": μπορείτε να δοκιμάσετε ξανά." : ""));
                }
                break;
        }
    }

    /**
     * Η χρέωση απέτυχε χωρίς να ξέρουμε αν έγινε (με το κλείδωμα). Το κλειδί δεν αλλάζει: αν ο πελάτης
     * ξαναδοκιμάσει με τα ίδια στοιχεία, ο πάροχος επιστρέφει την ίδια συναλλαγή, χωρίς νέα χρέωση.
     */
    public void unknownOutcome(PaymentAttempt attempt, LocalDateTime now) {
        Booking booking = attempt.getBooking();
        pending.remove(booking);
        if (booking.getStatus() == BookingStatus.HELD && booking.isExpired(now)) {
            booking.expire();
            bookingDAO.storeBooking(booking);
        }
        attempt.update(State.DECLINED, "Ο πάροχος πληρωμών δεν απάντησε. Δοκιμάστε ξανά με τα ίδια στοιχεία:"
                + " αν η χρέωση έγινε ήδη, δεν θα χρεωθείτε δεύτερη φορά.");
    }

    /** Η χρέωση δεν στάλθηκε (λάθος στα στοιχεία που έδωσε ο πελάτης): η κράτηση δεν περιμένει πια πληρωμή. */
    public void discard(PaymentAttempt attempt) {
        pending.remove(attempt.getBooking());
    }

    /**
     * Ο πελάτης εγκατέλειψε μια πληρωμή IRIS που εκκρεμεί (με το κλείδωμα): οι θέσεις αποδεσμεύονται.
     * Οι έλεγχοι συνεχίζουν ως το οριστικό αποτέλεσμα· αν ο πελάτης την εγκρίνει τελικά, τα χρήματα
     * επιστρέφονται ({@link #apply}).
     */
    public void abandon(PaymentAttempt attempt, LocalDateTime now) {
        attempt.abandon();
        Booking booking = attempt.getBooking();
        pending.remove(booking);
        if (booking.getStatus() == BookingStatus.HELD) {
            booking.expire();
            bookingDAO.storeBooking(booking);
        }
    }

    /**
     * Πέρασε το δικό μας όριο αναμονής ({@link PaymentAttempt#MAX_WAIT_SECONDS}) χωρίς απόφαση του πελάτη:
     * η προσπάθεια λογίζεται ως ανεπιτυχής και η κράτηση ακολουθεί τον κανόνα της δέσμευσης.
     */
    public void giveUp(PaymentAttempt attempt, LocalDateTime now) {
        if (attempt.getState() != State.PENDING) {
            return;
        }
        System.out.println("[PaymentController] No answer for payment " + attempt.getReference() + " after "
                + attempt.getChecks() + " checks");
        apply(attempt, PaymentResult.declined(attempt.getReference(), PaymentResult.Reason.NO_RESPONSE, "timeout"), now);
    }

    /** Όσο μια πληρωμή εκκρεμεί, η δέσμευση της κράτησης δεν λήγει (οδηγός §5.4). */
    public boolean isPaymentPending(Booking booking) {
        return pending.containsKey(booking);
    }

    /** HELD → PAID: e-tickets, καθολικό, δήλωση πώλησης, ειδοποίηση. */
    private void confirm(PaymentAttempt attempt, PaymentResult result, LocalDateTime now) {
        Booking booking = attempt.getBooking();
        double amount = attempt.getAmount();
        try {
            // Η πληρωμή ζητήθηκε μέσα στη δέσμευση και όσο εκκρεμούσε οι θέσεις έμειναν δικές της.
            booking.confirmPayment(attempt.getStartedAt());
        } catch (RuntimeException e) {
            // Η χρέωση έγινε αλλά τα εισιτήρια δεν εκδόθηκαν: επιστρέφουμε τα χρήματα (NFR-09)
            try {
                paymentProvider.refund(result.getReference(), amount, booking.getCode() + "-RF-ISSUE",
                        "Τα εισιτήρια δεν εκδόθηκαν");
            } catch (GatewayException refundError) {
                System.err.println("[PaymentController] REFUND NEEDED: " + result.getReference() + " "
                        + money(amount) + " (" + refundError.getMessage() + ")");
            }
            throw e;
        }
        new FinancialTransaction(TransactionType.PAYMENT, amount, now,
                "Πληρωμή κράτησης " + booking.getCode() + " (" + attempt.getMethod().getType() + ")",
                result.getReference(), booking, null);
        bookingDAO.storeBooking(booking);
        attempt.update(State.PAID, "Η πληρωμή των " + money(amount) + " ολοκληρώθηκε.");

        declareSale(booking, now);
        if (notificationService != null) {
            notificationService.notifyETicket(booking);
        }
    }

    /** Η πληρωμή εγκρίθηκε όταν η κράτηση δεν την περίμενε πια: καταγράφεται και επιστρέφεται αμέσως. */
    private void refundAbandoned(PaymentAttempt attempt, PaymentResult result, LocalDateTime now) {
        Booking booking = attempt.getBooking();
        double amount = attempt.getAmount();
        String reason = "Επιστροφή πληρωμής που εγκρίθηκε μετά την εγκατάλειψη της κράτησης " + booking.getCode();
        new FinancialTransaction(TransactionType.PAYMENT, amount, now,
                "Πληρωμή κράτησης " + booking.getCode() + " (" + attempt.getMethod().getType() + ")",
                result.getReference(), booking, null);
        try {
            String ref = refundToOriginalMeans(booking, amount, reason);
            new FinancialTransaction(TransactionType.REFUND, amount, now, reason, ref, booking, null);
            if (notificationService != null) {
                notificationService.notifyRefund(booking, amount);
            }
        } catch (GatewayException e) {
            queueRefund(booking, amount, reason);
        }
        bookingDAO.storeBooking(booking);
        attempt.update(State.REFUNDED, "Η πληρωμή εγκρίθηκε αφού εγκαταλείψατε την κράτηση· τα "
                + money(amount) + " επιστρέφονται στον λογαριασμό σας.");
    }

    /**
     * Το κλειδί της προσπάθειας (Idempotency-Key / monadikos_kodikos): ίδια κράτηση, ίδια στοιχεία και
     * ίδιο ποσό δίνουν το ίδιο κλειδί, οπότε μια επανάληψη μετά από άγνωστο αποτέλεσμα δεν χρεώνει
     * δεύτερη φορά. Μετά από απόρριψη αλλάζει ο αύξων αριθμός, ώστε να γίνει νέα προσπάθεια.
     * Τα στοιχεία της κάρτας μπαίνουν μόνο ως hash.
     */
    private String paymentKey(Booking booking, PaymentMethod method, double amount) {
        String fingerprint = String.join("|", method.getType().name(), method.getDetails(), method.getHolder(),
                String.valueOf(method.getExpiry()), String.format(Locale.ROOT, "%.2f", amount));
        int attempt = declinedAttempts.getOrDefault(booking.getCode(), 0) + 1;
        return booking.getCode() + "-" + Integer.toHexString(fingerprint.hashCode()) + "-" + attempt;
    }

    /** Το μήνυμα προς τον πελάτη διαφέρει ανάλογα με τον λόγο της απόρριψης (οδηγός §5.4). */
    private static String declineMessage(PaymentResult.Reason reason) {
        switch (reason) {
            case INSUFFICIENT_FUNDS:
                return "Η πληρωμή απορρίφθηκε: ανεπαρκές υπόλοιπο. Δοκιμάστε άλλη κάρτα ή λογαριασμό.";
            case EXPIRED_CARD:
                return "Η πληρωμή απορρίφθηκε: η κάρτα έχει λήξει. Δοκιμάστε άλλη κάρτα.";
            case BANK_DECLINED:
                return "Η τράπεζα αρνήθηκε τη συναλλαγή. Επικοινωνήστε με την τράπεζά σας ή δοκιμάστε άλλη κάρτα.";
            case CUSTOMER_DECLINED:
                return "Απορρίψατε την πληρωμή στην εφαρμογή της τράπεζάς σας.";
            case NO_RESPONSE:
                return "Η πληρωμή IRIS έληξε, γιατί δεν εγκρίθηκε εγκαίρως στην εφαρμογή της τράπεζας.";
            case INVALID_DETAILS:
                return "Ο πάροχος δεν δέχτηκε τα στοιχεία πληρωμής. Ελέγξτε τα και δοκιμάστε ξανά.";
            default:
                return "Η πληρωμή απορρίφθηκε από τον πάροχο πληρωμών.";
        }
    }

    // ------------------------------------------------------------------
    // Επιστροφές χρημάτων (FR-PAY-02..04)
    // ------------------------------------------------------------------

    /** FR-PAY-02 & FR-PAY-04: Ακύρωση κράτησης από τον πελάτη με άμεση επιστροφή χρημάτων στο αρχικό μέσο. */
    public double cancelAndRefund(Booking booking, LocalDateTime now) {
        Objects.requireNonNull(booking, "booking");
        Objects.requireNonNull(now, "now");

        // [Lab 8 — Strategy] η factory διαλέγει τον κανόνα επιστροφής (BR-04 ή BR-05)
        double refundAmount = RefundStrategyFactory.getStrategyFor(booking).calculateRefund(booking, now);
        String reason = "Επιστροφή λόγω ακύρωσης πελάτη (" + booking.getCode() + ")";
        String ref = null;
        if (refundAmount > 0) {
            try {
                ref = refundToOriginalMeans(booking, refundAmount, reason);
            } catch (GatewayException e) {
                // Η κράτηση δεν ακυρώνεται χωρίς επιστροφή. Η επανάληψη στέλνει το ίδιο κλειδί.
                throw new IllegalStateException("Ο πάροχος πληρωμών δεν ολοκλήρωσε την επιστροφή για την κράτηση "
                        + booking.getCode() + ". Η κράτηση δεν ακυρώθηκε: δοκιμάστε ξανά σε λίγο.", e);
            }
        }
        booking.cancel();

        if (refundAmount > 0) {
            new FinancialTransaction(TransactionType.REFUND, refundAmount, now, reason, ref, booking, null);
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
     * Αν ο πάροχος δεν απαντήσει, η επιστροφή μένει στο Outbox και ξαναδοκιμάζεται στο επόμενο βήμα.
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
                    String reason = "Αυτόματη επιστροφή ακυρωμένου δρομολογίου " + sailing.getId();
                    try {
                        String ref = refundToOriginalMeans(b, refundAmount, reason);
                        transactions.add(new FinancialTransaction(TransactionType.REFUND, refundAmount, now,
                                reason, ref, b, null));
                    } catch (GatewayException e) {
                        if (e.isTransient()) {
                            queueRefund(b, refundAmount, reason); // ξανά στο επόμενο βήμα
                        } else {
                            refundFailed(b, refundAmount, e);
                        }
                    } catch (RuntimeException e) {
                        // π.χ. κράτηση χωρίς πληρωμή σε γνωστό πάροχο: η ακύρωση του δρομολογίου συνεχίζει
                        refundFailed(b, refundAmount, e);
                    }
                }
                bookingDAO.storeBooking(b);
            } else if (b.getStatus() == BookingStatus.HELD) {
                b.cancel();
                bookingDAO.storeBooking(b);
            }
        }
        return transactions;
    }

    /**
     * Ξαναδοκιμάζει τις επιστροφές που δεν ολοκληρώθηκαν (σε κάθε βήμα της προσομοίωσης). Κάθε μία
     * στέλνει το ίδιο κλειδί με την πρώτη φορά, άρα δεν επιστρέφει χρήματα δύο φορές.
     */
    public List<FinancialTransaction> retryPendingRefunds(LocalDateTime now) {
        List<FinancialTransaction> done = new ArrayList<>();
        if (pendingRefunds.isEmpty()) {
            return done;
        }
        for (Map<String, Object> refund : new ArrayList<>(pendingRefunds)) {
            Booking booking = bookingDAO.loadBooking(String.valueOf(refund.get("booking")));
            double amount = ((Number) refund.get("amount")).doubleValue();
            String reason = String.valueOf(refund.get("reason"));
            if (booking == null) {
                System.err.println("[PaymentController] Pending refund of unknown booking " + refund.get("booking"));
                pendingRefunds.remove(refund);
                continue;
            }
            try {
                String ref = refundToOriginalMeans(booking, amount, reason);
                done.add(new FinancialTransaction(TransactionType.REFUND, amount, now, reason, ref, booking, null));
                bookingDAO.storeBooking(booking);
                pendingRefunds.remove(refund);
                if (notificationService != null) {
                    notificationService.notifyRefund(booking, amount);
                }
            } catch (GatewayException e) {
                if (e.isTransient()) {
                    System.err.println("[PaymentController] Refund of " + booking.getCode() + " still pending: "
                            + e.getMessage());
                } else {
                    refundFailed(booking, amount, e);
                    pendingRefunds.remove(refund);
                }
            } catch (RuntimeException e) {
                refundFailed(booking, amount, e);
                pendingRefunds.remove(refund);
            }
        }
        outboxDAO.storePending(REFUNDS, pendingRefunds);
        return done;
    }

    /** Πόσες επιστροφές περιμένουν ακόμη τον πάροχο. */
    public int pendingRefundCount() {
        return pendingRefunds.size();
    }

    /**
     * Επιστροφή στο μέσο της αρχικής πληρωμής: η αναφορά του παρόχου βρίσκεται στη συναλλαγή PAYMENT
     * της κράτησης. Το κλειδί εξαρτάται από τις επιστροφές που έχουν γίνει ήδη, οπότε μια επανάληψη
     * μετά από αποτυχία στέλνει το ίδιο κλειδί.
     */
    private String refundToOriginalMeans(Booking booking, double amount, String reason) throws GatewayException {
        String paymentRef = null;
        long refunds = 0;
        for (FinancialTransaction t : booking.getTransactions()) {
            if (t.getType() == TransactionType.PAYMENT && t.getProviderReference() != null) {
                paymentRef = t.getProviderReference();
            } else if (t.getType() == TransactionType.REFUND && t.getAgency() == null) {
                refunds++;
            }
        }
        if (paymentRef == null) {
            throw new IllegalStateException("No payment of booking " + booking.getCode() + " to refund");
        }
        return paymentProvider.refund(paymentRef, amount, booking.getCode() + "-RF-" + (refunds + 1), reason);
    }

    /** Η επιστροφή θα ξαναδοκιμαστεί στο επόμενο βήμα. Αποθηκεύεται, ώστε να μη χαθεί σε επανεκκίνηση. */
    private void queueRefund(Booking booking, double amount, String reason) {
        System.err.println("[PaymentController] Refund of " + booking.getCode() + " kept for the next step");
        Map<String, Object> refund = new LinkedHashMap<>();
        refund.put("booking", booking.getCode());
        refund.put("amount", amount);
        refund.put("reason", reason);
        pendingRefunds.add(refund);
        outboxDAO.storePending(REFUNDS, pendingRefunds);
    }

    /** Ο πάροχος αρνήθηκε την επιστροφή: δεν έχει νόημα νέα προσπάθεια, χρειάζεται ο διαχειριστής. */
    private static void refundFailed(Booking booking, double amount, Exception e) {
        System.err.println("[PaymentController] REFUND FAILED for " + booking.getCode() + " (" + money(amount)
                + "): " + e.getMessage());
    }

    private static String money(double amount) {
        return String.format(Locale.GERMANY, "%.2f €", amount);
    }

    // ------------------------------------------------------------------
    // Πρακτορεία (FR-AGN-03..05)
    // ------------------------------------------------------------------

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
