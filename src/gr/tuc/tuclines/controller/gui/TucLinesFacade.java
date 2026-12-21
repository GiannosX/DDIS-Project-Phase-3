package gr.tuc.tuclines.controller.gui;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import gr.tuc.tuclines.controller.payment.PaymentAttempt;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.model.users.Administrator;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.model.users.PortEmployee;

/**
 * Facade: όλα όσα χρειάζονται οι οθόνες, σε ένα σημείο. Οι GUI controllers μιλούν μόνο με
 * αυτή τη διεπαφή, ποτέ απευθείας με τους controllers των ρόλων 1–4.
 *
 * <p>Υλοποίηση: {@link ControllerFacade}, που καλεί τους AccountController, BookingController,
 * PaymentController, ScheduleController, CheckInController και SimulationEngine.
 *
 * Όλες οι μέθοδοι πετούν {@link IllegalArgumentException} / {@link IllegalStateException}
 * με μήνυμα για τον χρήστη όταν η ενέργεια δεν επιτρέπεται.
 */
public interface TucLinesFacade {

    // ---------------- Λογαριασμοί (FR-CUST-01..02) ----------------

    /** Αυθεντικοποιεί πελάτη με email και κωδικό. */
    Customer loginCustomer(String email, String password);

    /** Εγγράφει νέο πελάτη στο σύστημα. */
    Customer register(String fullName, String email, String password, String mobile, NotificationChannel channel);

    /** Αυθεντικοποιεί διαχειριστή συστήματος. */
    Administrator loginAdmin(String email, String password);

    /** Αυθεντικοποιεί υπάλληλο λιμένα. */
    PortEmployee loginEmployee(String email, String password);

    /** Αποσύνδεση: μετά από αυτήν τα στοιχεία του πελάτη δεν είναι προσβάσιμα (NFR-08). */
    void logout();

    /** Κλείνει το παράθυρο: περιμένει να αποθηκευτεί ό,τι τρέχει. */
    void close();

    /** Προσθέτει αποθηκευμένη μέθοδο πληρωμής στο προφίλ του πελάτη. */
    void addPaymentMethod(Customer customer, PaymentMethod method);

    /** Αφαιρεί αποθηκευμένη μέθοδο πληρωμής από το προφίλ του πελάτη. */
    void removePaymentMethod(Customer customer, PaymentMethod method);

    /** FR-CUST-03: μόνο για τον συνδεδεμένο πελάτη (NFR-08). */
    List<Booking> myBookings(Customer customer);

    // ---------------- Κράτηση (FR-BK-01..09, FR-PAY-01..04) ----------------

    /** Επιστρέφει όλα τα διαθέσιμα λιμάνια. */
    List<Port> getPorts();

    /** FR-BK-01: δρομολόγια από → προς την ημέρα {@code date}, με ανοιχτές πωλήσεις. */
    List<Sailing> search(Port from, Port to, LocalDate date);

    /** FR-BK-08: ελεύθερες καμπίνες της κατηγορίας στο δρομολόγιο. */
    List<Cabin> availableCabins(Sailing sailing, SeatCategory category);

    /** FR-BK-05: δημιουργεί την κράτηση σε Held, με δέσμευση θέσεων για 15'. */
    Booking hold(Customer customer, Sailing sailing, List<PassengerData> passengers, List<VehicleData> vehicles);

    /** Τέλος του χρόνου δέσμευσης χωρίς πληρωμή: Held → Expired, οι θέσεις αποδεσμεύονται. */
    void expireHold(Booking booking);

    /** BR-02: εφαρμογή κωδικού προσφοράς. false αν ο κωδικός δεν υπάρχει ή έληξε. */
    boolean applyPromo(Booking booking, String code);

    /** FR-BK-03: ναύλος, εκπτώσεις, τέλη, σύνολο. */
    CostBreakdown cost(Booking booking);

    /**
     * FR-PAY-01 + FR-BK-09: πληρωμή, έκδοση e-tickets, αποστολή τους. Με κάρτα το αποτέλεσμα έρχεται
     * αμέσως· με IRIS η προσπάθεια μένει σε εκκρεμότητα ως την απόφαση του πελάτη (δίκτυο: SwingWorker).
     *
     * @param cvv το CVV της κάρτας, που δεν αποθηκεύεται· null για IRIS
     */
    PaymentAttempt startPayment(Booking booking, PaymentMethod method, String cvv);

    /** Ένας έλεγχος κατάστασης μιας πληρωμής IRIS σε εκκρεμότητα (δίκτυο: SwingWorker). */
    void checkPayment(PaymentAttempt attempt);

    /** Ο πελάτης εγκαταλείπει την πληρωμή που εκκρεμεί: οι θέσεις αποδεσμεύονται. */
    void abandonPayment(PaymentAttempt attempt);

    /** Πέρασε το δικό μας όριο αναμονής χωρίς απόφαση του πελάτη. */
    void giveUpPayment(PaymentAttempt attempt);

    /** BR-04 / FR-PAY-04: πόσα θα επιστραφούν αν ακυρωθεί τώρα. */
    double refundPreview(Booking booking);

    /** FR-PAY-02: ακύρωση από τον πελάτη. @return το ποσό που επιστράφηκε */
    double cancelBooking(Booking booking);

