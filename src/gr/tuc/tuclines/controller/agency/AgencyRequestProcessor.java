package gr.tuc.tuclines.controller.agency;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import gr.tuc.tuclines.controller.agency.checks.AgencyCheck;
import gr.tuc.tuclines.controller.agency.checks.AvailabilityCheck;
import gr.tuc.tuclines.controller.agency.checks.CreditCheck;
import gr.tuc.tuclines.controller.agency.checks.RequestCheck;
import gr.tuc.tuclines.controller.agency.checks.SailingCheck;
import gr.tuc.tuclines.controller.agency.priority.PriorityPolicy;
import gr.tuc.tuclines.controller.agency.priority.PriorityPolicyFactory;
import gr.tuc.tuclines.controller.booking.AgencyBookingBuilder;
import gr.tuc.tuclines.controller.payment.RefundStrategy;
import gr.tuc.tuclines.controller.payment.RefundStrategyFactory;
import gr.tuc.tuclines.integration.NetDataManager.GatewayException;
import gr.tuc.tuclines.integration.agency.AgencyService;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyRequest.AccommodationItem;
import gr.tuc.tuclines.model.agency.AgencyRequest.IssueVehicleItem;
import gr.tuc.tuclines.model.agency.AgencyRequest.PassengerItem;
import gr.tuc.tuclines.model.agency.AgencyRequest.VehicleItem;
import gr.tuc.tuclines.model.agency.AgencyResult;
import gr.tuc.tuclines.model.agency.AgencyResult.SeatAssignment;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.PassengerCategory;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.Ticket;
import gr.tuc.tuclines.model.booking.TicketStatus;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.TransactionType;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.persistence.dao.AgencyDAO;
import gr.tuc.tuclines.persistence.dao.BookingDAO;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/**
 * «control» Επεξεργασία αιτημάτων πρακτορείων: ένα αποτέλεσμα ανά αίτημα
 * (FR-AGN-01..05, FR-ADM-03, FR-ADM-04, NFR-05, NFR-07, NFR-09).
 */
public class AgencyRequestProcessor {

    /** Το mock server δέχεται διάστημα το πολύ 14 ημερών (336 ωρών) ανά κλήση (mock README §1.3). */
    static final Duration MAX_FETCH_WINDOW = Duration.ofHours(336);

    private final AgencyService agencyService;
    private final AgencyDAO agencyDAO;
    private final SailingDAO sailingDAO;
    private final BookingDAO bookingDAO;

    /** [Lab 8 — Chain of Responsibility] Ο 1ος κρίκος της αλυσίδας ελέγχων (αντίστοιχο του TransferRail.checks). */
    private final RequestCheck checks;

    /** Τρέχων χρόνος προσομοίωσης για τον έλεγχο {@link SailingCheck}. */
    private LocalDateTime currentStepTime = LocalDateTime.now();

    /** Προαιρετικό override πολιτικής προτεραιότητας· null = διαβάζει από OperatingPolicy (FR-ADM-04). */
    private PriorityPolicy overridePriorityPolicy;

    /** Ιχνηλάτηση επεξεργασμένων requestId για αποφυγή διπλοεπεξεργασίας (§1.3). */
    private final Set<String> processedRequestIds = new HashSet<>();

    /**
     * Ως εδώ έχουν ανακτηθεί τα αιτήματα, ώστε να μη χάνονται διαστήματα σε βλάβη (NFR-05).
     * Ορίζεται στην πρώτη κλήση, ακόμη κι αν η πρώτη ανάκτηση αποτύχει.
     */
    private LocalDateTime lastSuccessfulTo;
    /** Αιτήματα της ΛΗΨΗΣ που δεν έχουν ακόμη επεξεργαστεί. */
    private final List<AgencyRequest> fetchedRequests = new ArrayList<>();

    /** Αποθηκεύει το mapping passengerIndex -> Passenger και vehicleIndex -> Vehicle για μερικό CANCEL. */
    private final Map<String, Map<Integer, Passenger>> issuedPassengersByRef = new HashMap<>();
    private final Map<String, Map<Integer, Vehicle>> issuedVehiclesByRef = new HashMap<>();

    private final AtomicInteger bookingSequence = new AtomicInteger(1);
    private final Map<String, AtomicInteger> seatCounterBySailing = new HashMap<>();

    /** Προεπιλεγμένος constructor με τα DAO από το {@link DAOFactory}. */
    public AgencyRequestProcessor(AgencyService agencyService) {
        this(agencyService,
             DAOFactory.getDAOFactory().getAgencyDAO(),
             DAOFactory.getDAOFactory().getSailingDAO(),
             DAOFactory.getDAOFactory().getBookingDAO());
    }

