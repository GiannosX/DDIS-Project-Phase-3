package gr.tuc.tuclines.controller.booking;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.persistence.dao.BookingDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/**
 * «control» Αναζήτηση δρομολογίων, κράτηση, δέσμευση 15' (FR-BK-01..09, NFR-07).
 */
public class BookingController {

    private final SailingDAO sailingDAO;
    private final BookingDAO bookingDAO;
    private final FareCalculator fareCalculator;

    /** Δημιουργεί τον controller κρατήσεων με τα DAO από το {@link DAOFactory}. */
    public BookingController(DAOFactory daoFactory) {
        Objects.requireNonNull(daoFactory, "daoFactory");
        this.sailingDAO = daoFactory.getSailingDAO();
        this.bookingDAO = daoFactory.getBookingDAO();
        this.fareCalculator = new FareCalculator();
    }

    /** Συμβόλαιο (Ρόλος 5): Αναζήτηση διαθέσιμων δρομολογίων (FR-BK-01). */
    public List<Sailing> search(String fromPortCode, String toPortCode, LocalDate date) {
        return search(fromPortCode, toPortCode, date, LocalDateTime.now());
    }

    /** Αναζήτηση δρομολογίων σε συγκεκριμένη εικονική ώρα (για προσομοίωση / tests). */
    public List<Sailing> search(String fromPortCode, String toPortCode, LocalDate date, LocalDateTime now) {
        Objects.requireNonNull(fromPortCode, "fromPortCode");
        Objects.requireNonNull(toPortCode, "toPortCode");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(now, "now");

        return sailingDAO.loadSailings().stream()
                .filter(s -> s.getRoute().getDeparturePort().getCode().equalsIgnoreCase(fromPortCode))
                .filter(s -> s.getRoute().getArrivalPort().getCode().equalsIgnoreCase(toPortCode))
                .filter(s -> s.getEstimatedDeparture().toLocalDate().equals(date))
                .filter(s -> s.salesOpen(now, false))
                .sorted(Comparator.comparing(Sailing::getEstimatedDeparture))
                .collect(Collectors.toList());
    }

    /**
     * Δημιουργία κράτησης πελάτη με προσωρινή δέσμευση 15' (FR-BK-05..08).
     * synchronized: αποτρέπει διπλοκρατήσεις της ίδιας θέσης (NFR-07).
     * [Lab 9 — Builder] Director: ξέρει ποια κράτηση θέλουμε και τη ζητάει από τον {@link CustomerBookingBuilder}.
     */
    public synchronized Booking createBooking(Sailing sailing, Customer customer, SalesChannel channel,
                                              List<Passenger> passengers, Map<Passenger, Cabin> cabinAssignments,
                                              List<Vehicle> vehicles, PromoCode promoCode, LocalDateTime now) {
        Objects.requireNonNull(sailing, "sailing");
        Objects.requireNonNull(passengers, "passengers");
        LocalDateTime timestamp = (now != null) ? now : LocalDateTime.now();
        boolean hasVehicles = vehicles != null && !vehicles.isEmpty();

        // 1. Έλεγχος αν οι πωλήσεις είναι ανοιχτές (30' επιβάτες / 60' οχήματα, FR-CHK-03/04)
        if (!sailing.salesOpen(timestamp, hasVehicles)) {
            throw new IllegalStateException("Οι πωλήσεις για το δρομολόγιο " + sailing.getId() + " έχουν κλείσει");
        }

        // 2. Έλεγχος διαθεσιμότητας θέσεων/καμπινών & οχημάτων πριν τη δέσμευση (NFR-07)
        checkSeatAvailability(sailing, passengers, cabinAssignments);
        if (hasVehicles) {
            checkVehicleAvailability(sailing, vehicles);
        }

        // 3. Σύνθεση μέσω Builder (ελέγχει BR-03: 1-9 επιβάτες, οδηγός οχήματος).
        //    Αν απορριφθεί κάποιο μέρος, η κράτηση απορρίπτεται ολόκληρη και δεν κρατά θέσεις.
        BookingBuilder builder = new CustomerBookingBuilder()
                .forCustomer(customer, channel)
                .forSailing(sailing)
                .withPromoCode(promoCode)
                .createdAt(timestamp);

        for (Passenger p : passengers) {
            Cabin cabin = (cabinAssignments != null) ? cabinAssignments.get(p) : null;
            builder.addPassenger(p, cabin);
        }
        if (hasVehicles) {
            for (Vehicle v : vehicles) {
                builder.addVehicle(v);
            }
        }

        Booking booking = builder.build();
        bookingDAO.storeBooking(booking);
        return booking;
    }