    // ---------------- Διαχειριστής (FR-ADM, FR-SIM) ----------------

    /** Από χθες και μετά, κατά ώρα αναχώρησης: τα παλιότερα δεν αλλάζουν πια. */
    List<Sailing> getSailings();

    /** Επιστρέφει όλα τα πλοία του στόλου. */
    List<Ship> getShips();

    /** FR-ADM-07 */
    void changeSailingTime(Sailing sailing, LocalDateTime newDeparture);

    /** Καθυστέρηση με το χέρι (για δοκιμή των FR-OPS-06 / FR-PAY-04 χωρίς καιρό). */
    void delaySailing(Sailing sailing, LocalDateTime newDeparture);

    /** FR-ADM-02: false αν οι κρατήσεις δεν χωρούν στο νέο πλοίο. */
    boolean changeSailingShip(Sailing sailing, Ship ship);

    /** FR-ADM-08 + FR-PAY-03. @return πόσες κρατήσεις αποζημιώθηκαν */
    int cancelSailing(Sailing sailing);

    /** Επιστρέφει τις ακτοπλοϊκές γραμμές. */
    List<Route> getRoutes();

    /** Επιστρέφει τα πρότυπα δρομολογίων ({@link SailingTemplate}). */
    List<SailingTemplate> getTemplates();

    /** FR-ADM-05: αποτυγχάνει αν οι κρατήσεις κάποιου δρομολογίου δεν χωρούν πια. */
    void changeCapacity(Ship ship, int deckSeats, int numberedSeats, int carSpaces, int motorcycleSpaces,
                        int truckSpaces);

    /** FR-ADM-06: ισχύει για τις νέες κρατήσεις· τα εισιτήρια που έχουν εκδοθεί δεν αλλάζουν. */
    void changeFare(Route route, FareCategory category, Season season, double price);

    /** FR-ADM-01: αντίγραφο του προτύπου με νέο κωδικό, ώρα και περίοδο. @return πόσα δρομολόγια έγιναν */
    int createSailings(SailingTemplate prototype, String newCode, LocalTime departureTime,
                       LocalDate from, LocalDate to);

    /**
     * Οι αλλαγές ώρας, πλοίου, χωρητικότητας και ναύλων, από την παλιότερη στη νεότερη.
     * Στη θέση 0 είναι πάντα η αρχική κατάσταση.
     */
    List<String> changeHistory();

    /** Αναιρεί όσες αλλαγές έγιναν μετά τη θέση {@code index}. Με 0 αναιρούνται όλες. */
    void undoChanges(int index);

    /** Επιστρέφει τα ονόματα των διαθέσιμων πολιτικών προτεραιότητας πρακτορείων. */
    List<String> getPriorityPolicies();

    /** FR-ADM-04, FR-ADM-09 */
    void updatePolicy(int cancelDelayLimit, int freeCancelDelayLimit, int warningBeaufortLimit,
                      int holdDuration, String agencyPriority);

    /** FR-SIM-01 */
    void startSimulation(LocalDateTime from, LocalDateTime to);

    /** Επιστρέφει αν απομένει επόμενο ωριαίο βήμα στην προσομοίωση. */
    boolean hasNextStep();

    /** Καλείται πριν από κάθε {@link #step()}: περιμένει όσο ισχύει η παύση. Όχι από το Swing thread. */
    void awaitTurn();

    /** Παύση: η προσομοίωση σταματά πριν από το επόμενο βήμα και συνεχίζει με {@link #resumeSimulation()}. */
    void pauseSimulation();

    /** Συνεχίζει την προσομοίωση μετά από παύση. */
    void resumeSimulation();

    /** FR-SIM-02/03: ένα ωριαίο βήμα. @return οι γραμμές αποτελεσμάτων του βήματος */
    List<String> step();

    /** Επιστρέφει την τρέχουσα εικονική ώρα του ρολογιού συστήματος. */
    LocalDateTime currentTime();

    /** Η λήξη που προτείνει το σενάριο της ομάδας για την προσομοίωση. */
    LocalDateTime suggestedSimulationEnd();

    // ---------------- Υπάλληλος λιμένα (FR-CHK-02) ----------------

    /** Τα δρομολόγια που αναχωρούν από το λιμάνι του υπαλλήλου (NFR-08). */
    List<Sailing> sailingsFor(PortEmployee employee);

    /** Επιστρέφει τους ενεργούς επιβάτες πληρωμένων κρατήσεων του δρομολογίου (NFR-08). */
    List<Passenger> passengersOf(PortEmployee employee, Sailing sailing);

    /** Επιστρέφει τα ενεργά οχήματα πληρωμένων κρατήσεων του δρομολογίου (NFR-08). */
    List<Vehicle> vehiclesOf(PortEmployee employee, Sailing sailing);

    /** Πραγματοποιεί check-in επιβάτη από εξουσιοδοτημένο υπάλληλο λιμένα. */
    void checkInPassenger(PortEmployee employee, Passenger passenger);

    /** Πραγματοποιεί check-in οχήματος από εξουσιοδοτημένο υπάλληλο λιμένα. */
    void checkInVehicle(PortEmployee employee, Vehicle vehicle);
}
