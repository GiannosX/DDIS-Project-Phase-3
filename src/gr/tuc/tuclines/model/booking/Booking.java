package gr.tuc.tuclines.model.booking;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.users.Customer;

/**
 * «entity» Booking — κράτηση πελάτη ή πρακτορείου. Οι μέθοδοι μετάβασης ακολουθούν το
 * Booking state machine (8β). Μια μη επιτρεπτή μετάβαση πετά IllegalStateException.
 */
public class Booking {

    private final String code;
    private final LocalDateTime createdAt;
    private final LocalDateTime holdExpiresAt;
    private BookingStatus status = BookingStatus.HELD;
    private final SalesChannel salesChannel;
    private double totalAmount;

    /** Booking 0..* — made for — 1 Sailing */
    private final Sailing sailing;
    /** Customer 0..1 — makes — 0..* Booking (null για πώληση εκδοτηρίου χωρίς λογαριασμό ή για πρακτορείο) */
    private final Customer customer;
    /** Agency 0..1 — makes — 0..* Booking */
    private final Agency agency;
    /** Booking 0..* — uses — 0..1 PromoCode */
    private PromoCode promoCode;

    /** ΠΡΟΣΘΗΚΗ (όχι στο diagram): agencyRef. Τα ISSUE/CANCEL αναφέρονται στην κράτηση με αυτό. */
    private final String agencyRef;
    /**
     * ΠΡΟΣΘΗΚΗ (όχι στο diagram): ποσότητες που δέσμευσε ένα RESERVE πρακτορείου. Το RESERVE
     * δίνει κατηγορίες και πλήθος χωρίς επιβάτες. Οι επιβάτες έρχονται αργότερα με το ISSUE.
     */
    private final Map<SeatCategory, Integer> reservedSeats = new EnumMap<>(SeatCategory.class);
    private final Map<VehicleType, Integer> reservedVehicles = new EnumMap<>(VehicleType.class);

    /** Booking 1 ◆— includes — 1..* Passenger */
    private final List<Passenger> passengers = new ArrayList<>();
    /** Booking 1 ◆— includes — 0..* Vehicle */
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final List<Ticket> tickets = new ArrayList<>();
    /** FinancialTransaction 0..* — concerns — 0..1 Booking */
    private final List<FinancialTransaction> transactions = new ArrayList<>();

    private Booking(String code, Sailing sailing, Customer customer, Agency agency, String agencyRef,
                    SalesChannel channel, LocalDateTime createdAt, LocalDateTime holdExpiresAt) {
        this.code = Objects.requireNonNull(code, "code");
        this.sailing = Objects.requireNonNull(sailing, "sailing");
        this.customer = customer;
        this.agency = agency;
        this.agencyRef = agencyRef;
        this.salesChannel = Objects.requireNonNull(channel, "channel");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.holdExpiresAt = holdExpiresAt;
        sailing.addBooking(this);
        if (customer != null) {
            customer.addBooking(this);
        }
        if (agency != null) {
            agency.addBooking(this);
        }
    }

    /** Κράτηση από ιστότοπο ή εκδοτήριο. Δέσμευση για holdDuration λεπτά (FR-BK-05). */
    public static Booking forCustomer(String code, Sailing sailing, Customer customer,
                                      SalesChannel channel, LocalDateTime now) {
        if (channel == SalesChannel.AGENCY) {
            throw new IllegalArgumentException("Για πρακτορεία χρησιμοποιήστε forAgency");
        }
        if (channel == SalesChannel.WEB && customer == null) {
            throw new IllegalArgumentException("Η κράτηση από τον ιστότοπο απαιτεί συνδεδεμένο πελάτη");
        }
        LocalDateTime hold = now.plusMinutes(OperatingPolicy.getInstance().getHoldDuration());
        return new Booking(code, sailing, customer, null, null, channel, now, hold);
    }

