package gr.tuc.tuclines.controller.booking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * «control» [Lab 9 — Builder] Αντίστοιχος του {@code task.TaskBuilder}: συλλέγει σταδιακά τα μέρη
 * μιας κράτησης και την κατασκευάζει στο τέλος με την {@link #build()}. Κάθε concrete builder ξέρει
 * τι είδος κράτησης φτιάχνει: {@link CustomerBookingBuilder} (web / εκδοτήριο) και
 * {@link AgencyBookingBuilder} (RESERVE πρακτορείου). Director είναι ο controller που ξέρει ποια
 * κράτηση θέλει: {@link BookingController#createBooking} και ο AgencyRequestProcessor.
 * <p>
 * Η κατασκευή είναι «όλα ή τίποτα»: αν απορριφθεί ένα μέρος (BR-03, FR-BK-08), η κράτηση
 * απορρίπτεται και δεν δεσμεύει καμία θέση.
 */
public abstract class BookingBuilder {

    protected String code;
    protected Sailing sailing;
    protected PromoCode promoCode;
    protected LocalDateTime now;
    protected final List<Passenger> passengers = new ArrayList<>();
    protected final Map<Passenger, Cabin> cabinAssignments = new LinkedHashMap<>();
    protected final List<Vehicle> vehicles = new ArrayList<>();

    // Μέθοδοι διαμόρφωσης (fluent setters) του Builder
    public BookingBuilder withCode(String code) {
        this.code = code;
        return this;          // επιστρέφει τον ίδιο τον builder
    }

    public BookingBuilder forSailing(Sailing sailing) {
        this.sailing = sailing;
        return this;
    }

    public BookingBuilder withPromoCode(PromoCode promoCode) {
        this.promoCode = promoCode;
        return this;
    }

    public BookingBuilder createdAt(LocalDateTime now) {
        this.now = now;
        return this;
    }

    /** Προσθέτει ΕΝΑΝ επιβάτη στο τέλος της λίστας. */
    public BookingBuilder addPassenger(Passenger passenger) {
        Objects.requireNonNull(passenger, "passenger");
        this.passengers.add(passenger);
        return this;
    }

    /** Προσθέτει επιβάτη που διαμένει στην καμπίνα {@code cabin} (null: χωρίς καμπίνα ακόμη). */
    public BookingBuilder addPassenger(Passenger passenger, Cabin cabin) {
        addPassenger(passenger);
        if (cabin != null) {
            this.cabinAssignments.put(passenger, cabin);
        }
        return this;
    }

    /** Προσθέτει όχημα στη λίστα οχημάτων της κράτησης. */
    public BookingBuilder addVehicle(Vehicle vehicle) {
        Objects.requireNonNull(vehicle, "vehicle");
        this.vehicles.add(vehicle);
        return this;
    }

    /** Κατασκευάζει την κράτηση. Κάθε concrete builder γνωρίζει τον κατάλληλο τύπο. */
    public abstract Booking build();

    /**
     * Κοινό τελευταίο βήμα της {@link #build()}: προσθέτει τα μέρη στη νέα κράτηση. Αν απορριφθεί
     * κάποιο μέρος, η κράτηση απορρίπτεται (αποσυνδέεται από το δρομολόγιο και δεν κρατά θέσεις)
     * και το exception προωθείται στον καλούντα.
     */
    protected Booking addParts(Booking booking) {
        try {
            if (promoCode != null) {
                booking.setPromoCode(promoCode);
            }
            for (Passenger p : passengers) {
                booking.addPassenger(p);
            }
            for (Map.Entry<Passenger, Cabin> entry : cabinAssignments.entrySet()) {
                entry.getKey().assignCabin(entry.getValue());
            }
            for (Vehicle v : vehicles) {
                booking.addVehicle(v);
            }
            booking.calculateTotal();
            return booking;
        } catch (RuntimeException e) {
            booking.discard();
            throw e;
        }
    }

    // Βοηθητικές μέθοδοι για τους concrete builders
    protected void requireSailing() {
        if (sailing == null) {
            throw new IllegalStateException("Απαιτείται δρομολόγιο (sailing)");
        }
    }

    protected String bookingCode() {
        return (code != null && !code.isBlank())
                ? code
                : "BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    protected LocalDateTime timestamp() {
        return (now != null) ? now : LocalDateTime.now();
    }
}