    /** Συμβόλαιο (Ρόλος 3): Λήξη όλων των κρατήσεων πελατών/πρακτορείων που ξεπέρασαν το holdExpiresAt. */
    public synchronized List<Booking> expireHolds(LocalDateTime now) {
        return expireHolds(now, b -> false);
    }

    /**
     * Όπως {@link #expireHolds(LocalDateTime)}, εκτός από τις κρατήσεις με πληρωμή σε εκκρεμότητα:
     * όσο ο πελάτης εγκρίνει μια πληρωμή IRIS, οι θέσεις του μένουν δεσμευμένες (οδηγός §5.4).
     */
    public synchronized List<Booking> expireHolds(LocalDateTime now, Predicate<Booking> paymentPending) {
        Objects.requireNonNull(now, "now");
        List<Booking> expired = new ArrayList<>();
        for (Booking b : bookingDAO.loadBookings()) {
            if (b.getStatus() == BookingStatus.HELD && b.isExpired(now) && !paymentPending.test(b)) {
                b.expire();
                bookingDAO.storeBooking(b);
                expired.add(b);
            }
        }
        return expired;
    }

    /** Λήξη ΜΙΑΣ δέσμευσης: ο πελάτης την εγκατέλειψε ή τελείωσε ο χρόνος της οθόνης πληρωμής (FR-BK-05). */
    public synchronized void expireHold(Booking booking) {
        if (booking.getStatus() == BookingStatus.HELD) {
            booking.expire();
            bookingDAO.storeBooking(booking);
        }
    }

    /** BR-02: κωδικός προσφοράς σε κράτηση που δεν έχει πληρωθεί. false αν ο κωδικός έχει λήξει. */
    public synchronized boolean applyPromoCode(Booking booking, PromoCode promoCode, LocalDateTime now) {
        if (!promoCode.isActive(now.toLocalDate())) {
            return false;
        }
        booking.setPromoCode(promoCode);
        booking.calculateTotal();
        bookingDAO.storeBooking(booking);
        return true;
    }

    /** Αναζητά κράτηση βάσει κωδικού. */
    public Optional<Booking> findBooking(String code) {
        return Optional.ofNullable(bookingDAO.loadBooking(code));
    }

    /** Επιστρέφει αναλυτική σύνοψη κόστους (ναύλος, εκπτώσεις, τέλη, σύνολο) για μια κράτηση. */
    public FareCalculator.Breakdown getCostBreakdown(Booking booking) {
        return fareCalculator.calculate(booking);
    }

    /** Ελέγχει τη διαθεσιμότητα θέσεων και καμπινών για τους επιβάτες της κράτησης. */
    private void checkSeatAvailability(Sailing sailing, List<Passenger> passengers,
                                       Map<Passenger, Cabin> cabinAssignments) {
        Map<SeatCategory, Integer> needed = new EnumMap<>(SeatCategory.class);
        List<Cabin> distinctCabins = new ArrayList<>();

        for (Passenger p : passengers) {
            if (!p.occupiesSeat()) {
                continue; // BR-01: τα βρέφη δεν καταλαμβάνουν θέση
            }
            SeatCategory cat = p.getSeatCategory();
            if (cat.isCabin()) {
                Cabin c = (cabinAssignments != null) ? cabinAssignments.get(p) : null;
                if (c != null) {
                    if (!distinctCabins.contains(c)) {
                        distinctCabins.add(c);
                        needed.merge(cat, 1, Integer::sum);
                    }
                } else {
                    needed.merge(cat, 1, Integer::sum);
                }
            } else {
                needed.merge(cat, 1, Integer::sum);
            }
        }

        for (Map.Entry<SeatCategory, Integer> entry : needed.entrySet()) {
            int available = sailing.availableSeats(entry.getKey());
            if (available < entry.getValue()) {
                throw new IllegalStateException("Μη επαρκής διαθεσιμότητα για " + entry.getKey()
                        + " (ζητήθηκαν " + entry.getValue() + ", διαθέσιμες " + available + ")");
            }
        }
    }

    /** Ελέγχει τη διαθεσιμότητα χώρων οχημάτων στο γκαράζ του πλοίου. */
    private void checkVehicleAvailability(Sailing sailing, List<Vehicle> vehicles) {
        Map<VehicleType, Integer> needed = new EnumMap<>(VehicleType.class);
        for (Vehicle v : vehicles) {
            needed.merge(v.getType(), 1, Integer::sum);
        }
        for (Map.Entry<VehicleType, Integer> entry : needed.entrySet()) {
            int available = sailing.availableSpaces(entry.getKey());
            if (available < entry.getValue()) {
                throw new IllegalStateException("Μη επαρκής χώρος οχημάτων για " + entry.getKey()
                        + " (ζητήθηκαν " + entry.getValue() + ", διαθέσιμες " + available + ")");
            }
        }
    }
}