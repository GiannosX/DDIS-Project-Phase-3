package gr.tuc.tuclines.controller.notification;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import gr.tuc.tuclines.controller.simulation.SimulationClock;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;

/**
 * «control» Δημιουργία και αποστολή ειδοποιήσεων στο κανάλι του παραλήπτη (FR-OPS-06..09).
 *
 * <p>Το κανάλι διαλέγεται με Strategy: ένας {@link ChannelSender} ανά {@link NotificationChannel}.
 * Νέο κανάλι = νέα κλάση + μία γραμμή στο {@link #register} (NFR-11).
 *
 * <p>Κάθε ειδοποίηση γίνεται {@link Notification} (entity). Ο κατασκευαστής της τη συνδέει
 * με το δρομολόγιο, τον πελάτη ή το πρακτορείο, άρα το κανάλι και το ακριβές κείμενο μένουν
 * στο ιστορικό μηνυμάτων (FR-OPS-07).
 *
 * <p>Συμβόλαιο με τους ρόλους 3 και 4: {@link #notify(NotificationType, Booking, String)} και
 * {@link #notifyAgencies(NotificationType, Sailing, String)}.
 */
public class NotificationService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Map<NotificationChannel, ChannelSender> senders = new EnumMap<>(NotificationChannel.class);
    private final AgencyDAO agencies;
    /** Observer: όποιος θέλει να βλέπει κάθε ειδοποίηση που στάλθηκε (π.χ. SimulationView, FR-SIM-03). */
    private final List<Consumer<Notification>> listeners = new ArrayList<>();

    /**
     * @param agencies τα πρακτορεία που ειδοποιούνται για διαταραχές (FR-OPS-09),
     *                 συνήθως {@code daoFactory.getAgencyDAO()}
     */
    public NotificationService(AgencyDAO agencies) {
        this.agencies = Objects.requireNonNull(agencies, "agencies");
        register(NotificationChannel.SMS, new SmsChannel());
        register(NotificationChannel.EMAIL, new EmailChannel());
        register(NotificationChannel.IN_APP, new InAppChannel());
    }

    /** Ορίζει (ή αλλάζει) τον αποστολέα ενός καναλιού. */
    public final void register(NotificationChannel channel, ChannelSender sender) {
        senders.put(Objects.requireNonNull(channel), Objects.requireNonNull(sender));
    }

    public synchronized void addListener(Consumer<Notification> listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    // ------------------------------------------------------------------
    // Συμβόλαιο (ρόλοι 3, 4)
    // ------------------------------------------------------------------

    /**
     * Ειδοποίηση προς τον πελάτη μιας κράτησης, στο κανάλι που έχει επιλέξει.
     * Κράτηση χωρίς πελάτη (εκδοτήριο ή πρακτορείο) δεν ειδοποιείται εδώ.
     *
     * @return η ειδοποίηση που στάλθηκε, ή null αν δεν υπάρχει παραλήπτης
     */
    public Notification notify(NotificationType type, Booking booking, String text) {
        Objects.requireNonNull(booking, "booking");
        if (booking.getCustomer() == null) {
            return null;
        }
        Notification n = Notification.toCustomer(type, booking.getCustomer(), booking.getSailing(), text);
        dispatch(n);
        return n;
    }

    /** Ειδοποίηση προς όλα τα πρακτορεία για διαταραχή δρομολογίου (FR-OPS-09). */
    public List<Notification> notifyAgencies(NotificationType type, Sailing sailing, String text) {
        Objects.requireNonNull(sailing, "sailing");
        List<Notification> sent = new ArrayList<>();
        for (Agency a : agencies.findAll()) {
            Notification n = Notification.toAgency(type, a, sailing, text);
            dispatch(n);
            sent.add(n);
        }
        return sent;
    }

    // ------------------------------------------------------------------
    // Έτοιμα μηνύματα για τα γεγονότα των FR-OPS
    // ------------------------------------------------------------------

    /**
     * FR-OPS-06 / FR-OPS-09 / FR-ADM-07 / FR-ADM-08: καθυστέρηση, αλλαγή ώρας ή ακύρωση.
     * Ειδοποιεί κάθε πελάτη με πληρωμένη κράτηση και όλα τα πρακτορεία, με τη νέα ώρα και τα
     * δικαιώματα του επιβάτη.
     *
     * Σε ακύρωση καλείται πριν ακυρωθούν οι κρατήσεις (όσο είναι ακόμη PAID).
     *
     * @return πόσες ειδοποιήσεις στάλθηκαν
     */
    public int notifyDisruption(NotificationType type, Sailing sailing) {
        String text = disruptionText(type, sailing);
        int count = 0;
        for (Booking b : sailing.getBookings()) {
            if (b.getStatus() == BookingStatus.PAID && notify(type, b, text) != null) {
                count++;
            }
        }
        count += notifyAgencies(type, sailing, text).size();
        return count;
    }

    /** FR-OPS-08: υπενθύμιση σε κάθε πελάτη πληρωμένης κράτησης όταν ανοίγει το check-in. */
    public int notifyCheckInOpen(Sailing sailing) {
        String text = "Άνοιξε το check-in για το δρομολόγιο " + describe(sailing)
                + ". Παρακαλούμε να βρίσκεστε στο λιμάνι έως 30' πριν (με όχημα: 1 ώρα πριν).";
        int count = 0;
        for (Booking b : sailing.getBookings()) {
            if (b.getStatus() == BookingStatus.PAID && notify(NotificationType.CHECK_IN_REMINDER, b, text) != null) {
                count++;
            }
        }
        return count;
    }

    /** FR-BK-09: αποστολή των e-tickets μετά την πληρωμή. */
    public Notification notifyETicket(Booking booking) {
        StringBuilder sb = new StringBuilder("Η κράτηση ").append(booking.getCode())
                .append(" επιβεβαιώθηκε. Δρομολόγιο ").append(describe(booking.getSailing()))
                .append(". Εισιτήρια: ");
        booking.getTickets().forEach(t -> sb.append(t.getNumber()).append(' '));
        return notify(NotificationType.E_TICKET, booking, sb.toString().trim());
    }

    /** FR-PAY-02 / FR-PAY-03: επιβεβαίωση επιστροφής χρημάτων. */
    public Notification notifyRefund(Booking booking, double amount) {
        String text = String.format("Η κράτηση %s ακυρώθηκε. Επιστροφή %.2f € στο μέσο πληρωμής σας.",
                booking.getCode(), amount);
        return notify(NotificationType.REFUND, booking, text);
    }

    static String describe(Sailing s) {
        return s.getId() + " " + s.getRoute().getDeparturePort().getName() + " → "
                + s.getRoute().getArrivalPort().getName() + " (" + s.getScheduledDeparture().format(FMT) + ")";
    }

    private static String disruptionText(NotificationType type, Sailing s) {
        switch (type) {
            case DELAY:
                return "Καθυστέρηση στο δρομολόγιο " + describe(s) + ". Νέα εκτιμώμενη ώρα αναχώρησης: "
                        + s.getEstimatedDeparture().format(FMT)
                        + ". Δικαιώματα επιβάτη: για καθυστέρηση ≥ 90' μπορείτε να ακυρώσετε με επιστροφή 100% του ναύλου και του τέλους.";
            case TIME_CHANGE:
                return "Αλλαγή ώρας στο δρομολόγιο " + describe(s) + ". Νέα ώρα αναχώρησης: "
                        + s.getEstimatedDeparture().format(FMT) + ".";
            case CANCELLATION:
                return "Το δρομολόγιο " + describe(s) + " ακυρώθηκε. Δικαιώματα επιβάτη: επιστροφή 100% του ναύλου "
                        + "και του τέλους 1,50 € στο μέσο πληρωμής σας, χωρίς ενέργεια από εσάς.";
            case DISRUPTION_WARNING:
                return "Πιθανή διαταραχή στο δρομολόγιο " + describe(s)
                        + " λόγω ισχυρών ανέμων (≥ " + OperatingPolicy.getInstance().getWarningBeaufortLimit()
                        + " Bf). Θα ενημερωθείτε για κάθε αλλαγή.";
            default:
                return "Ενημέρωση για το δρομολόγιο " + describe(s) + ".";
        }
    }

    private void dispatch(Notification n) {
        LocalDateTime now = SimulationClock.getInstance().now();
        ChannelSender sender = senders.get(n.getChannel());
        if (sender == null) {
            throw new IllegalStateException("Δεν υπάρχει αποστολέας για το κανάλι " + n.getChannel());
        }
        sender.send(n);
        n.send(now);
        List<Consumer<Notification>> copy;
        synchronized (this) {
            copy = new ArrayList<>(listeners);
        }
        copy.forEach(l -> l.accept(n));
    }
}
