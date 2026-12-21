package gr.tuc.tuclines.model.booking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.Customer;

/**
 * «entity» Booking — κράτηση πελάτη ή πρακτορείου. Οι μέθοδοι μετάβασης ακολουθούν
 * το state machine της Booking (8b). Μη επιτρεπτή μετάβαση προκαλεί IllegalStateException.
 */
public class Booking {

    private final String code;
    private final LocalDateTime createdAt;
    private final LocalDateTime holdExpiresAt;
    private BookingStatus status = BookingStatus.HELD;
    private final SalesChannel salesChannel;
    private double totalAmount;

    /** Booking 0..* — αφορά — 1 Sailing */
    private final Sailing sailing;
    /** Customer 0..1 — πραγματοποιεί — 0..* Booking (null για πώληση από εκδοτήριο χωρίς λογαριασμό, ή για πρακτορείο) */
    private final Customer customer;
    /** Agency 0..1 — πραγματοποιεί — 0..* Booking */
    private final Agency agency;
    /** Booking 0..* — χρησιμοποιεί — 0..1 PromoCode */
    private PromoCode promoCode;

    /** ΠΡΟΣΘΗΚΗ (εκτός διαγράμματος): agencyRef. Τα ISSUE/CANCEL αναφέρονται στην κράτηση μέσω αυτού. */
    private final String agencyRef;
    /**
     * ΠΡΟΣΘΗΚΗ (εκτός διαγράμματος): ποσότητες που δεσμεύονται από ένα RESERVE πρακτορείου. Το RESERVE
     * δίνει κατηγορίες και ποσότητες χωρίς επιβάτες. Οι επιβάτες έρχονται αργότερα με το ISSUE,
     * το οποίο αναφέρεται σε γραμμή του RESERVE βάσει θέσης, οπότε οι γραμμές διατηρούνται με τη σειρά τους.
     */
    private final List<Map.Entry<SeatCategory, Integer>> reservedLines = new ArrayList<>();
    private final Map<VehicleType, Integer> reservedVehicles = new EnumMap<>(VehicleType.class);

    /** Booking 1 ◆— περιλαμβάνει — 1..* Passenger */
    private final List<Passenger> passengers = new ArrayList<>();
    /** Booking 1 ◆— περιλαμβάνει — 0..* Vehicle */
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final List<Ticket> tickets = new ArrayList<>();
    /** FinancialTransaction 0..* — αφορά — 0..1 Booking */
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

    /** Κράτηση από τον ιστότοπο (WEB) ή το εκδοτήριο (BOOKING_OFFICE). Δεσμεύεται για holdDuration λεπτά (FR-BK-05). */
    public static Booking forCustomer(String code, Sailing sailing, Customer customer,
                                      SalesChannel channel, LocalDateTime now) {
        if (channel == SalesChannel.AGENCY) {
            throw new IllegalArgumentException("For agencies use forAgency");
        }
        if (channel == SalesChannel.WEB && customer == null) {
            throw new IllegalArgumentException("A web booking needs a logged-in customer");
        }
        LocalDateTime hold = now.plusMinutes(OperatingPolicy.getInstance().getHoldDuration());
        return new Booking(code, sailing, customer, null, null, channel, now, hold);
    }

    /** Κράτηση πρακτορείου: λήγει 24 ώρες αργότερα, ή 6 ώρες πριν την αναχώρηση αν αυτό συμβαίνει νωρίτερα (BR-06). */
    public static Booking forAgency(String code, Sailing sailing, Agency agency, String agencyRef, LocalDateTime now) {
        Objects.requireNonNull(agency, "agency");
        if (agencyRef == null || agencyRef.isBlank()) {
            throw new IllegalArgumentException("agencyRef is required");
        }
        LocalDateTime after24h = now.plusHours(BusinessRules.AGENCY_HOLD_HOURS);
        LocalDateTime before6h = sailing.getEstimatedDeparture().minusHours(BusinessRules.AGENCY_HOLD_HOURS_BEFORE_DEPARTURE);
        LocalDateTime hold = after24h.isBefore(before6h) ? after24h : before6h;
        return new Booking(code, sailing, null, agency, agencyRef, SalesChannel.AGENCY, now, hold);
    }

    // ------------------------------------------------------------------
    // [Lab 7 — DAO] Χρησιμοποιείται μόνο από το FsBookingDao, για ανακατασκευή κράτησης από το αρχείο της
    // ------------------------------------------------------------------