    /** Δημιουργεί επεξεργαστή αιτημάτων πρακτορείων και συνθέτει την αλυσίδα ελέγχων (CoR). */
    public AgencyRequestProcessor(AgencyService agencyService, AgencyDAO agencyDAO,
                                  SailingDAO sailingDAO, BookingDAO bookingDAO) {
        this.agencyService = Objects.requireNonNull(agencyService, "agencyService");
        this.agencyDAO = Objects.requireNonNull(agencyDAO, "agencyDAO");
        this.sailingDAO = Objects.requireNonNull(sailingDAO, "sailingDAO");
        this.bookingDAO = Objects.requireNonNull(bookingDAO, "bookingDAO");

        // [Lab 8 — Βήμα 5α] Η αλυσίδα ελέγχων στήνεται μία φορά στον constructor
        RequestCheck agencyCheck = new AgencyCheck(this.agencyDAO);
        RequestCheck sailingCheck = new SailingCheck(this.sailingDAO, this.agencyDAO, () -> this.currentStepTime);
        RequestCheck availabilityCheck = new AvailabilityCheck(this.sailingDAO);
        RequestCheck creditCheck = new CreditCheck(this.agencyDAO, this::validateAndEstimateIssueNetAmount);
        agencyCheck.setNext(sailingCheck);
        sailingCheck.setNext(availabilityCheck);
        availabilityCheck.setNext(creditCheck);
        this.checks = agencyCheck;
    }

    // ------------------------------------------------------------------
    // Μέθοδοι συμβολαίου (Ρόλος 2 -> Ρόλος 3 SimulationEngine)
    // ------------------------------------------------------------------

