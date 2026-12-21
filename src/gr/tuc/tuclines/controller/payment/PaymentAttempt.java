package gr.tuc.tuclines.controller.payment;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.finance.PaymentMethod;

/**
 * Μία προσπάθεια πληρωμής μιας κράτησης, από τη στιγμή που ο πελάτης πατά «Πληρωμή» ως το
 * οριστικό αποτέλεσμα. Με κάρτα κρίνεται αμέσως· με IRIS ζει όσο ο πελάτης αποφασίζει στην
 * εφαρμογή της τράπεζάς του (οδηγός §5.4), και η οθόνη πληρωμής δείχνει την κατάστασή της.
 * <p>
 * Την αλλάζει μόνο ο {@link PaymentController}. Τα πεδία είναι volatile, γιατί η οθόνη τα διαβάζει
 * από το Swing thread ενώ οι έλεγχοι τρέχουν σε SwingWorker.
 */
public final class PaymentAttempt {

    /** Η κατάσταση της προσπάθειας, όπως τη βλέπει ο πελάτης. */
    public enum State {
        /** Η χρέωση στέλνεται στον πάροχο. */
        CHARGING,
        /** IRIS: περιμένει την έγκριση του πελάτη. Οι θέσεις μένουν δεσμευμένες. */
        PENDING,
        /** Πληρώθηκε: τα e-tickets εκδόθηκαν. */
        PAID,
        /** Απορρίφθηκε ή έληξε. Η κράτηση μένει HELD όσο ισχύει η δέσμευση. */
        DECLINED,
        /** Η δέσμευση έληξε: οι θέσεις αποδεσμεύτηκαν. */
        EXPIRED,
        /** Η πληρωμή εγκρίθηκε αφού ο πελάτης την εγκατέλειψε: τα χρήματα επιστράφηκαν. */
        REFUNDED
    }

    /** Δευτερόλεπτα ανάμεσα σε δύο ελέγχους κατάστασης IRIS. */
    public static final int POLL_SECONDS = 3;
    /** Το δικό μας μέγιστο όριο αναμονής της απόφασης του πελάτη (IRIS). */
    public static final int MAX_WAIT_SECONDS = 120;

    private final Booking booking;
    private final PaymentMethod method;
    private final double amount;
    private final String key;
    private final LocalDateTime startedAt;

    private volatile State state = State.CHARGING;
    private volatile String reference;
    private volatile String message = "";
    private volatile boolean abandoned;
    private volatile int checks;

    PaymentAttempt(Booking booking, PaymentMethod method, double amount, String key, LocalDateTime startedAt) {
        this.booking = Objects.requireNonNull(booking, "booking");
        this.method = Objects.requireNonNull(method, "method");
        this.amount = amount;
        this.key = Objects.requireNonNull(key, "key");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
    }

    void update(State newState, String newMessage) {
        state = newState;
        message = newMessage;
    }

    void setReference(String newReference) {
        reference = newReference;
    }

    void abandon() {
        abandoned = true;
    }

    void countCheck() {
        checks++;
    }

    // Getters
    public Booking getBooking() { return booking; }
    public PaymentMethod getMethod() { return method; }
    public double getAmount() { return amount; }
    /** Το κλειδί της προσπάθειας: Idempotency-Key / monadikos_kodikos στον πάροχο. */
    public String getKey() { return key; }
    /** Η ώρα της προσομοίωσης που ζητήθηκε η πληρωμή, μέσα στη δέσμευση. */
    public LocalDateTime getStartedAt() { return startedAt; }
    public State getState() { return state; }
    /** Η αναφορά του παρόχου (για τους ελέγχους IRIS), ή null πριν απαντήσει. */
    public String getReference() { return reference; }
    /** Το μήνυμα προς τον πελάτη για την τρέχουσα κατάσταση. */
    public String getMessage() { return message; }
    public boolean isAbandoned() { return abandoned; }
    /** Πόσοι έλεγχοι κατάστασης έγιναν ως τώρα. */
    public int getChecks() { return checks; }

    /** true όσο ο πάροχος δεν έχει δώσει οριστικό αποτέλεσμα. */
    public boolean isPending() {
        return state == State.CHARGING || state == State.PENDING;
    }
}