    /** Κράτηση πρακτορείου: λήγει 24 ώρες μετά, ή 6 ώρες πριν την αναχώρηση αν είναι νωρίτερα (BR-06). */
    public static Booking forAgency(String code, Sailing sailing, Agency agency, String agencyRef, LocalDateTime now) {
        Objects.requireNonNull(agency, "agency");
        if (agencyRef == null || agencyRef.isBlank()) {
            throw new IllegalArgumentException("Απαιτείται agencyRef");
        }
        LocalDateTime after24h = now.plusHours(BusinessRules.AGENCY_HOLD_HOURS);
        LocalDateTime before6h = sailing.getEstimatedDeparture().minusHours(BusinessRules.AGENCY_HOLD_HOURS_BEFORE_DEPARTURE);
        LocalDateTime hold = after24h.isBefore(before6h) ? after24h : before6h;
        return new Booking(code, sailing, null, agency, agencyRef, SalesChannel.AGENCY, now, hold);
    }

    // ------------------------------------------------------------------
    // Σύνθεση της κράτησης (μόνο σε Held)
    // ------------------------------------------------------------------

    public void addPassenger(Passenger passenger) {
        requireStatus(BookingStatus.HELD, "addPassenger");
        if (passengers.size() >= BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalStateException("Έως " + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " επιβάτες ανά κράτηση (BR-03)");
        }
        passenger.attachTo(this);
        passengers.add(passenger);
    }

    public void addVehicle(Vehicle vehicle) {
        requireStatus(BookingStatus.HELD, "addVehicle");
        Passenger driver = vehicle.getDriver();
        String problem = null;
        if (!passengers.contains(driver)) {
            problem = "Ο οδηγός πρέπει να είναι επιβάτης της κράτησης (BR-03)";
        } else if (!driver.occupiesSeat()) {
            problem = "Βρέφος δεν μπορεί να είναι οδηγός";
        }
        if (problem != null) {
            driver.setDrivenVehicle(null); // το όχημα απορρίπτεται: ο επιβάτης δεν είναι πια οδηγός του
            throw new IllegalArgumentException(problem);
        }
        vehicle.attachTo(this);
        vehicles.add(vehicle);
    }