    /** Δημιουργεί την κράτηση σε κατάσταση HELD. Το DAO προσθέτει τα περιεχόμενά της και έπειτα καλεί {@link #restoreState}. */
    public static Booking restore(String code, Sailing sailing, Customer customer, Agency agency, String agencyRef,
                                  SalesChannel channel, LocalDateTime createdAt, LocalDateTime holdExpiresAt) {
        return new Booking(code, sailing, customer, agency, agencyRef, channel, createdAt, holdExpiresAt);
    }

    /** Επαναφέρει ένα εισιτήριο με τα ποσά με τα οποία εκδόθηκε. Δίνεται ακριβώς ένα εκ των passenger ή vehicle. */
    public void restoreTicket(String number, Passenger passenger, Vehicle vehicle,
                              double fare, double discount, double fee, TicketStatus ticketStatus) {
        Ticket ticket = passenger != null
                ? TicketFactory.createTicket(number, passenger)
                : TicketFactory.createTicket(number, vehicle);
        ticket.restore(fare, discount, fee, ticketStatus);
        tickets.add(ticket);
    }

    /** Επαναφέρει την τελική κατάσταση και το συνολικό ποσό της κράτησης κατά τη φόρτωση από το DAO. */
    public void restoreState(BookingStatus status, double totalAmount) {
        this.status = Objects.requireNonNull(status, "status");
        this.totalAmount = totalAmount;
    }

    // ------------------------------------------------------------------
    // Περιεχόμενα της κράτησης (μόνο σε κατάσταση HELD)
    // ------------------------------------------------------------------

    /** Προσθέτει επιβάτη στην κράτηση ενόσω βρίσκεται σε κατάσταση HELD (BR-03). */
    public void addPassenger(Passenger passenger) {
        requireStatus(BookingStatus.HELD, "addPassenger");
        if (passengers.size() >= BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalStateException("At most " + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " passengers per booking (BR-03)");
        }
        passenger.attachTo(this);
        passengers.add(passenger);
    }

    /** Προσθέτει όχημα στην κράτηση εφόσον ο οδηγός είναι έγκυρος επιβάτης της (BR-03). */
    public void addVehicle(Vehicle vehicle) {
        requireStatus(BookingStatus.HELD, "addVehicle");
        Passenger driver = vehicle.getDriver();
        String problem = null;
        if (!passengers.contains(driver)) {
            problem = "The driver must be a passenger of the booking (BR-03)";
        } else if (!driver.occupiesSeat()) {
            problem = "An infant cannot be a driver";
        }
        if (problem != null) {
            driver.setDrivenVehicle(null); // το όχημα απορρίπτεται: ο επιβάτης δεν είναι πλέον οδηγός του
            throw new IllegalArgumentException(problem);
        }
        vehicle.attachTo(this);
        vehicles.add(vehicle);
    }

    /**
     * Αφαιρεί τους επιβάτες και τα οχήματα μιας κράτησης HELD. Χρησιμοποιείται όταν η κατασκευή ή η έκδοσή της
     * αποτύχει στη μέση, ώστε η κράτηση να επιστρέψει στην προηγούμενη κατάσταση (ένα RESERVE πρακτορείου
     * διατηρεί τις ποσότητές του).
     */
    public void clearContents() {
        requireStatus(BookingStatus.HELD, "clearContents");
        for (Vehicle v : vehicles) {
            v.detach();
        }
        for (Passenger p : passengers) {
            p.detach();
        }
        vehicles.clear();
        passengers.clear();
        totalAmount = 0.0;
    }

    /**
     * Απορρίπτει μια κράτηση HELD που δεν ολοκληρώθηκε ποτέ (π.χ. απέτυχε ο builder της): αποδεσμεύει
     * τα περιεχόμενά της και την αφαιρεί από το δρομολόγιο, τον πελάτη και το πρακτορείο, ώστε να μην δεσμεύει θέσεις.
     */
    public void discard() {
        requireStatus(BookingStatus.HELD, "discard");
        clearContents();
        sailing.removeBooking(this);
        if (customer != null) {
            customer.removeBooking(this);
        }
        if (agency != null) {
            agency.removeBooking(this);
        }
        status = BookingStatus.EXPIRED;
    }

    /** RESERVE πρακτορείου: δεσμεύει ποσότητα ανά κατηγορία θέσης, χωρίς επιβάτες. */
    public void reserve(SeatCategory category, int quantity) {
        requireStatus(BookingStatus.HELD, "reserve");
        if (quantity <= 0) {
            throw new IllegalArgumentException("The quantity must be positive");
        }
        reservedLines.add(Map.entry(category, quantity));
    }

