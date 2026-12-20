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
 * «entity» Booking — booking of a customer or an agency. The transition methods follow the
 * Booking state machine (8b). A transition that is not allowed throws IllegalStateException.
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
    /** Customer 0..1 — makes — 0..* Booking (null for a ticket office sale without an account, or for an agency) */
    private final Customer customer;
    /** Agency 0..1 — makes — 0..* Booking */
    private final Agency agency;
    /** Booking 0..* — uses — 0..1 PromoCode */
    private PromoCode promoCode;

    /** ADDITION (not in the diagram): agencyRef. ISSUE/CANCEL refer to the booking with it. */
    private final String agencyRef;
    /**
     * ADDITION (not in the diagram): quantities held by an agency RESERVE. The RESERVE
     * gives categories and quantities without passengers. The passengers come later with the ISSUE,
     * which refers to a line of the RESERVE by its position, so the lines are kept as they came.
     */
    private final List<Map.Entry<SeatCategory, Integer>> reservedLines = new ArrayList<>();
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

    /** Booking from the web site or the ticket office. Held for holdDuration minutes (FR-BK-05). */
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

    /** Agency booking: expires 24 hours later, or 6 hours before departure if that is earlier (BR-06). */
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
    // [Lab 7 — DAO] Used only by the FsBookingDao, to make a booking again from its file
    // ------------------------------------------------------------------

    /** The booking as Held. The DAO adds its contents and then calls {@link #restoreState}. */
    public static Booking restore(String code, Sailing sailing, Customer customer, Agency agency, String agencyRef,
                                  SalesChannel channel, LocalDateTime createdAt, LocalDateTime holdExpiresAt) {
        return new Booking(code, sailing, customer, agency, agencyRef, channel, createdAt, holdExpiresAt);
    }

    /** A ticket with the amounts it was issued with. Exactly one of passenger and vehicle is given. */
    public void restoreTicket(String number, Passenger passenger, Vehicle vehicle,
                              double fare, double discount, double fee, TicketStatus ticketStatus) {
        Ticket ticket = passenger != null
                ? TicketFactory.createTicket(number, passenger)
                : TicketFactory.createTicket(number, vehicle);
        ticket.restore(fare, discount, fee, ticketStatus);
        tickets.add(ticket);
    }

    public void restoreState(BookingStatus status, double totalAmount) {
        this.status = Objects.requireNonNull(status, "status");
        this.totalAmount = totalAmount;
    }

    // ------------------------------------------------------------------
    // Contents of the booking (only in Held)
    // ------------------------------------------------------------------

    public void addPassenger(Passenger passenger) {
        requireStatus(BookingStatus.HELD, "addPassenger");
        if (passengers.size() >= BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalStateException("At most " + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " passengers per booking (BR-03)");
        }
        passenger.attachTo(this);
        passengers.add(passenger);
    }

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
            driver.setDrivenVehicle(null); // the vehicle is rejected: the passenger is no longer its driver
            throw new IllegalArgumentException(problem);
        }
        vehicle.attachTo(this);
        vehicles.add(vehicle);
    }

    /**
     * Removes the passengers and vehicles of a Held booking. Used when building or issuing it
     * fails half-way, so that the booking goes back to how it was before (an agency RESERVE
     * keeps its quantities).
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
     * Throws away a Held booking that was never completed (e.g. its builder failed): it releases
     * its contents and leaves the sailing, the customer and the agency, so it holds no seats.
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

    /** Agency RESERVE: holds a quantity per category, without passengers. */
    public void reserve(SeatCategory category, int quantity) {
        requireStatus(BookingStatus.HELD, "reserve");
        if (quantity <= 0) {
            throw new IllegalArgumentException("The quantity must be positive");
        }
        reservedLines.add(Map.entry(category, quantity));
    }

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
    // Amounts
    // ------------------------------------------------------------------

    /** Total: fares after discounts + fee per ticket (FR-BK-02, FR-BK-03). */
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

    /** The sum of the fees (not refunded when the customer cancels, BR-04). */
    public double totalFees() {
        double fees = passengers.stream().mapToDouble(Passenger::fee).sum()
                + vehicles.size() * BusinessRules.TICKET_FEE;
        return BusinessRules.round2(fees);
    }

    /**
     * The amount still paid for: the tickets that are not cancelled. It is smaller than the
     * total after an agency partial CANCEL. Before the payment it is the total.
     */
    public double activeAmount() {
        if (tickets.isEmpty()) {
            return totalAmount;
        }
        return BusinessRules.round2(activeTickets().mapToDouble(Ticket::finalPrice).sum());
    }

    /** The fees of the tickets that are not cancelled (before the payment: all the fees). */
    public double activeFees() {
        if (tickets.isEmpty()) {
            return totalFees();
        }
        return BusinessRules.round2(activeTickets().mapToDouble(Ticket::getFee).sum());
    }

    // ------------------------------------------------------------------
    // Transitions (Booking state machine)
    // ------------------------------------------------------------------

    /** Held -> Paid: issues e-tickets for every passenger and vehicle (FR-BK-09). */
    public void confirmPayment(LocalDateTime now) {
        requireStatus(BookingStatus.HELD, "confirmPayment");
        if (isExpired(now)) {
            throw new IllegalStateException("The hold of booking " + code + " has expired");
        }
        if (passengers.isEmpty()) {
            throw new IllegalStateException("The booking needs at least one passenger (BR-03)");
        }
        calculateTotal();
        // [Lab 6 — Factory] the TicketFactory decides which Ticket subclass each passenger and vehicle gets
        for (int i = 0; i < passengers.size(); i++) {
            tickets.add(TicketFactory.createTicket(code + "-P" + (i + 1), passengers.get(i)));
        }
        for (int i = 0; i < vehicles.size(); i++) {
            tickets.add(TicketFactory.createTicket(code + "-V" + (i + 1), vehicles.get(i)));
        }
        status = BookingStatus.PAID;
    }

    public boolean isExpired(LocalDateTime now) {
        return status == BookingStatus.HELD && !now.isBefore(holdExpiresAt);
    }

    /** Held -> Expired: releases the seats. */
    public void expire() {
        requireStatus(BookingStatus.HELD, "expire");
        status = BookingStatus.EXPIRED;
    }

    /**
     * Paid -> Cancelled: by the customer or the agency, or because the company cancelled the sailing.
     * The refund is calculated before this call, by the RefundStrategy of the PaymentController.
     * Also allowed from Held, for an agency CANCEL before the ISSUE (not in 8b).
     */
    public void cancel() {
        if (status != BookingStatus.PAID && status != BookingStatus.HELD) {
            throw illegal("cancel");
        }
        tickets.stream().filter(t -> t.getStatus() == TicketStatus.ISSUED).forEach(Ticket::cancel);
        status = BookingStatus.CANCELLED;
    }

    /**
     * ADDITION (not in the diagram): Paid -> Completed or NoShow when the ship departs.
     * Completed if at least one passenger boarded.
     */
    public void onSailingDeparted() {
        requireStatus(BookingStatus.PAID, "onSailingDeparted");
        boolean anyBoarded = passengers.stream().anyMatch(Passenger::isBoarded);
        status = anyBoarded ? BookingStatus.COMPLETED : BookingStatus.NO_SHOW;
    }

    // ------------------------------------------------------------------
    // Capacity
    // ------------------------------------------------------------------

    /** Does it hold seats in the stock of the sailing? (Held or Paid) */
    public boolean holdsCapacity() {
        return status == BookingStatus.HELD || status == BookingStatus.PAID;
    }

    /**
     * Units of the category: seats, or cabins for CABIN_2/CABIN_4 (one cabin = one unit).
     * In a Paid booking only the passengers whose ticket is not cancelled count, and the
     * quantities of the agency RESERVE no longer count: the ISSUE turned them into tickets.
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

    public int unitsOf(VehicleType type) {
        List<Vehicle> counted = status == BookingStatus.PAID ? getActiveVehicles() : vehicles;
        int fromVehicles = (int) counted.stream().filter(v -> v.getType() == type).count();
        if (status == BookingStatus.PAID) {
            return fromVehicles;
        }
        return Math.max(fromVehicles, reservedVehicles.getOrDefault(type, 0));
    }

    /** The passengers whose ticket is not cancelled (all of them before the payment). */
    public List<Passenger> getActivePassengers() {
        List<Passenger> active = new ArrayList<>();
        for (Passenger p : passengers) {
            if (!hasCancelledTicket(p, null)) {
                active.add(p);
            }
        }
        return Collections.unmodifiableList(active);
    }

    /** The vehicles whose ticket is not cancelled (all of them before the payment). */
    public List<Vehicle> getActiveVehicles() {
        List<Vehicle> active = new ArrayList<>();
        for (Vehicle v : vehicles) {
            if (!hasCancelledTicket(null, v)) {
                active.add(v);
            }
        }
        return Collections.unmodifiableList(active);
    }

    /** The total quantity that the RESERVE holds in each category. */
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