    /**
     * Όλο το βήμα πρακτορείων για το διάστημα (from, to] (FR-AGN-01..05): ΛΗΨΗ με
     * {@link #fetchRequests}, ΤΟΠΙΚΗ ΕΠΕΞΕΡΓΑΣΙΑ με {@link #processFetched} και ΑΠΟΣΤΟΛΗ
     * των αποτελεσμάτων (με Outbox σε αποτυχία). Η προσομοίωση καλεί τα τρία μέρη χωριστά,
     * ώστε το δίκτυο να μην κρατά κλειδωμένα τα δεδομένα.
     */
    public List<AgencyResult> processStep(LocalDateTime from, LocalDateTime to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
<<<<<<< HEAD
        agencyService.flushOutbox(); // results or sales events of earlier failed steps (NFR-05)
        fetchRequests(from, to);
        List<AgencyResult> results = processFetched(to);
=======

        // 1. Επανάληψη αποστολής εκκρεμών αποτελεσμάτων ή συμβάντων πωλήσεων από αποτυχημένα βήματα (NFR-05)
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
        agencyService.flushOutbox();
        return results;
    }

<<<<<<< HEAD
    /**
     * 1 · ΛΗΨΗ: ανακτά τα αιτήματα από το (τελευταία επιτυχία, to], σε κομμάτια το πολύ 14
     * ημερών (όριο του server), και τα κρατά μέχρι την {@link #processFetched}. Κάθε requestId
     * κρατιέται μία φορά, ακόμη κι αν έρθει δύο φορές στην ίδια απάντηση (οδηγός §1.3).
     */
    public void fetchRequests(LocalDateTime from, LocalDateTime to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");

        // If an earlier step failed, recover from lastSuccessfulTo.
        // On the first call the watermark starts at 'from', so a failed first fetch is retried too.
=======
        // 2. Ανάκτηση αιτημάτων — αν απέτυχε προηγούμενο βήμα, ανάκτηση από το lastSuccessfulTo.
        //    Στην πρώτη κλήση το όριο ξεκινά από το 'from', ώστε να ξαναδοκιμαστεί και αποτυχημένη αρχική ανάκτηση.
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
        if (lastSuccessfulTo == null) {
            lastSuccessfulTo = from;
        }
        LocalDateTime chunkFrom = lastSuccessfulTo.isBefore(from) ? lastSuccessfulTo : from;

        Set<String> waiting = new HashSet<>();
        for (AgencyRequest req : fetchedRequests) {
            waiting.add(req.getRequestId());
        }
        while (chunkFrom.isBefore(to)) {
            LocalDateTime chunkTo = chunkFrom.plus(MAX_FETCH_WINDOW);
            if (chunkTo.isAfter(to)) {
                chunkTo = to;
            }
            try {
<<<<<<< HEAD
                for (AgencyRequest req : agencyService.fetchRequests(chunkFrom, chunkTo)) {
                    keep(req, waiting);
                }
                lastSuccessfulTo = chunkTo; // Advance watermark ONLY after successful fetch & parse (§7)
=======
                fetched.addAll(agencyService.fetchRequests(chunkFrom, chunkTo));
                lastSuccessfulTo = chunkTo; // Προώθηση του watermark ΜΟΝΟ μετά από επιτυχή ανάκτηση & parsing (§7)
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
            } catch (GatewayException e) {
                System.err.println("[AgencyRequestProcessor] Failed to fetch requests for ("
                        + chunkFrom + ", " + chunkTo + "]: " + e.getMessage());
                break; // τα υπόλοιπα θα ανακτηθούν σε επόμενο βήμα· όσα ανακτήθηκαν επεξεργάζονται τώρα
            }
            chunkFrom = chunkTo;
        }
    }

<<<<<<< HEAD
    /** Each requestId once (guide §1.3): not if already processed, or already waiting from this or an earlier answer. */
    private void keep(AgencyRequest req, Set<String> waiting) {
        String id = req.getRequestId();
        if (id == null || id.isBlank()) {
            return; // guide §3.3: logged by the mapper, nothing is submitted
=======
        // 3. Αφαίρεση διπλότυπων ήδη επεξεργασμένων requestIds (§1.3)
        List<AgencyRequest> fresh = new ArrayList<>();
        for (AgencyRequest req : fetched) {
            if (req.getRequestId() == null || req.getRequestId().isBlank()) {
                continue;
            }
            if (processedRequestIds.contains(req.getRequestId())) {
                continue;
            }
            fresh.add(req);
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
        }
        if (processedRequestIds.contains(id) || !waiting.add(id)) {
            System.out.println("[AgencyRequestProcessor] Request " + id + " seen again, ignored.");
            return;
        }
        fetchedRequests.add(req);
    }

    /**
     * 2 · ΤΟΠΙΚΗ ΕΠΕΞΕΡΓΑΣΙΑ, χωρίς κλήσεις δικτύου: τα αιτήματα της ΛΗΨΗΣ με τη σειρά της
     * ενεργής PriorityPolicy (FR-ADM-04), ένα αποτέλεσμα για το καθένα (ποτέ crash: άκυρο →
     * REJECTED). Τα αποτελέσματα μένουν στο Outbox μέχρι την αποστολή.
     */
    public List<AgencyResult> processFetched(LocalDateTime to) {
        Objects.requireNonNull(to, "to");
        if (fetchedRequests.isEmpty()) {
            return new ArrayList<>();
        }

<<<<<<< HEAD
        // Order by active priority policy (FR-ADM-04)
=======
        // 4. Ταξινόμηση βάσει της ενεργής PriorityPolicy (FR-ADM-04)
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
        PriorityPolicy policy = activePriorityPolicy();
        List<AgencyRequest> ordered = policy.order(new ArrayList<>(fetchedRequests));

<<<<<<< HEAD
        // Process each request safely
=======
        // 5. Ασφαλής επεξεργασία κάθε αιτήματος
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
        List<AgencyResult> results = new ArrayList<>(ordered.size());
        for (AgencyRequest req : ordered) {
            AgencyResult res = processSingle(req, to);
            processedRequestIds.add(req.getRequestId());
            fetchedRequests.remove(req);
            results.add(res);
        }

<<<<<<< HEAD
        // Kept for the next sending (the Outbox keeps them if the server fails transiently)
        agencyService.queueResults(results);
=======
        // 6. Υποβολή αποτελεσμάτων (το Outbox τα διατηρεί σε παροδική αποτυχία του server)
        try {
            agencyService.submitResults(results);
        } catch (GatewayException e) {
            System.err.println("[AgencyRequestProcessor] Failed to submit " + results.size()
                    + " results (kept in Outbox for retry): " + e.getMessage());
        }

>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
        return results;
    }

    /**
     * Λήγει όλες τις μη πληρωμένες κρατήσεις πρακτορείων που ξεπέρασαν τις 24 ώρες
     * ή το όριο των 6 ωρών πριν την αναχώρηση (BR-06, FR-AGN-02).
     * Καλείται από το SimulationEngine πριν τα νέα αιτήματα του βήματος.
     *
     * @return πλήθος κρατήσεων που έληξαν
     */
    public int expireHolds(LocalDateTime now) {
        Objects.requireNonNull(now, "now");
        int expiredCount = 0;
        for (Booking booking : bookingDAO.loadBookings()) {
            if (booking.getSalesChannel() == SalesChannel.AGENCY && booking.isExpired(now)) {
                booking.expire();
                bookingDAO.storeBooking(booking);
                expiredCount++;
            }
        }
        return expiredCount;
    }

    // ------------------------------------------------------------------
    // Μέθοδοι διαχείρισης (FR-ADM-03, FR-ADM-04)
    // ------------------------------------------------------------------

    /** Ορίζει το πιστωτικό όριο και την προμήθεια ενός πρακτορείου (FR-ADM-03, BR-06). */
    public boolean updateAgencyTerms(String agencyCode, double creditLimit, double commissionRate) {
        Agency agency = agencyDAO.loadAgency(agencyCode);
        if (agency == null) {
            System.err.println("[AgencyRequestProcessor] Unknown agency: " + agencyCode);
            return false;
        }
        double oldLimit = agency.getCreditLimit();
        double oldRate = agency.getCommissionRate();
        try {
            agency.setCreditLimit(creditLimit);
            agency.setCommissionRate(commissionRate);
            agencyDAO.storeAgency(agency);
            return true;
        } catch (IllegalArgumentException e) {
            agency.setCreditLimit(oldLimit);
            agency.setCommissionRate(oldRate);
            System.err.println("[AgencyRequestProcessor] Invalid agency terms for "
                    + agencyCode + ": " + e.getMessage());
            return false;
        }
    }

    /** Ορίζει ρητά στρατηγική προτεραιότητας, ή null για ανάγνωση από OperatingPolicy (FR-ADM-04). */
    public void setPriorityPolicy(PriorityPolicy policy) {
        this.overridePriorityPolicy = policy;
    }

    /** Επιστρέφει την ενεργή {@link PriorityPolicy} (override ή από {@link OperatingPolicy}). */
    public PriorityPolicy activePriorityPolicy() {
        return overridePriorityPolicy != null
                ? overridePriorityPolicy
                : PriorityPolicyFactory.fromOperatingPolicy();
    }

    /** Επιστρέφει το τελευταίο χρονικό σημείο έως το οποίο ολοκληρώθηκε επιτυχώς ανάκτηση αιτημάτων. */
    public LocalDateTime getLastSuccessfulTo() {
        return lastSuccessfulTo;
    }

    /** Μετά από επανεκκίνηση: η ανάκτηση συνεχίζει από εκεί που είχε μείνει (NFR-05). */
    public void setLastSuccessfulTo(LocalDateTime fetchedUntil) {
        this.lastSuccessfulTo = fetchedUntil;
    }

    // ------------------------------------------------------------------
    // Δρομολόγηση και handlers ανά αίτημα
    // ------------------------------------------------------------------

    /** Εκτελεί την αλυσίδα ελέγχων και δρομολογεί το αίτημα στον κατάλληλο handler. */
    AgencyResult processSingle(AgencyRequest request, LocalDateTime now) {
        this.currentStepTime = now;
        try {
            // [Lab 8 — Βήμα 5β] Όλοι οι έλεγχοι μέσω του 1ου κρίκου της αλυσίδας
            checks.handle(request);

            switch (request.getType()) {
                case RESERVE:    return handleReserve(request, now);
                case ISSUE:      return handleIssue(request, now);
                case CANCEL:     return handleCancel(request, now);
                case SETTLEMENT: return handleSettlement(request, now);
                default:         return AgencyResult.rejected(request.getRequestId(),
                        "Unsupported request type: " + request.getType(), now);
            }
        } catch (IllegalStateException e) {
            return AgencyResult.rejected(request.getRequestId(), e.getMessage(), now);
        } catch (Exception e) {
            String msg = e.getMessage() != null && !e.getMessage().isBlank()
                    ? e.getMessage()
                    : e.getClass().getSimpleName();
            return AgencyResult.rejected(request.getRequestId(), msg, now);
        }
    }

    // ---- RESERVE (FR-AGN-02) ----

    /** [Lab 9 — Builder] Director: ζητά την κράτηση του RESERVE από τον {@link AgencyBookingBuilder}. */
    private AgencyResult handleReserve(AgencyRequest request, LocalDateTime now) {
        Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
        Sailing sailing = SailingCheck.resolveSailing(sailingDAO, request);

        AgencyBookingBuilder builder = new AgencyBookingBuilder().forAgency(agency, request.getAgencyRef());
        for (AccommodationItem acc : request.getAccommodations()) {
            builder.reserve(acc.getCategory(), acc.getQuantity());
        }
        for (VehicleItem veh : request.getVehicles()) {
            builder.reserve(veh.getCategory(), veh.getQuantity());
        }
        Booking booking = builder
                .withCode(nextBookingCode())
                .forSailing(sailing)
                .createdAt(now)
                .build();

        bookingDAO.storeBooking(booking);

        return AgencyResult.accepted(request.getRequestId(), now,
                booking.getCode(), null, agency.getBalance(), null);
    }

    // ---- ISSUE (FR-AGN-03) ----

    /**
     * Όλα ή τίποτα: αν απορριφθεί ένας επιβάτης, ένα όχημα ή η χρέωση, η κράτηση μένει όπως
     * ήταν μετά το RESERVE (HELD, χωρίς επιβάτες) και το πρακτορείο δεν χρεώνεται.
     */
    private AgencyResult handleIssue(AgencyRequest request, LocalDateTime now) {
        Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
        Booking booking = agency.findBooking(request.getAgencyRef());
        if (booking == null) {
            throw new IllegalStateException("No reservation found for agencyRef: " + request.getAgencyRef());
        }
        try {
            return issue(request, agency, booking, now);
        } catch (RuntimeException e) {
            if (booking.getStatus() == BookingStatus.HELD) {
                booking.clearContents();
            }
            throw e;
        }
    }

    private AgencyResult issue(AgencyRequest request, Agency agency, Booking booking, LocalDateTime now) {
        Sailing sailing = booking.getSailing();
        String key = refKey(agency.getCode(), request.getAgencyRef());

        // Δημιουργία και προσθήκη επιβατών
        Map<Integer, Passenger> passengerByIndex = new LinkedHashMap<>();
        Map<String, Cabin> allocatedCabins = new HashMap<>();
        Set<Cabin> usedInThisBooking = new HashSet<>();
        List<SeatAssignment> assignments = new ArrayList<>();

        for (PassengerItem pItem : request.getPassengers()) {
            SeatCategory seatCat = resolveSeatCategoryForPassenger(pItem, booking);
            PassengerCategory paxCat = resolvePassengerCategory(pItem.getDiscountCategory());
            Passenger passenger = new Passenger(
                    pItem.getFullName(),
                    pItem.getIdDocument(),
                    paxCat,
                    seatCat,
                    pItem.getDiscountDocument(),
                    pItem.isNeedsAssistance());

            booking.addPassenger(passenger);
            passengerByIndex.put(pItem.getIndex(), passenger);

            if (seatCat.isCabin() && passenger.occupiesSeat()) {
                String cabinKey = pItem.getAccommodationIndex() + "#"
                        + (pItem.getCabinNo() != null ? pItem.getCabinNo() : 1);
                Cabin cabin = allocatedCabins.get(cabinKey);
                if (cabin == null) {
                    cabin = findAvailableCabin(sailing, seatCat, usedInThisBooking);
                    allocatedCabins.put(cabinKey, cabin);
                    usedInThisBooking.add(cabin);
                }
                passenger.assignCabin(cabin);
                assignments.add(new SeatAssignment(pItem.getIndex(), cabin.getNumber()));
            } else if (seatCat == SeatCategory.SEAT && passenger.occupiesSeat()) {
                assignments.add(new SeatAssignment(pItem.getIndex(), nextSeatLabel(sailing)));
            } else if (passenger.occupiesSeat()) {
                assignments.add(new SeatAssignment(pItem.getIndex(), "DECK"));
            }
        }

        // Δημιουργία και προσθήκη οχημάτων
        Map<Integer, Vehicle> vehicleByIndex = new LinkedHashMap<>();
        for (IssueVehicleItem vItem : request.getIssueVehicles()) {
            Passenger driver = passengerByIndex.get(vItem.getDriverIndex());
            Vehicle vehicle = new Vehicle(vItem.getCategory(), vItem.getPlateNumber(), driver);
            booking.addVehicle(vehicle);
            vehicleByIndex.put(vItem.getIndex(), vehicle);
        }

        // Χρέωση πρώτα: αν δεν επαρκεί το πιστωτικό όριο, δεν εκδίδεται κανένα εισιτήριο (FR-AGN-03)
        double total = booking.calculateTotal();
        double fareAfterDiscounts = BusinessRules.round2(total - booking.totalFees());
        double commission = agency.calculateCommission(fareAfterDiscounts);
        double netAmount = BusinessRules.round2(total - commission);

        if (netAmount > 0 && !agency.charge(netAmount)) {
            throw new IllegalStateException("Insufficient credit limit for " + netAmount + " EUR");
        }
        // Επιβεβαίωση πληρωμής -> έκδοση e-tickets. Σε αποτυχία, η χρέωση αντιστρέφεται.
        try {
            booking.confirmPayment(now);
        } catch (RuntimeException e) {
            if (netAmount > 0) {
                agency.credit(netAmount);
            }
            throw e;
        }

        if (netAmount > 0) {
            new FinancialTransaction(TransactionType.AGENCY_CHARGE, netAmount, now,
                    "Agency issue " + booking.getAgencyRef(), request.getRequestId(), booking, agency);
        }
        if (commission > 0) {
            new FinancialTransaction(TransactionType.COMMISSION, commission, now,
                    "Agency commission " + booking.getAgencyRef(), request.getRequestId(), booking, agency);
        }

        bookingDAO.storeBooking(booking);
        agencyDAO.storeAgency(agency);
        issuedPassengersByRef.put(key, passengerByIndex);
        issuedVehiclesByRef.put(key, vehicleByIndex);

        return AgencyResult.accepted(request.getRequestId(), now,
                booking.getCode(), netAmount, agency.getBalance(), assignments);
    }

    /**
     * Επικυρώνει τα στοιχεία του ISSUE (επιβάτες, καμπίνες, οχήματα, οδηγοί, εκπτώσεις)
     * και υπολογίζει το καθαρό ποσό ΧΩΡΙΣ να μεταβάλει την HELD κράτηση.
     */
    private double validateAndEstimateIssueNetAmount(AgencyRequest request) {
        Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
        Booking booking = agency.findBooking(request.getAgencyRef());
        Sailing sailing = booking.getSailing();

        if (request.getPassengers().isEmpty()) {
            throw new IllegalArgumentException("ISSUE requires at least one passenger (BR-03)");
        }
        if (request.getPassengers().size() > BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalArgumentException("At most " + BusinessRules.MAX_PASSENGERS_PER_BOOKING
                    + " passengers per booking (BR-03)");
        }

        Season season = Season.of(sailing.getScheduledDeparture().toLocalDate());
        Map<Integer, PassengerItem> paxByIndex = new HashMap<>();
        Map<Integer, PassengerCategory> catByIndex = new HashMap<>();
        Map<SeatCategory, Integer> seatUnits = new EnumMap<>(SeatCategory.class);
        Map<String, Integer> cabinOccupants = new HashMap<>();
        Map<String, SeatCategory> cabinCategories = new HashMap<>();

        double totalFareAfterDiscounts = 0.0;
        double totalFees = 0.0;

        for (PassengerItem pItem : request.getPassengers()) {
            if (pItem.getFullName().isBlank()) {
                throw new IllegalArgumentException("Passenger " + pItem.getIndex() + " is missing name");
            }
            PassengerCategory paxCat = resolvePassengerCategory(pItem.getDiscountCategory());
            if (!paxCat.isInfant() && (pItem.getIdDocument() == null || pItem.getIdDocument().isBlank())) {
                throw new IllegalArgumentException("Passenger " + pItem.getIndex() + " requires idDocument (FR-BK-06)");
            }
            if (paxCat.isRequiresDocument()
                    && (pItem.getDiscountDocument() == null || pItem.getDiscountDocument().isBlank())) {
                throw new IllegalArgumentException("Passenger " + pItem.getIndex()
                        + " category " + paxCat + " requires discountDocument (FR-BK-02)");
            }
            SeatCategory seatCat = resolveSeatCategoryForPassenger(pItem, booking);

            paxByIndex.put(pItem.getIndex(), pItem);
            catByIndex.put(pItem.getIndex(), paxCat);

            if (!paxCat.isInfant()) {
                if (seatCat.isCabin()) {
                    String cabinKey = pItem.getAccommodationIndex() + "#"
                            + (pItem.getCabinNo() != null ? pItem.getCabinNo() : 1);
                    int occ = cabinOccupants.merge(cabinKey, 1, Integer::sum);
                    cabinCategories.put(cabinKey, seatCat);
                    if (occ > seatCat.beds()) {
                        throw new IllegalArgumentException("Cabin " + cabinKey + " exceeds "
                                + seatCat.beds() + " beds (FR-BK-08)");
                    }
                } else {
                    seatUnits.merge(seatCat, 1, Integer::sum);
                }
            }

            double base = sailing.getRoute().findFare(FareCategory.of(seatCat), season).getPrice();
            double discountRate = paxCat.appliesToSeat(seatCat) ? paxCat.getDiscountRate() : 0.0;
            totalFareAfterDiscounts += BusinessRules.round2(base * (1.0 - discountRate));
            if (!paxCat.isInfant()) {
                totalFees += BusinessRules.TICKET_FEE;
            }
        }

        // Καταμέτρηση καμπινών ανά SeatCategory
        for (SeatCategory sc : cabinCategories.values()) {
            seatUnits.merge(sc, 1, Integer::sum);
        }

        // Επαλήθευση ότι οι ζητούμενες μονάδες καλύπτονται από κρατημένη + διαθέσιμη χωρητικότητα
        for (Map.Entry<SeatCategory, Integer> e : seatUnits.entrySet()) {
            SeatCategory cat = e.getKey();
            int needed = e.getValue();
            int alreadyHeld = booking.getReservedSeats().getOrDefault(cat, 0);
            int extra = Math.max(0, needed - alreadyHeld);
            if (extra > sailing.availableSeats(cat)) {
                throw new IllegalStateException("Insufficient availability for " + cat);
            }
            if (cat.isCabin()) {
                long freeCabins = sailing.getShip().getCabins().stream()
                        .filter(c -> c.category() == cat && c.isAvailable(sailing))
                        .count();
                if (freeCabins < needed) {
                    throw new IllegalStateException("Insufficient free " + cat + " cabins on ship");
                }
            }
        }

        // Επικύρωση οχημάτων και οδηγών (BR-03)
        Set<Integer> assignedDrivers = new HashSet<>();
        Map<VehicleType, Integer> vehUnits = new EnumMap<>(VehicleType.class);
        for (IssueVehicleItem vItem : request.getIssueVehicles()) {
            if (vItem.getCategory() == null) {
                throw new IllegalArgumentException("Unknown vehicle category: " + vItem.getRawCategory());
            }
            if (vItem.getPlateNumber() == null || vItem.getPlateNumber().isBlank()) {
                throw new IllegalArgumentException("Vehicle " + vItem.getIndex() + " requires plateNumber");
            }
            Integer driverIdx = vItem.getDriverIndex();
            if (driverIdx == null || !paxByIndex.containsKey(driverIdx)) {
                throw new IllegalArgumentException("Vehicle " + vItem.getIndex() + " has invalid driverIndex (BR-03)");
            }
            if (catByIndex.get(driverIdx).isInfant()) {
                throw new IllegalArgumentException("An infant cannot be a vehicle driver (BR-03)");
            }
            if (!assignedDrivers.add(driverIdx)) {
                throw new IllegalArgumentException("Passenger " + driverIdx + " cannot drive multiple vehicles (BR-03)");
            }
            vehUnits.merge(vItem.getCategory(), 1, Integer::sum);

            double vFare = sailing.getRoute().findFare(FareCategory.of(vItem.getCategory()), season).getPrice();
            totalFareAfterDiscounts += vFare;
            totalFees += BusinessRules.TICKET_FEE;
        }

        for (Map.Entry<VehicleType, Integer> e : vehUnits.entrySet()) {
            int alreadyHeld = booking.getReservedVehicles().getOrDefault(e.getKey(), 0);
            int extra = Math.max(0, e.getValue() - alreadyHeld);
            if (extra > sailing.availableSpaces(e.getKey())) {
                throw new IllegalStateException("Insufficient vehicle space for " + e.getKey());
            }
        }

        totalFareAfterDiscounts = BusinessRules.round2(totalFareAfterDiscounts);
        totalFees = BusinessRules.round2(totalFees);
        double total = BusinessRules.round2(totalFareAfterDiscounts + totalFees);
        double commission = agency.calculateCommission(totalFareAfterDiscounts);
        return BusinessRules.round2(total - commission);
    }

    // ---- CANCEL (FR-AGN-04) ----

    /** Διαχειρίζεται ολική ή μερική ακύρωση κράτησης πρακτορείου και πιστώνει την επιστροφή. */
    private AgencyResult handleCancel(AgencyRequest request, LocalDateTime now) {
        Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
        Booking booking = agency.findBooking(request.getAgencyRef());
        if (booking == null) {
            return AgencyResult.rejected(request.getRequestId(),
                    "No booking found for agencyRef: " + request.getAgencyRef(), now);
        }

        BookingStatus status = booking.getStatus();
        if (status == BookingStatus.HELD) {
            booking.cancel();
            bookingDAO.storeBooking(booking);
            return AgencyResult.accepted(request.getRequestId(), now,
                    booking.getCode(), 0.0, agency.getBalance(), null);
        }
        if (status != BookingStatus.PAID) {
            return AgencyResult.rejected(request.getRequestId(),
                    "Booking " + booking.getCode() + " cannot be cancelled from status " + status, now);
        }

        boolean partial = !request.getPassengerIndexes().isEmpty() || !request.getVehicleIndexes().isEmpty();
        double netRefund;
        if (partial) {
            netRefund = handlePartialCancel(agency, booking, request, now);
        } else {
            netRefund = computeAgencyNetRefund(agency, booking, now);
            booking.cancel();
        }

        if (netRefund > 0) {
            agency.credit(netRefund);
            new FinancialTransaction(TransactionType.REFUND, netRefund, now,
                    "Agency cancellation " + booking.getAgencyRef(), request.getRequestId(), booking, agency);
        }

        bookingDAO.storeBooking(booking);
        agencyDAO.storeAgency(agency);

        return AgencyResult.accepted(request.getRequestId(), now,
                booking.getCode(), netRefund, agency.getBalance(), null);
    }

    /** Εκτελεί μερική ακύρωση επιλεγμένων επιβατών/οχημάτων και υπολογίζει την καθαρή επιστροφή. */
    private double handlePartialCancel(Agency agency, Booking booking, AgencyRequest request, LocalDateTime now) {
        String key = refKey(agency.getCode(), request.getAgencyRef());
        Map<Integer, Passenger> paxMap = issuedPassengersByRef.get(key);
        Map<Integer, Vehicle> vehMap = issuedVehiclesByRef.get(key);

        Set<Passenger> cancelPassengers = new HashSet<>();
        for (Integer idx : request.getPassengerIndexes()) {
            Passenger p = paxMap != null ? paxMap.get(idx)
                    : (idx >= 0 && idx < booking.getPassengers().size() ? booking.getPassengers().get(idx) : null);
            if (p == null) {
                throw new IllegalArgumentException("Unknown passenger index: " + idx);
            }
            cancelPassengers.add(p);
        }

        Set<Vehicle> cancelVehicles = new HashSet<>();
        for (Integer idx : request.getVehicleIndexes()) {
            Vehicle v = vehMap != null ? vehMap.get(idx)
                    : (idx >= 0 && idx < booking.getVehicles().size() ? booking.getVehicles().get(idx) : null);
            if (v == null) {
                throw new IllegalArgumentException("Unknown vehicle index: " + idx);
            }
            cancelVehicles.add(v);
        }

        // BR-03: ο οδηγός δεν μπορεί να ακυρωθεί όσο το όχημά του παραμένει ενεργό
        for (Passenger p : cancelPassengers) {
            Vehicle driven = p.getDrivenVehicle();
            if (driven != null && !cancelVehicles.contains(driven)) {
                boolean vehicleStillIssued = booking.getTickets().stream()
                        .anyMatch(t -> t.getVehicle() == driven && t.getStatus() == TicketStatus.ISSUED);
                if (vehicleStillIssued) {
                    throw new IllegalStateException("Driver " + p.getFullName()
                            + " cannot be cancelled while vehicle " + driven.getLicensePlate() + " remains (BR-03)");
                }
            }
        }

        // [Lab 8 — Strategy] ο ίδιος κανόνας με τον PaymentController, εδώ ανά εισιτήριο
        RefundStrategy strategy = RefundStrategyFactory.getStrategyFor(booking);
        double refundedFare = 0.0;
        double refundedFees = 0.0;
        int cancelledCount = 0;

        for (Ticket t : booking.getTickets()) {
            if (t.getStatus() != TicketStatus.ISSUED) {
                continue;
            }
            boolean match = (t.getPassenger() != null && cancelPassengers.contains(t.getPassenger()))
                    || (t.getVehicle() != null && cancelVehicles.contains(t.getVehicle()));
            if (match) {
                double ticketFare = BusinessRules.round2(t.getFare() - t.getDiscount());
                refundedFare += strategy.refundFare(booking, ticketFare, now);
                refundedFees += strategy.refundFee(t.getFee());
                t.cancel();
                cancelledCount++;
            }
        }

        if (cancelledCount == 0) {
            throw new IllegalStateException("No active tickets matched the cancellation indexes");
        }

        boolean anyIssuedLeft = booking.getTickets().stream().anyMatch(t -> t.getStatus() == TicketStatus.ISSUED);
        if (!anyIssuedLeft) {
            booking.cancel();
        }

        double commissionAdjustment = agency.calculateCommission(BusinessRules.round2(refundedFare));
        return BusinessRules.round2(refundedFare + refundedFees - commissionAdjustment);
    }

    /** Υπολογίζει την καθαρή επιστροφή προς το πρακτορείο (αφαιρώντας την αναλογούσα προμήθεια). */
    private double computeAgencyNetRefund(Agency agency, Booking booking, LocalDateTime now) {
        // [Lab 8 — Strategy] η factory διαλέγει τον κανόνα επιστροφής (BR-04 ή BR-05)
        RefundStrategy strategy = RefundStrategyFactory.getStrategyFor(booking);
        double grossRefund = strategy.calculateRefund(booking, now);
        if (grossRefund <= 0) {
            return 0.0;
        }
        // Η προμήθεια υπολογίζεται μόνο στον ναύλο, όχι στο τέλος (BR-06)
        double farePortion = BusinessRules.round2(grossRefund - strategy.refundFee(booking.activeFees()));
        double commissionAdjustment = agency.calculateCommission(Math.max(0.0, farePortion));
        return BusinessRules.round2(Math.max(0.0, grossRefund - commissionAdjustment));
    }

    // ---- SETTLEMENT (FR-AGN-05) ----

    /** Καταχωρεί εκκαθάριση υπολοίπου πρακτορείου (SETTLEMENT) σε EUR. */
    private AgencyResult handleSettlement(AgencyRequest request, LocalDateTime now) {
        Double amount = request.getAmount();
        if (amount == null || amount <= 0) {
            return AgencyResult.rejected(request.getRequestId(), "Settlement amount must be positive", now);
        }
        if (request.getCurrency() != null && !"EUR".equalsIgnoreCase(request.getCurrency().trim())) {
            return AgencyResult.rejected(request.getRequestId(),
                    "Unsupported currency: " + request.getCurrency() + " (only EUR allowed)", now);
        }

        Agency agency = agencyDAO.loadAgency(request.getAgencyCode());
        double rounded = BusinessRules.round2(amount);
        agency.credit(rounded);

        LocalDateTime txTime = request.getPaidAt() != null ? request.getPaidAt() : now;
        String ref = request.getPaymentReference() != null ? request.getPaymentReference() : request.getRequestId();
        new FinancialTransaction(TransactionType.AGENCY_SETTLEMENT, rounded, txTime,
                "Agency settlement", ref, null, agency);

        agencyDAO.storeAgency(agency);

        return AgencyResult.accepted(request.getRequestId(), now,
                null, rounded, agency.getBalance(), null);
    }

    // ------------------------------------------------------------------
    // Βοηθητικές μέθοδοι
    // ------------------------------------------------------------------

    /** Το accommodationIndex του επιβάτη είναι η θέση της γραμμής στο RESERVE της κράτησης. */
    private static SeatCategory resolveSeatCategoryForPassenger(PassengerItem pItem, Booking booking) {
        Integer accIdx = pItem.getAccommodationIndex();
        if (accIdx == null) {
            // Οδηγός §3.2: το accommodationIndex είναι null για βρέφη χωρίς θέση
            PassengerCategory cat = resolvePassengerCategory(pItem.getDiscountCategory());
            if (!cat.isInfant()) {
                throw new IllegalArgumentException("Non-infant passenger " + pItem.getIndex()
                        + " is missing accommodationIndex");
            }
            return SeatCategory.DECK;
        }
        List<Map.Entry<SeatCategory, Integer>> lines = booking.getReservedLines();
        if (accIdx < 0 || accIdx >= lines.size()) {
            throw new IllegalArgumentException("Invalid accommodationIndex " + accIdx
                    + " for passenger " + pItem.getIndex());
        }
        return lines.get(accIdx).getKey();
    }

    private static PassengerCategory resolvePassengerCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return PassengerCategory.NONE;
        }
        return PassengerCategory.byName(raw.trim().toUpperCase());
    }

    private static Cabin findAvailableCabin(Sailing sailing, SeatCategory category, Set<Cabin> excluded) {
        for (Cabin c : sailing.getShip().getCabins()) {
            if (c.category() == category && !excluded.contains(c) && c.isAvailable(sailing)) {
                return c;
            }
        }
        throw new IllegalStateException("No available " + category + " cabin on " + sailing.getShip().getName());
    }

    /** Ο επόμενος ελεύθερος κωδικός. Τα αποθηκευμένα δεδομένα μπορεί να έχουν ήδη κρατήσεις AGN. */
    private String nextBookingCode() {
        String code;
        do {
            code = String.format("AGN%05d", bookingSequence.getAndIncrement());
        } while (bookingDAO.loadBooking(code) != null);
        return code;
    }

    /** Η επόμενη θέση του δρομολογίου. Στην πρώτη κλήση μετρά όσες έχουν ήδη δοθεί σε πρακτορεία. */
    private String nextSeatLabel(Sailing sailing) {
        AtomicInteger counter = seatCounterBySailing.get(sailing.getId());
        if (counter == null) {
            counter = new AtomicInteger(1 + issuedAgencySeats(sailing));
            seatCounterBySailing.put(sailing.getId(), counter);
        }
        return "S" + counter.getAndIncrement();
    }

    private static int issuedAgencySeats(Sailing sailing) {
        int seats = 0;
        for (Booking b : sailing.getBookings()) {
            for (Ticket t : b.getTickets()) {
                if (b.getAgency() != null && t.getPassenger() != null && t.getPassenger().occupiesSeat()
                        && t.getPassenger().getSeatCategory() == SeatCategory.SEAT) {
                    seats++;
                }
            }
        }
        return seats;
    }

    private static String refKey(String agencyCode, String agencyRef) {
        return agencyCode + ":" + agencyRef;
    }
}
