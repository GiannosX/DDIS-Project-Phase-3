package gr.tuc.tuclines.controller.notification;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import gr.tuc.tuclines.controller.simulation.SimulationClock;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * «control» Δημιουργία και αποστολή ειδοποιήσεων στο κανάλι του παραλήπτη (FR-OPS-06..09).
 * <p>
 * [Lab 8 — Strategy] Ένας {@link ChannelSender} ανά {@link NotificationChannel}. Νέο κανάλι =
 * νέα κλάση και μία γραμμή {@link #register} (NFR-11).
 * <p>
 * [Lab 10 — Observer] Subject: όποιος γραφτεί με {@link #addListener} μαθαίνει κάθε ειδοποίηση
 * που στάλθηκε (π.χ. η οθόνη της προσομοίωσης, FR-SIM-03).
 * <p>
 * Κάθε ειδοποίηση γίνεται {@link Notification} (entity). Ο κατασκευαστής της τη συνδέει με το
 * δρομολόγιο, τον πελάτη ή το πρακτορείο, άρα το κανάλι και το ακριβές κείμενο μένουν στο
 * ιστορικό μηνυμάτων (FR-OPS-07).
 */
public class NotificationService {

    /** Μορφοποιητής ημερομηνίας/ώρας για τα κείμενα ειδοποιήσεων. */
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Αντιστοίχιση καναλιού ειδοποίησης με το αντίστοιχο Strategy αποστολής. */
    private final Map<NotificationChannel, ChannelSender> senders = new EnumMap<>(NotificationChannel.class);
    /** Εγγεγραμμένοι observers για κάθε ειδοποίηση που αποστέλλεται. */
    private final List<Consumer<Notification>> listeners = new ArrayList<>();

    /** Αρχικοποιεί την υπηρεσία καταχωρώντας τα προεπιλεγμένα κανάλια (SMS, EMAIL, IN_APP). */
    public NotificationService() {
        register(NotificationChannel.SMS, new SmsChannel());
        register(NotificationChannel.EMAIL, new EmailChannel());
        register(NotificationChannel.IN_APP, new InAppChannel());
    }

    /** Ορίζει (ή αλλάζει) τον αποστολέα ενός καναλιού. */
    public final void register(NotificationChannel channel, ChannelSender sender) {
        senders.put(Objects.requireNonNull(channel), Objects.requireNonNull(sender));
    }

    /** Εγγράφει listener (Observer) που ειδοποιείται μετά από κάθε αποστολή. */
    public synchronized void addListener(Consumer<Notification> listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    // ------------------------------------------------------------------
    // Συμβόλαιο με ScheduleController και SimulationEngine
    // ------------------------------------------------------------------

    /**
     * Ειδοποιεί τον πελάτη μιας κράτησης, στο κανάλι που έχει επιλέξει. Κράτηση χωρίς πελάτη
     * (εκδοτήριο ή πρακτορείο) δεν ειδοποιείται εδώ.
     *
     * @param text σύντομη περιγραφή του controller· δες {@link #fullText}
     */
    public void notify(NotificationType type, Booking booking, String text) {
        Objects.requireNonNull(booking, "booking");
        if (booking.getCustomer() != null) {
            Sailing sailing = booking.getSailing();
            dispatch(Notification.toCustomer(type, booking.getCustomer(), sailing, fullText(type, sailing, text)));
        }
    }

    /** Ειδοποιεί κάθε πρακτορείο που έχει κράτηση στο δρομολόγιο (FR-OPS-09). */
    public void notifyAgencies(NotificationType type, Sailing sailing, String text) {
        Objects.requireNonNull(sailing, "sailing");
        Set<Agency> receivers = new LinkedHashSet<>();
        for (Booking b : sailing.getBookings()) {
            // Σε ακύρωση δρομολογίου οι κρατήσεις έχουν ήδη ακυρωθεί (refundAll) όταν φτάνουμε εδώ.
            boolean affected = b.holdsCapacity()
                    || (type == NotificationType.CANCELLATION && b.getStatus() == BookingStatus.CANCELLED);
            if (b.getAgency() != null && affected) {
                receivers.add(b.getAgency());
            }
        }
        for (Agency agency : receivers) {
            dispatch(Notification.toAgency(type, agency, sailing, fullText(type, sailing, text)));
        }
    }

    // ------------------------------------------------------------------
    // Συμβόλαιο με PaymentController
    // ------------------------------------------------------------------

    /** FR-BK-09: αποστολή των e-tickets μετά την πληρωμή. */
    public void notifyETicket(Booking booking) {
        StringBuilder sb = new StringBuilder("Η κράτηση ").append(booking.getCode())
                .append(" επιβεβαιώθηκε. Δρομολόγιο ").append(describe(booking.getSailing())).append(". Εισιτήρια:");
        booking.getTickets().forEach(t -> sb.append(' ').append(t.getNumber()));
        notify(NotificationType.E_TICKET, booking, sb.toString());
    }

    /** FR-PAY-02: επιβεβαίωση επιστροφής χρημάτων. */
    public void notifyRefund(Booking booking, double amount) {
        notify(NotificationType.REFUND, booking, String.format(
                "Η κράτηση %s ακυρώθηκε. Επιστροφή %.2f € στο μέσο πληρωμής σας.", booking.getCode(), amount));
    }

    // ------------------------------------------------------------------

    /**
     * Το κείμενο που λαμβάνει ο παραλήπτης. Οι controllers δίνουν μια σύντομη αγγλική περιγραφή.
     * Το FR-OPS-06 ζητά τη νέα ώρα και τα δικαιώματα του επιβάτη, οπότε για τα γεγονότα του
     * δρομολογίου το πλήρες μήνυμα γράφεται εδώ. Στους άλλους τύπους ισχύει το {@code text}.
     */
    private static String fullText(NotificationType type, Sailing s, String text) {
        OperatingPolicy policy = OperatingPolicy.getInstance();
        switch (type) {
            case DELAY:
                return "Καθυστέρηση στο δρομολόγιο " + describe(s) + ". Νέα εκτιμώμενη αναχώρηση: "
                        + s.getEstimatedDeparture().format(FMT) + ". " + delayRights(policy);
            case TIME_CHANGE:
                return "Αλλαγή ώρας στο δρομολόγιο " + describe(s) + ". Νέα ώρα αναχώρησης: "
                        + s.getEstimatedDeparture().format(FMT) + ". " + delayRights(policy);
            case CANCELLATION:
                return "Το δρομολόγιο " + describe(s) + " ακυρώθηκε. Δικαιώματα επιβάτη: επιστροφή 100% του ναύλου "
                        + "και του τέλους, χωρίς ενέργεια από εσάς.";
            case DISRUPTION_WARNING:
                return "Πιθανή διαταραχή στο δρομολόγιο " + describe(s) + " λόγω ισχυρών ανέμων (≥ "
                        + policy.getWarningBeaufortLimit() + " Bf). Θα ενημερωθείτε για κάθε αλλαγή.";
            case CHECK_IN_REMINDER:
                return "Άνοιξε το check-in για το δρομολόγιο " + describe(s) + ". Να βρίσκεστε στο λιμάνι έως "
                        + BusinessRules.PASSENGER_SALES_CLOSE_MINUTES + "' πριν (με όχημα: "
                        + BusinessRules.VEHICLE_SALES_CLOSE_MINUTES + "' πριν).";
            default:
                return text;
        }
    }

    /** Επιστρέφει το κείμενο δικαιωμάτων επιβάτη σε περίπτωση καθυστέρησης. */
    private static String delayRights(OperatingPolicy policy) {
        return "Δικαιώματα επιβάτη: για καθυστέρηση ≥ " + policy.getFreeCancelDelayLimit()
                + "' μπορείτε να ακυρώσετε με επιστροφή 100% του ναύλου και του τέλους.";
    }

    /** Μορφοποιεί σύντομη περιγραφή δρομολογίου (ID, λιμάνια, προγραμματισμένη ώρα). */
    private static String describe(Sailing s) {
        return s.getId() + " " + s.getRoute().getDeparturePort().getName() + " → "
                + s.getRoute().getArrivalPort().getName() + " (" + s.getScheduledDeparture().format(FMT) + ")";
    }

    /** Αποστέλλει την ειδοποίηση, ενημερώνει το DAO ιστορικό και ειδοποιεί τους listeners. */
    private void dispatch(Notification n) {
        ChannelSender sender = senders.get(n.getChannel());
        if (sender == null) {
            throw new IllegalStateException("Δεν υπάρχει αποστολέας για το κανάλι " + n.getChannel());
        }
        LocalDateTime now = SimulationClock.getInstance().now();
        sender.send(n);
        n.send(now);
        // [Lab 7 — DAO] το ιστορικό μηνυμάτων αποθηκεύεται μαζί με τον παραλήπτη (FR-OPS-07)
        if (n.getCustomer() != null) {
            DAOFactory.getDAOFactory().getCustomerDAO().storeCustomer(n.getCustomer());
        }
        if (n.getAgency() != null) {
            DAOFactory.getDAOFactory().getAgencyDAO().storeAgency(n.getAgency());
        }
        List<Consumer<Notification>> copy;
        synchronized (this) {
            copy = new ArrayList<>(listeners);
        }
        copy.forEach(l -> l.accept(n));
    }
}