    /** RESERVE πρακτορείου: δεσμεύει ποσότητα οχημάτων ανά τύπο. */
    public void reserve(VehicleType type, int quantity) {
        requireStatus(BookingStatus.HELD, "reserve");
        if (quantity <= 0) {
            throw new IllegalArgumentException("The quantity must be positive");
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

    /** Το άθροισμα των τελών έκδοσης (δεν επιστρέφονται όταν ακυρώνει ο πελάτης, BR-04). */
    public double totalFees() {
        double fees = passengers.stream().mapToDouble(Passenger::fee).sum()
                + vehicles.size() * BusinessRules.TICKET_FEE;
        return BusinessRules.round2(fees);
    }

    /**
     * Το ποσό που εξακολουθεί να είναι πληρωμένο: τα εισιτήρια που δεν έχουν ακυρωθεί. Είναι μικρότερο
     * από το totalAmount μετά από μερική ακύρωση (CANCEL) πρακτορείου. Πριν την πληρωμή ισούται με το totalAmount.
     */
    public double activeAmount() {
        if (tickets.isEmpty()) {
            return totalAmount;
        }
        return BusinessRules.round2(activeTickets().mapToDouble(Ticket::finalPrice).sum());
    }

    /** Τα τέλη των εισιτηρίων που δεν έχουν ακυρωθεί (πριν την πληρωμή: όλα τα τέλη). */
    public double activeFees() {
        if (tickets.isEmpty()) {
            return totalFees();
        }
        return BusinessRules.round2(activeTickets().mapToDouble(Ticket::getFee).sum());
    }

    // ------------------------------------------------------------------
    // Μεταβάσεις (Booking state machine)
    // ------------------------------------------------------------------

    /** HELD -> PAID: εκδίδει e-tickets για κάθε επιβάτη και όχημα (FR-BK-09). */
    public void confirmPayment(LocalDateTime now) {
        requireStatus(BookingStatus.HELD, "confirmPayment");
        if (isExpired(now)) {
            throw new IllegalStateException("The hold of booking " + code + " has expired");
        }
        if (passengers.isEmpty()) {
            throw new IllegalStateException("The booking needs at least one passenger (BR-03)");
        }
        calculateTotal();
        // [Lab 6 — Factory] το TicketFactory αποφασίζει ποια υποκλάση Ticket λαμβάνει κάθε επιβάτης και όχημα
        for (int i = 0; i < passengers.size(); i++) {
            tickets.add(TicketFactory.createTicket(code + "-P" + (i + 1), passengers.get(i)));
        }
        for (int i = 0; i < vehicles.size(); i++) {
            tickets.add(TicketFactory.createTicket(code + "-V" + (i + 1), vehicles.get(i)));
        }
        status = BookingStatus.PAID;
    }

    /** Ελέγχει αν έχει λήξει η δέσμευση (hold) της κράτησης τη δεδομένη χρονική στιγμή. */
    public boolean isExpired(LocalDateTime now) {
        return status == BookingStatus.HELD && !now.isBefore(holdExpiresAt);
    }

    /** HELD -> EXPIRED: αποδεσμεύει τις θέσεις. */
    public void expire() {
        requireStatus(BookingStatus.HELD, "expire");
        status = BookingStatus.EXPIRED;
    }

    /**
     * PAID -> CANCELLED: από τον πελάτη ή το πρακτορείο, ή επειδή η εταιρεία ακύρωσε το δρομολόγιο.
     * Η επιστροφή χρημάτων (refund) υπολογίζεται πριν από αυτή την κλήση, από τη RefundStrategy του PaymentController.
     * Επιτρέπεται επίσης από HELD, για CANCEL πρακτορείου πριν το ISSUE (εκτός του 8b).
     */
    public void cancel() {
        if (status != BookingStatus.PAID && status != BookingStatus.HELD) {
            throw illegal("cancel");
        }
        tickets.stream().filter(t -> t.getStatus() == TicketStatus.ISSUED).forEach(Ticket::cancel);
        status = BookingStatus.CANCELLED;
    }

    /**
     * ΠΡΟΣΘΗΚΗ (εκτός διαγράμματος): PAID -> COMPLETED ή NO_SHOW κατά τον απόπλου του πλοίου.
     * Γίνεται COMPLETED αν επιβιβάστηκε τουλάχιστον ένας επιβάτης.
     */
    public void onSailingDeparted() {
        requireStatus(BookingStatus.PAID, "onSailingDeparted");
        boolean anyBoarded = passengers.stream().anyMatch(Passenger::isBoarded);
        status = anyBoarded ? BookingStatus.COMPLETED : BookingStatus.NO_SHOW;
    }

    // ------------------------------------------------------------------
    // Χωρητικότητα
    // ------------------------------------------------------------------

    /** Ελέγχει αν η κράτηση δεσμεύει θέσεις στο απόθεμα του δρομολογίου (HELD ή PAID). */
    public boolean holdsCapacity() {
        return status == BookingStatus.HELD || status == BookingStatus.PAID;
    }

    /**
     * Μονάδες της κατηγορίας: θέσεις, ή καμπίνες για CABIN_2/CABIN_4 (μία καμπίνα = μία μονάδα).
     * Σε κράτηση PAID μετρούν μόνο οι επιβάτες των οποίων το εισιτήριο δεν έχει ακυρωθεί, και οι
     * ποσότητες του RESERVE πρακτορείου δεν μετρούν πλέον: το ISSUE τις μετέτρεψε σε εισιτήρια.
     */
    public int unitsOf(SeatCategory category) {
        List<Passenger> counted = status == BookingStatus.PAID ? getActivePassengers() : passengers;
        int fromPassengers;
        if (category.isCabin()) {
            Set<Cabin> cabins = new HashSet<>();
            int unassigned = 0;
            for (Passenger p : counted) {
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
            fromPassengers = (int) counted.stream()
                    .filter(p -> p.getSeatCategory() == category && p.occupiesSeat())
                    .count();
        }
        if (status == BookingStatus.PAID) {
            return fromPassengers;
        }
        return Math.max(fromPassengers, getReservedSeats().getOrDefault(category, 0));
    }

    /** Επιστρέφει τις μονάδες οχημάτων ανά τύπο που δεσμεύει η κράτηση. */
    public int unitsOf(VehicleType type) {
        List<Vehicle> counted = status == BookingStatus.PAID ? getActiveVehicles() : vehicles;
        int fromVehicles = (int) counted.stream().filter(v -> v.getType() == type).count();
        if (status == BookingStatus.PAID) {
            return fromVehicles;
        }
        return Math.max(fromVehicles, reservedVehicles.getOrDefault(type, 0));
    }

    /** Οι επιβάτες των οποίων το εισιτήριο δεν έχει ακυρωθεί (όλοι πριν την πληρωμή). */
    public List<Passenger> getActivePassengers() {
        List<Passenger> active = new ArrayList<>();
        for (Passenger p : passengers) {
            if (!hasCancelledTicket(p, null)) {
                active.add(p);
            }
        }
        return Collections.unmodifiableList(active);
    }

    /** Τα οχήματα των οποίων το εισιτήριο δεν έχει ακυρωθεί (όλα πριν την πληρωμή). */
    public List<Vehicle> getActiveVehicles() {
        List<Vehicle> active = new ArrayList<>();
        for (Vehicle v : vehicles) {
            if (!hasCancelledTicket(null, v)) {
                active.add(v);
            }
        }
        return Collections.unmodifiableList(active);
    }

    /** Η συνολική ποσότητα που δεσμεύει το RESERVE σε κάθε κατηγορία θέσης. */
    public Map<SeatCategory, Integer> getReservedSeats() {
        Map<SeatCategory, Integer> totals = new EnumMap<>(SeatCategory.class);
        for (Map.Entry<SeatCategory, Integer> line : reservedLines) {
            totals.merge(line.getKey(), line.getValue(), Integer::sum);
        }
        return totals;
    }

    private boolean hasCancelledTicket(Passenger passenger, Vehicle vehicle) {
        for (Ticket t : tickets) {
            boolean mine = passenger != null ? t.getPassenger() == passenger : t.getVehicle() == vehicle;
            if (mine) {
                return t.getStatus() == TicketStatus.CANCELLED;
            }
        }
        return false;
    }

    private Stream<Ticket> activeTickets() {
        return tickets.stream().filter(t -> t.getStatus() != TicketStatus.CANCELLED);
    }

    /** Καταχωρεί οικονομική συναλλαγή που αφορά την κράτηση. */
    public void addTransaction(FinancialTransaction transaction) {
        if (transaction.getBooking() != this) {
            throw new IllegalArgumentException("The transaction concerns another booking");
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
        return new IllegalStateException("Transition " + transition + "() not allowed from " + status + " (" + code + ")");
    }

    // Getters της κράτησης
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
    public List<Map.Entry<SeatCategory, Integer>> getReservedLines() { return Collections.unmodifiableList(reservedLines); }
    public Map<VehicleType, Integer> getReservedVehicles() { return Collections.unmodifiableMap(reservedVehicles); }
    public List<Passenger> getPassengers() { return Collections.unmodifiableList(passengers); }
    public List<Vehicle> getVehicles() { return Collections.unmodifiableList(vehicles); }
    public List<Ticket> getTickets() { return Collections.unmodifiableList(tickets); }
    public List<FinancialTransaction> getTransactions() { return Collections.unmodifiableList(transactions); }

    @Override
    public String toString() {
        return code + " " + sailing.getId() + " [" + status + "] " + totalAmount + " EUR";
    }
}
