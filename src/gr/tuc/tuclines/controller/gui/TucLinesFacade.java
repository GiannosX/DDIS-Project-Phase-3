package gr.tuc.tuclines.controller.gui;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.Administrator;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.model.users.PortEmployee;

/**
 * Facade: όλα όσα χρειάζονται οι οθόνες, σε ένα σημείο. Οι GUI controllers μιλούν μόνο με
 * αυτή τη διεπαφή, ποτέ απευθείας με τους controllers των ρόλων 1–4.
 *
 * <p>Υλοποιήσεις:
 * <ul>
 *   <li>{@link DemoFacade}: ψεύτικα δεδομένα στη μνήμη, για να τρέχουν οι οθόνες
 *       πριν ετοιμαστούν οι controllers (καταμερισμός, ρόλος 5).</li>
 *   <li>Αργότερα: μια υλοποίηση που καλεί BookingController, PaymentController,
 *       AccountController, CheckInController, ScheduleController, SimulationEngine.
 *       Αλλάζει μόνο μία γραμμή στο App.java.</li>
 * </ul>
 *
 * Όλες οι μέθοδοι πετούν {@link IllegalArgumentException} / {@link IllegalStateException}
 * με μήνυμα για τον χρήστη όταν η ενέργεια δεν επιτρέπεται.
 */
public interface TucLinesFacade {

    // ---------------- Λογαριασμοί (FR-CUST-01..02) ----------------

    Customer loginCustomer(String email, String password);

    Customer register(String fullName, String email, String password, String mobile, NotificationChannel channel);

    Administrator loginAdmin(String email, String password);

    PortEmployee loginEmployee(String email, String password);

    void addPaymentMethod(Customer customer, PaymentMethod method);

    void removePaymentMethod(Customer customer, PaymentMethod method);

    // ---------------- Κράτηση (FR-BK-01..09, FR-PAY-01..04) ----------------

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

    /** FR-PAY-01 + FR-BK-09: πληρωμή, έκδοση e-tickets, αποστολή τους. */
    void pay(Booking booking, PaymentMethod method);

    /** BR-04 / FR-PAY-04: πόσα θα επιστραφούν αν ακυρωθεί τώρα. */
    double refundPreview(Booking booking);

    /** FR-PAY-02: ακύρωση από τον πελάτη. @return το ποσό που επιστράφηκε */
    double cancelBooking(Booking booking);

    // ---------------- Διαχειριστής (FR-ADM, FR-SIM) ----------------

    List<Sailing> getSailings();

    List<Ship> getShips();

    /** FR-ADM-07 */
    void changeSailingTime(Sailing sailing, LocalDateTime newDeparture);

    /** Καθυστέρηση με το χέρι (για δοκιμή των FR-OPS-06 / FR-PAY-04 χωρίς καιρό). */
    void delaySailing(Sailing sailing, LocalDateTime newDeparture);

    /** FR-ADM-02: false αν οι κρατήσεις δεν χωρούν στο νέο πλοίο. */
    boolean changeSailingShip(Sailing sailing, Ship ship);

    /** FR-ADM-08 + FR-PAY-03. @return πόσες κρατήσεις αποζημιώθηκαν */
    int cancelSailing(Sailing sailing);

    List<String> getPriorityPolicies();

    /** FR-ADM-04, FR-ADM-09 */
    void updatePolicy(int cancelDelayLimit, int freeCancelDelayLimit, int warningBeaufortLimit,
                      int holdDuration, String agencyPriority);

    /** FR-SIM-01 */
    void startSimulation(LocalDateTime from, LocalDateTime to);

    boolean hasNextStep();

    /** FR-SIM-02/03: ένα ωριαίο βήμα. @return οι γραμμές αποτελεσμάτων του βήματος */
    List<String> step();

    LocalDateTime currentTime();

    // ---------------- Υπάλληλος λιμένα (FR-CHK-02) ----------------

    /** Τα δρομολόγια που αναχωρούν από το λιμάνι του υπαλλήλου (NFR-08). */
    List<Sailing> sailingsFor(PortEmployee employee);

    List<Passenger> passengersOf(PortEmployee employee, Sailing sailing);

    List<Vehicle> vehiclesOf(PortEmployee employee, Sailing sailing);

    void checkInPassenger(PortEmployee employee, Passenger passenger);

    void checkInVehicle(PortEmployee employee, Vehicle vehicle);
}