    /** RESERVE πρακτορείου: δέσμευση πλήθους ανά κατηγορία, χωρίς επιβάτες. */
    public void reserve(SeatCategory category, int quantity) {
        requireStatus(BookingStatus.HELD, "reserve");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Η ποσότητα πρέπει να είναι θετική");
        }
        reservedSeats.merge(category, quantity, Integer::sum);
    }

    public void reserve(VehicleType type, int quantity) {
        requireStatus(BookingStatus.HELD, "reserve");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Η ποσότητα πρέπει να είναι θετική");
        }
        reservedVehicles.merge(type, quantity, Integer::sum);
    }

    public void setPromoCode(PromoCode promoCode) {
        requireStatus(BookingStatus.HELD, "setPromoCode");
        this.promoCode = promoCode;
    }

    // ------------------------------------------------------------------
    // Ποσά
    // ------------------------------------------------------------------

    /** Σύνολο: ναύλοι μετά τις εκπτώσεις + τέλος ανά εισιτήριο (FR-BK-02, FR-BK-03). */
    public double calculateTotal() {
        double sum = 0;
        for (Passenger p : passengers) {
            sum += p.calculateFare() + p.fee();
        }
        for (Vehicle v : vehicles) {
            sum += v.calculateFare() + BusinessRules.TICKET_FEE;
        }
        totalAmount = BusinessRules.round2(sum);
        return totalAmount;
    }

    /** Το άθροισμα των τελών (δεν επιστρέφεται σε ακύρωση από τον πελάτη, BR-04). */
    public double totalFees() {
        double fees = passengers.stream().mapToDouble(Passenger::fee).sum()
                + vehicles.size() * BusinessRules.TICKET_FEE;
        return BusinessRules.round2(fees);
    }

    /**
     * Το ποσό που επιστρέφεται αν ακυρωθεί τώρα (BR-04, BR-05, FR-PAY-03, FR-PAY-04):
     * <ul>
     *   <li>ακύρωση δρομολογίου από την εταιρεία ή καθυστέρηση ≥ freeCancelDelayLimit: 100% + τέλος</li>
     *   <li>πάνω από 7 ημέρες πριν: 90% του ναύλου</li>
     *   <li>από 7 ημέρες έως 24 ώρες πριν: 50% του ναύλου</li>
     *   <li>λιγότερο από 24 ώρες πριν: 0%</li>
     * </ul>
     */
    public double calculateRefund(LocalDateTime now) {
        if (status != BookingStatus.PAID && status != BookingStatus.CANCELLED) {
            return 0.0;
        }
        if (sailing.getStatus() == SailingStatus.CANCELLED
                || sailing.delayMinutes() >= OperatingPolicy.getInstance().getFreeCancelDelayLimit()) {
            return totalAmount;
        }
        double fareOnly = totalAmount - totalFees();
        Duration untilDeparture = Duration.between(now, sailing.getEstimatedDeparture());
        double rate;
        if (untilDeparture.compareTo(Duration.ofDays(7)) > 0) {
            rate = BusinessRules.REFUND_MORE_THAN_7_DAYS;
        } else if (untilDeparture.compareTo(Duration.ofHours(24)) >= 0) {
            rate = BusinessRules.REFUND_7_DAYS_TO_24_HOURS;
        } else {
            rate = BusinessRules.REFUND_LESS_THAN_24_HOURS;
        }
        return BusinessRules.round2(fareOnly * rate);
    }

    // ------------------------------------------------------------------
    // Μεταβάσεις (Booking state machine)
    // ------------------------------------------------------------------

    /** Held → Paid: έκδοση e-tickets για κάθε επιβάτη και όχημα (FR-BK-09). */
    public void confirmPayment(LocalDateTime now) {
        requireStatus(BookingStatus.HELD, "confirmPayment");
        if (isExpired(now)) {
            throw new IllegalStateException("Η δέσμευση της κράτησης " + code + " έχει λήξει");
        }
        if (passengers.isEmpty()) {
            throw new IllegalStateException("Η κράτηση χρειάζεται τουλάχιστον έναν επιβάτη (BR-03)");
        }
        calculateTotal();
        for (int i = 0; i < passengers.size(); i++) {
            tickets.add(Ticket.forPassenger(code + "-P" + (i + 1), passengers.get(i)));
        }
        for (int i = 0; i < vehicles.size(); i++) {
            tickets.add(Ticket.forVehicle(code + "-V" + (i + 1), vehicles.get(i)));
        }
        status = BookingStatus.PAID;
    }

    public boolean isExpired(LocalDateTime now) {
        return status == BookingStatus.HELD && !now.isBefore(holdExpiresAt);
    }

    /** Held → Expired: αποδέσμευση θέσεων. */
    public void expire() {
        requireStatus(BookingStatus.HELD, "expire");
        status = BookingStatus.EXPIRED;
    }

    /**
     * Paid → Cancelled: από πελάτη ή πρακτορείο, ή επειδή η εταιρεία ακύρωσε το δρομολόγιο.
     * Το ποσό της επιστροφής το δίνει το {@link #calculateRefund(LocalDateTime)}, πριν την κλήση.
     * Επιτρέπεται και από Held, για το CANCEL πρακτορείου πριν το ISSUE (δεν υπάρχει στο 8β).
     */
    public void cancel() {
        if (status != BookingStatus.PAID && status != BookingStatus.HELD) {
            throw illegal("cancel");
        }
        tickets.stream().filter(t -> t.getStatus() == TicketStatus.ISSUED).forEach(Ticket::cancel);
        status = BookingStatus.CANCELLED;
    }

    /**
     * ΠΡΟΣΘΗΚΗ (όχι στο diagram): Paid → Completed ή NoShow όταν αναχωρήσει το πλοίο.
     * Completed αν επιβιβάστηκε τουλάχιστον ένας επιβάτης.
     */
    public void onSailingDeparted() {
        requireStatus(BookingStatus.PAID, "onSailingDeparted");
        boolean anyBoarded = passengers.stream().anyMatch(Passenger::isBoarded);
        status = anyBoarded ? BookingStatus.COMPLETED : BookingStatus.NO_SHOW;
    }

    // ------------------------------------------------------------------
    // Χωρητικότητα
    // ------------------------------------------------------------------

    /** Κρατά θέσεις στο απόθεμα του δρομολογίου; (Held ή Paid) */
    public boolean holdsCapacity() {
        return status == BookingStatus.HELD || status == BookingStatus.PAID;
    }

    /** Μονάδες της κατηγορίας: θέσεις, ή καμπίνες για CABIN_2/CABIN_4 (μια καμπίνα = μία μονάδα). */
    public int unitsOf(SeatCategory category) {
        int fromPassengers;
        if (category.isCabin()) {
            Set<Cabin> cabins = new HashSet<>();
            int unassigned = 0;
            for (Passenger p : passengers) {
                if (p.getSeatCategory() == category && p.occupiesSeat()) {
                    if (p.getCabin() != null) {
                        cabins.add(p.getCabin());
                    } else {
                        unassigned++;
                    }
                }
            }
            fromPassengers = cabins.size() + unassigned;
        } else {
            fromPassengers = (int) passengers.stream()
                    .filter(p -> p.getSeatCategory() == category && p.occupiesSeat())
                    .count();
        }
        return Math.max(fromPassengers, reservedSeats.getOrDefault(category, 0));
    }

    public int unitsOf(VehicleType type) {
        int fromVehicles = (int) vehicles.stream().filter(v -> v.getType() == type).count();
        return Math.max(fromVehicles, reservedVehicles.getOrDefault(type, 0));
    }

    public void addTransaction(FinancialTransaction transaction) {
        if (transaction.getBooking() != this) {
            throw new IllegalArgumentException("Η κίνηση αφορά άλλη κράτηση");
        }
        if (!transactions.contains(transaction)) {
            transactions.add(transaction);
        }
    }

    private void requireStatus(BookingStatus expected, String transition) {
        if (status != expected) {
            throw illegal(transition);
        }
    }

    private IllegalStateException illegal(String transition) {
        return new IllegalStateException("Μη επιτρεπτή μετάβαση " + transition + "() από " + status + " (" + code + ")");
    }

    public String getCode() { return code; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getHoldExpiresAt() { return holdExpiresAt; }
    public BookingStatus getStatus() { return status; }
    public SalesChannel getSalesChannel() { return salesChannel; }
    public double getTotalAmount() { return totalAmount; }
    public Sailing getSailing() { return sailing; }
    public Customer getCustomer() { return customer; }
    public Agency getAgency() { return agency; }
    public PromoCode getPromoCode() { return promoCode; }
    public String getAgencyRef() { return agencyRef; }
    public Map<SeatCategory, Integer> getReservedSeats() { return Collections.unmodifiableMap(reservedSeats); }
    public Map<VehicleType, Integer> getReservedVehicles() { return Collections.unmodifiableMap(reservedVehicles); }
    public List<Passenger> getPassengers() { return Collections.unmodifiableList(passengers); }
    public List<Vehicle> getVehicles() { return Collections.unmodifiableList(vehicles); }
    public List<Ticket> getTickets() { return Collections.unmodifiableList(tickets); }
    public List<FinancialTransaction> getTransactions() { return Collections.unmodifiableList(transactions); }

    @Override
    public String toString() {
        return code + " " + sailing.getId() + " [" + status + "] " + totalAmount + " €";
    }
}
