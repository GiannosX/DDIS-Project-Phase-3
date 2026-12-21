package gr.tuc.tuclines.controller.gui;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.time.Duration;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import javax.swing.SwingWorker;

import gr.tuc.tuclines.controller.payment.PaymentAttempt;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Ui;
import gr.tuc.tuclines.view.customer.BookingView;
import gr.tuc.tuclines.view.customer.PaymentMethodDialog;
import gr.tuc.tuclines.view.customer.PaymentView;
import gr.tuc.tuclines.view.customer.RegisterView;
import gr.tuc.tuclines.view.customer.SearchView;

/**
 * Controller των οθονών πελάτη: εγγραφή, αναζήτηση, κράτηση σε 5 βήματα (NFR-01), πληρωμή,
 * οι κρατήσεις μου, προφίλ, ειδοποιήσεις.
 *
 * <pre>
 * 1–2 Αναζήτηση & επιλογή → 3 Επιβάτες/όχημα/καμπίνα → 4 Σύνοψη & πληρωμή → 5 e-tickets
 * </pre>
 *
 * Η αναζήτηση, η πληρωμή και η ακύρωση τρέχουν σε {@link SwingWorker}, εκτός του Swing thread:
 * η πληρωμή και η ακύρωση περιμένουν τον πάροχο πληρωμών και το Agency Service. Μια πληρωμή IRIS
 * ελέγχεται κάθε {@value PaymentAttempt#POLL_SECONDS}'' στο ίδιο νήμα, ώστε η οθόνη να μην «παγώνει»
 * και ο πελάτης να μπορεί να την εγκαταλείψει (οδηγός §5.4).
 */
public class CustomerController implements ActionListener, ItemListener {

    /** Κύριο παράθυρο GUI. */
    private final MainFrame view;
    /** Facade προς τη λογική του συστήματος. */
    private final TucLinesFacade facade;

    /** Ο τρέχων συνδεδεμένος πελάτης. */
    private Customer customer;
    // Το «καλάθι» της τρέχουσας κράτησης
    private Sailing sailing;
    private final List<PassengerData> passengers = new ArrayList<>();
    private final List<VehicleData> vehicles = new ArrayList<>();
    private Booking booking;
    /** Η πληρωμή IRIS που περιμένει την έγκριση του πελάτη, ή null. Μόνο από το Swing thread. */
    private PaymentAttempt pendingAttempt;

    /**
     * Δημιουργεί τον controller πελάτη και συνδέει τους listeners όλων των οθονών του.
     *
     * @param view   το κεντρικό παράθυρο
     * @param facade η πρόσοψη ({@link TucLinesFacade}) προς το σύστημα
     */
    public CustomerController(MainFrame view, TucLinesFacade facade) {
        this.view = view;
        this.facade = facade;
        view.getRegisterView().addButtonObserver(this);
        view.getSearchView().addButtonObserver(this);
        view.getBookingView().addButtonObserver(this);
        view.getBookingView().addComboObserver(this);
        view.getPaymentView().addButtonObserver(this);
        view.getTicketsView().addButtonObserver(this);
        view.getMyBookingsView().addButtonObserver(this);
        view.getProfileView().addButtonObserver(this);
        view.getNotificationsView().addButtonObserver(this);
    }

    /** Μετά τη σύνδεση. */
    public void start(Customer c) {
        customer = c;
        SearchView search = view.getSearchView();
        search.setPorts(facade.getPorts());
        search.setDate(facade.currentTime().toLocalDate());
        search.showSailings(Collections.emptyList());
        navigate("MenuHome");
    }

    /** Αποσύνδεση: αποδέσμευση ό,τι έμεινε στο καλάθι. */
    public void stop() {
        view.getPaymentView().stopCountdown();
        if (pendingAttempt != null) {
            facade.abandonPayment(pendingAttempt);
        } else if (booking != null && booking.getStatus() == BookingStatus.HELD) {
            facade.expireHold(booking);
        }
        clearCart();
        customer = null;
    }

    /** Δρομολογεί τις ενέργειες κουμπιών από τις οθόνες εγγραφής, κράτησης, πληρωμής και προφίλ. */
    @Override
    public void actionPerformed(ActionEvent e) {
        try {
            switch (e.getActionCommand()) {
                case "Register":
                    register();
                    break;
                case "BackToLogin":
                    view.showScreen(MainFrame.LOGIN);
                    break;
                case "Search":
                    search();
                    break;
                case "SelectSailing":
                    selectSailing();
                    break;
                case "AddPassenger":
                    addPassenger();
                    break;
                case "RemovePassenger":
                    removePassenger();
                    break;
                case "AddVehicle":
                    addVehicle();
                    break;
                case "RemoveVehicle":
                    removeVehicle();
                    break;
                case "BackToSearch":
                    navigate("MenuHome");
                    break;
                case "Hold":
                    hold();
                    break;
                case "ApplyPromo":
                    applyPromo();
                    break;
                case "Pay":
                    pay();
                    break;
                case "CancelHold":
                    cancelHold();
                    break;
                case "HoldExpired":
                    holdExpired();
                    break;
                case "CancelBooking":
                    cancelBooking();
                    break;
                case "AddMethod":
                    addPaymentMethod();
                    break;
                case "RemoveMethod":
                    removePaymentMethod();
                    break;
                default:
                    if (e.getActionCommand().startsWith("Menu")) {
                        navigate(e.getActionCommand());
                    }
                    break;
            }
        } catch (RuntimeException ex) {
            view.showError(UserMessages.of(ex));
        }
    }

    /** Αλλαγή κατηγορίας θέσης → ελεύθερες καμπίνες (FR-BK-08). */
    @Override
    public void itemStateChanged(ItemEvent e) {
        if (e.getStateChange() == ItemEvent.SELECTED && sailing != null) {
            loadCabins();
        }
    }

    // ------------------------------------------------------------------
    // Μενού
    // ------------------------------------------------------------------

    /** Μεταβαίνει στην επιλεγμένη οθόνη πελάτη, προστατεύοντας τυχόν ενεργή δέσμευση (HELD). */
    public void navigate(String command) {
        if (customer == null) {
            return;
        }
        if (isPaying() && !command.equals("MenuHome")) {
            // Δεν αφήνουμε την κράτηση «ορφανή»: η δέσμευση συνεχίζει να μετρά.
            view.showError("Ολοκληρώστε ή ακυρώστε πρώτα την πληρωμή (η δέσμευση θέσεων μετρά).");
            return;
        }
        switch (command) {
            case "MenuMyBookings":
                view.getMyBookingsView().showBookings(sortedBookings());
                view.showCustomerScreen(MainFrame.MY_BOOKINGS, 0, "Οι κρατήσεις μου");
                break;
            case "MenuProfile":
                view.getProfileView().showCustomer(customer);
                view.showCustomerScreen(MainFrame.PROFILE, 0, "Προφίλ");
                break;
            case "MenuNotifications":
                List<Notification> list = new ArrayList<>(customer.getNotifications());
                list.sort(Comparator.comparing(Notification::getSentAt,
                        Comparator.nullsLast(Comparator.<java.time.LocalDateTime>naturalOrder())).reversed());
                view.getNotificationsView().showNotifications(list);
                view.showCustomerScreen(MainFrame.NOTIFICATIONS, 0, "Ειδοποιήσεις");
                break;
            default: // MenuHome
                if (isPaying()) {
                    if (pendingAttempt != null) {
                        if (!view.confirm("Εγκατάλειψη πληρωμής", "Η πληρωμή IRIS περιμένει την έγκρισή σας.\n"
                                + "Να εγκαταλειφθεί και να αποδεσμευτούν οι θέσεις;\n"
                                + "Αν την εγκρίνετε αργότερα στην τράπεζα, τα χρήματα θα επιστραφούν.",
                                "Εγκατάλειψη πληρωμής")) {
                            return;
                        }
                        facade.abandonPayment(pendingAttempt);
                    } else {
                        if (!view.confirm("Ακύρωση κράτησης", "Να ακυρωθεί η κράτηση που δεν έχει πληρωθεί;",
                                "Ακύρωση κράτησης")) {
                            return;
                        }
                        facade.expireHold(booking);
                    }
                    view.getPaymentView().stopCountdown();
                    clearCart();
                }
                view.showCustomerScreen(MainFrame.SEARCH, 1, "Αναζήτηση & επιλογή δρομολογίου");
                break;
        }
    }

    private boolean isPaying() {
        return booking != null && booking.getStatus() == BookingStatus.HELD;
    }

    /** Από τη νεότερη στην παλιότερη. Η λίστα του πελάτη είναι ήδη με τη σειρά που έγιναν οι κρατήσεις. */
    private List<Booking> sortedBookings() {
        List<Booking> list = facade.myBookings(customer).stream()
                .filter(b -> b.getStatus() != BookingStatus.EXPIRED)
                .collect(Collectors.toList());
        Collections.reverse(list);
        return list;
    }

    // ------------------------------------------------------------------
    // Εγγραφή (FR-CUST-01)
    // ------------------------------------------------------------------

    /** Εκτελεί την εγγραφή νέου πελάτη και μεταβαίνει στην οθόνη σύνδεσης. */
    private void register() {
        RegisterView r = view.getRegisterView();
        Customer c = facade.register(r.getFullName(), r.getEmail(), r.getPassword(), r.getMobile(), r.getChannel());
        view.showDialogMessage("Επιτυχής δημιουργία λογαριασμού!");
        r.clear();
        view.getLoginView().setEmail(c.getEmail());
        view.showScreen(MainFrame.LOGIN);
    }

    // ------------------------------------------------------------------
    // Βήματα 1–2: αναζήτηση και επιλογή (FR-BK-01)
    // ------------------------------------------------------------------

    /** Εκτελεί ασύγχρονα την αναζήτηση δρομολογίων μέσω {@link SwingWorker}. */
    private void search() {
        final SearchView s = view.getSearchView();
        final gr.tuc.tuclines.model.fleet.Port from = s.getFromPort();
        final gr.tuc.tuclines.model.fleet.Port to = s.getToPort();
        final java.time.LocalDate date = s.getDate();
        s.setSearching(true);
        new SwingWorker<List<Sailing>, Void>() {
            @Override
            protected List<Sailing> doInBackground() {
                return facade.search(from, to, date);
            }

            @Override
            protected void done() {
                s.setSearching(false);
                try {
                    s.showSailings(get());
                } catch (InterruptedException | ExecutionException ex) {
                    view.showError(cause(ex));
                }
            }
        }.execute();
    }

    /** Προχωρά στο βήμα 3 με το επιλεγμένο δρομολόγιο, καθαρίζοντας προηγούμενο καλάθι. */
    private void selectSailing() {
        Sailing selected = view.getSearchView().getSelectedSailing();
        if (selected == null) {
            view.showError("Επιλέξτε ένα δρομολόγιο από τη λίστα.");
            return;
        }
        clearCart();
        sailing = selected;
        BookingView b = view.getBookingView();
        b.reset();
        b.setSailing(sailing);
        b.showPassengers(passengers);
        b.showVehicles(vehicles);
        loadCabins();
        view.showCustomerScreen(MainFrame.BOOKING, 3, "Στοιχεία επιβατών");
    }

    // ------------------------------------------------------------------
    // Βήμα 3: επιβάτες, όχημα, καμπίνα (FR-BK-02, 04, 06, 07, 08)
    // ------------------------------------------------------------------

    private void loadCabins() {
        BookingView b = view.getBookingView();
        SeatCategory cat = b.getSeatCategory();
        b.setCabins(cat.isCabin() ? facade.availableCabins(sailing, cat) : Collections.<Cabin>emptyList());
    }

    /** Επικυρώνει και προσθέτει επιβάτη στη λίστα της τρέχουσας κράτησης. */
    private void addPassenger() {
        BookingView b = view.getBookingView();
        if (passengers.size() >= BusinessRules.MAX_PASSENGERS_PER_BOOKING) {
            throw new IllegalStateException("Έως " + BusinessRules.MAX_PASSENGERS_PER_BOOKING + " επιβάτες ανά κράτηση.");
        }
        SeatCategory seat = b.getSeatCategory();
        Cabin cabin = b.getSelectedCabin();
        if (seat.isCabin()) {
            if (cabin == null) {
                throw new IllegalStateException("Δεν υπάρχουν ελεύθερες καμπίνες " + seat + " σε αυτό το δρομολόγιο.");
            }
            long inCabin = passengers.stream()
                    .filter(p -> p.cabin == cabin && !p.category.isInfant()).count();
            if (!b.getPassengerCategory().isInfant() && !cabin.fits((int) inCabin + 1)) {
                throw new IllegalStateException("Η καμπίνα " + cabin.getNumber() + " είναι γεμάτη. Επιλέξτε άλλη.");
            }
        }
        // Ο κατασκευαστής του Passenger ελέγχει ονοματεπώνυμο, ταυτότητα και δικαιολογητικό.
        new Passenger(b.getFullName(), b.getIdNumber(), b.getPassengerCategory(), seat, b.getDiscountDoc(),
                b.needsAssistance());
        passengers.add(new PassengerData(b.getFullName(), emptyToNull(b.getIdNumber()), b.getPassengerCategory(),
                seat, b.getDiscountDoc(), b.needsAssistance(), seat.isCabin() ? cabin : null));
        b.showPassengers(passengers);
        b.clearPassengerForm();
    }

    /** Αφαιρεί επιλεγμένο επιβάτη και αναπροσαρμόζει τους δείκτες οδηγών στα οχήματα. */
    private void removePassenger() {
        int i = view.getBookingView().getSelectedPassengerIndex();
        if (i < 0) {
            view.showError("Επιλέξτε επιβάτη από τη λίστα.");
            return;
        }
        passengers.remove(i);
        // Τα οχήματα του επιβάτη φεύγουν. Οι θέσεις των επόμενων οδηγών μετακινούνται κατά 1.
        List<VehicleData> kept = new ArrayList<>();
        for (VehicleData v : vehicles) {
            if (v.driverIndex < i) {
                kept.add(v);
            } else if (v.driverIndex > i) {
                kept.add(new VehicleData(v.type, v.licensePlate, v.driverIndex - 1, passengers.get(v.driverIndex - 1).fullName));
            }
        }
        vehicles.clear();
        vehicles.addAll(kept);
        view.getBookingView().showPassengers(passengers);
        view.getBookingView().showVehicles(vehicles);
    }

    /** Επικυρώνει και προσθέτει όχημα με επιλεγμένο οδηγό από τη λίστα επιβατών. */
    private void addVehicle() {
        BookingView b = view.getBookingView();
        int driver = b.getDriverIndex();
        if (driver < 0) {
            throw new IllegalStateException("Προσθέστε πρώτα τον οδηγό ως επιβάτη (BR-03).");
        }
        if (b.getPlate().isEmpty()) {
            throw new IllegalArgumentException("Απαιτείται αριθμός πινακίδας.");
        }
        if (passengers.get(driver).category.isInfant()) {
            throw new IllegalArgumentException("Βρέφος δεν μπορεί να είναι οδηγός.");
        }
        for (VehicleData v : vehicles) {
            if (v.driverIndex == driver) {
                throw new IllegalStateException(b.getDriverName() + " είναι ήδη οδηγός άλλου οχήματος (BR-03).");
            }
            if (v.licensePlate.equals(b.getPlate())) {
                throw new IllegalStateException("Το όχημα " + v.licensePlate + " έχει ήδη προστεθεί.");
            }
        }
        vehicles.add(new VehicleData(b.getVehicleType(), b.getPlate(), driver, b.getDriverName()));
        b.showVehicles(vehicles);
        b.clearVehicleForm();
    }

    private void removeVehicle() {
        int i = view.getBookingView().getSelectedVehicleIndex();
        if (i < 0) {
            view.showError("Επιλέξτε όχημα από τη λίστα.");
            return;
        }
        vehicles.remove(i);
        view.getBookingView().showVehicles(vehicles);
    }

    /** FR-BK-05: προσθήκη στο καλάθι = κράτηση Held με δέσμευση θέσεων. */
    private void hold() {
        booking = facade.hold(customer, sailing, passengers, vehicles);
        PaymentView p = view.getPaymentView();
        p.reset();
        p.setSummary(summary(booking));
        p.showCost(facade.cost(booking));
        p.setSavedMethods(customer.getPaymentMethods());
        long seconds = Duration.between(facade.currentTime(), booking.getHoldExpiresAt()).getSeconds();
        p.startCountdown((int) Math.max(0, seconds));
        view.showCustomerScreen(MainFrame.PAYMENT, 4, "Σύνοψη & πληρωμή");
    }

    /** Δημιουργεί σύνοψη κειμένου με επιβάτες, καμπίνες και οχήματα για την οθόνη πληρωμής. */
    private static String summary(Booking b) {
        Sailing s = b.getSailing();
        StringBuilder sb = new StringBuilder();
        sb.append("Κράτηση ").append(b.getCode()).append(" · ").append(s.getRoute().getDeparturePort().getName())
          .append(" → ").append(s.getRoute().getArrivalPort().getName()).append(" · ")
          .append(Ui.format(s.getEstimatedDeparture())).append(" · πλοίο ").append(s.getShip().getName()).append('\n');
        for (Passenger p : b.getPassengers()) {
            sb.append("• ").append(p.getFullName()).append(" – ").append(p.getSeatCategory());
            if (p.getCabin() != null) {
                sb.append(" (καμπίνα ").append(p.getCabin().getNumber()).append(')');
            }
            sb.append(", ").append(p.getCategory()).append('\n');
        }
        b.getVehicles().forEach(v -> sb.append("• Όχημα ").append(v).append(", οδηγός ")
                .append(v.getDriver().getFullName()).append('\n'));
        return sb.toString().trim();
    }

    // ------------------------------------------------------------------
    // Βήμα 4: πληρωμή (FR-BK-03, FR-PAY-01)
    // ------------------------------------------------------------------

    /** Εφαρμόζει κωδικό προσφοράς στην ενεργή κράτηση (BR-02) και ενημερώνει το κόστος. */
    private void applyPromo() {
        String code = view.getPaymentView().getPromoCode();
        if (code.isEmpty()) {
            view.showError("Γράψτε κωδικό προσφοράς.");
            return;
        }
        if (!facade.applyPromo(booking, code)) {
            view.showError("Ο κωδικός «" + code + "» δεν υπάρχει ή έχει λήξει.");
            return;
        }
        view.getPaymentView().showCost(facade.cost(booking));
        view.showDialogMessage("Ο κωδικός προσφοράς εφαρμόστηκε.");
    }

    private PaymentMethod chosenMethod() {
        PaymentView p = view.getPaymentView();
        switch (p.getPaymentMode()) {
            case PaymentView.SAVED:
                return p.getSelectedSavedMethod();
            case PaymentView.IRIS:
                return new PaymentMethod(PaymentType.IRIS, p.getIrisDetails());
            default:
                YearMonth expiry = checkCardDetails(p.getCardHolder(), p.getCardExpiry(), p.getCardCvv());
                return new PaymentMethod(PaymentType.CARD, p.getCardNumber(), p.getCardHolder(), expiry);
        }
    }

    /**
     * Κοινός έλεγχος στοιχείων κάρτας για την οθόνη πληρωμής και για το
     * παράθυρο «Μέθοδοι πληρωμής [Προσθήκη]». Το CVV ελέγχεται αλλά δεν αποθηκεύεται.
     *
     * @return ο μήνας λήξης της κάρτας
     */
    private YearMonth checkCardDetails(String holder, String expiryText, String cvv) {
        if (holder.isEmpty()) {
            throw new IllegalArgumentException("Συμπληρώστε το όνομα κατόχου.");
        }
        YearMonth expiry;
        try {
            expiry = YearMonth.parse(expiryText, DateTimeFormatter.ofPattern("MM/yy"));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Η ημερομηνία λήξης έχει τη μορφή ΜΜ/ΕΕ (π.χ. 08/29).");
        }
        if (expiry.isBefore(YearMonth.from(facade.currentTime()))) {
            throw new IllegalArgumentException("Η κάρτα έχει λήξει.");
        }
        checkCvv(cvv);
        return expiry;
    }

    private static void checkCvv(String cvv) {
        if (!cvv.matches("\\d{3,4}")) {
            throw new IllegalArgumentException("Το CVV είναι 3 ή 4 ψηφία.");
        }
    }

    /** Υπάρχει ήδη στο προφίλ μέθοδος ίδιου τύπου με τα ίδια ψηφία; */
    private boolean alreadySaved(PaymentMethod m) {
        String digits = m.getDetails().replaceAll("[\\s-]", "");
        for (PaymentMethod x : customer.getPaymentMethods()) {
            if (x.getType() == m.getType() && x.getDetails().replaceAll("[\\s-]", "").equals(digits)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Εκτελεί ασύγχρονα την πληρωμή σε {@link SwingWorker} και εμφανίζει τα e-tickets. Για IRIS το ίδιο
     * νήμα ρωτά την κατάσταση κάθε {@value PaymentAttempt#POLL_SECONDS}'' ως το οριστικό αποτέλεσμα ή ως
     * το δικό μας όριο αναμονής· η οθόνη δείχνει την εκκρεμότητα και ο πελάτης μπορεί να την εγκαταλείψει.
     */
    private void pay() {
        final PaymentView p = view.getPaymentView();
        final PaymentMethod method = chosenMethod();
        if (method == null || !method.isValid()) {
            view.showError("Μη έγκυρα στοιχεία πληρωμής. Ελέγξτε τον αριθμό κάρτας ή τα στοιχεία IRIS.");
            return;
        }
        final String cvv;
        if (method.getType() == PaymentType.CARD) {
            if (method.getExpiry() == null || method.getHolder().isEmpty()) {
                view.showError("Η αποθηκευμένη κάρτα δεν έχει κάτοχο ή ημερομηνία λήξης.\n"
                        + "Διαγράψτε τη από το προφίλ σας και προσθέστε τη ξανά.");
                return;
            }
            cvv = p.getCardCvv();
            checkCvv(cvv);
        } else {
            cvv = null;
        }
        final boolean saveToProfile = p.isSaveMethod() && !PaymentView.SAVED.equals(p.getPaymentMode());
        final Booking b = booking;
        final Customer payer = customer;
        p.setPaying(true);
        p.showPaymentStatus(null, false);
        new SwingWorker<PaymentAttempt, PaymentAttempt>() {
            @Override
            protected PaymentAttempt doInBackground() throws InterruptedException {
                PaymentAttempt attempt = facade.startPayment(b, method, cvv);
                if (attempt.getState() == PaymentAttempt.State.PENDING) {
                    publish(attempt);
                    long deadline = System.currentTimeMillis() + PaymentAttempt.MAX_WAIT_SECONDS * 1000L;
                    while (attempt.getState() == PaymentAttempt.State.PENDING
                            && System.currentTimeMillis() < deadline) {
                        Thread.sleep(PaymentAttempt.POLL_SECONDS * 1000L);
                        facade.checkPayment(attempt);
                        publish(attempt);
                    }
                    facade.giveUpPayment(attempt); // τίποτα, αν η πληρωμή κρίθηκε
                }
                return attempt;
            }

            @Override
            protected void process(List<PaymentAttempt> updates) {
                PaymentAttempt attempt = updates.get(updates.size() - 1);
                if (customer != payer || booking != b || attempt.isAbandoned()
                        || attempt.getState() != PaymentAttempt.State.PENDING) {
                    return;
                }
                pendingAttempt = attempt;
                p.pauseCountdown();
                p.setAwaitingApproval(attempt.getMessage()
                        + (attempt.getChecks() > 0 ? "\nΈλεγχοι κατάστασης: " + attempt.getChecks() : ""));
            }

            @Override
            protected void done() {
                PaymentAttempt attempt;
                try {
                    attempt = get();
                } catch (InterruptedException | ExecutionException ex) {
                    if (customer == payer && booking == b) {
                        pendingAttempt = null;
                        p.setPaying(false);
                        view.showError(cause(ex));
                    }
                    return;
                }
                if (attempt.isAbandoned()) {
                    // Ο πελάτης έφυγε από την πληρωμή. Αν την ενέκρινε τελικά, τα χρήματα επιστράφηκαν.
                    if (attempt.getState() == PaymentAttempt.State.REFUNDED && customer == payer) {
                        view.showDialogMessage(attempt.getMessage());
                    }
                    return;
                }
                if (customer != payer || booking != b) {
                    return; // αποσυνδέθηκε στο μεταξύ
                }
                pendingAttempt = null;
                p.setPaying(false);
                switch (attempt.getState()) {
                    case PAID:
                        if (saveToProfile && !alreadySaved(method)) {
                            facade.addPaymentMethod(customer, method);
                            view.getProfileView().showCustomer(customer);
                        }
                        p.stopCountdown();
                        view.getTicketsView().showTickets(b);
                        clearCart();
                        view.showCustomerScreen(MainFrame.TICKETS, 5, "e-tickets");
                        break;
                    case EXPIRED:
                        p.stopCountdown();
                        clearCart();
                        view.showCustomerScreen(MainFrame.SEARCH, 1, "Αναζήτηση & επιλογή δρομολογίου");
                        view.showError(attempt.getMessage());
                        break;
                    default:
                        // Απόρριψη: η κράτηση μένει HELD και η μέτρηση συνεχίζει από εκεί που σταμάτησε.
                        p.resumeCountdown();
                        p.showPaymentStatus(attempt.getMessage(), true);
                        view.showError(attempt.getMessage());
                        break;
                }
            }
        }.execute();
    }

    private void cancelHold() {
        navigate("MenuHome");
    }

    /** Τέλος της αντίστροφης μέτρησης της PaymentView (FR-BK-05). */
    private void holdExpired() {
        if (!isPaying() || pendingAttempt != null) {
            return; // όσο εκκρεμεί πληρωμή IRIS οι θέσεις μένουν δεσμευμένες
        }
        facade.expireHold(booking);
        if (booking.getStatus() != BookingStatus.EXPIRED) {
            return; // η πληρωμή πρόλαβε
        }
        clearCart();
        view.showCustomerScreen(MainFrame.SEARCH, 1, "Αναζήτηση & επιλογή δρομολογίου");
        view.showError("Ο χρόνος δέσμευσης (" + OperatingPolicy.getInstance().getHoldDuration()
                + "') έληξε. Οι θέσεις αποδεσμεύτηκαν, κάντε ξανά την κράτηση.");
    }

    private void clearCart() {
        sailing = null;
        booking = null;
        pendingAttempt = null;
        passengers.clear();
        vehicles.clear();
    }

    // ------------------------------------------------------------------
    // Οι κρατήσεις μου: ακύρωση (FR-PAY-02, FR-PAY-04, BR-04)
    // ------------------------------------------------------------------

    /** Ακυρώνει την επιλεγμένη πληρωμένη κράτηση σε {@link SwingWorker} μετά από επιβεβαίωση επιστροφής. */
    private void cancelBooking() {
        final Booking b = view.getMyBookingsView().getSelectedBooking();
        if (b == null) {
            view.showError("Επιλέξτε κράτηση από τη λίστα.");
            return;
        }
        if (b.getStatus() != BookingStatus.PAID) {
            view.showError("Ακυρώνονται μόνο πληρωμένες κρατήσεις (η " + b.getCode() + " είναι " + b.getStatus() + ").");
            return;
        }
        double refund = facade.refundPreview(b);
        Sailing s = b.getSailing();
        String title;
        String text;
        if (s.getStatus() == SailingStatus.CANCELLED
                || s.delayMinutes() >= OperatingPolicy.getInstance().getFreeCancelDelayLimit()) {
            title = "Ακύρωση λόγω καθυστέρησης [FR-PAY-04]";
            text = "(!) Καθυστέρηση " + s.delayMinutes() + "' ≥ " + OperatingPolicy.getInstance().getFreeCancelDelayLimit()
                    + "' (BR-05):\n  • 100% επιστροφή ναύλου\n  • +" + Ui.money(BusinessRules.TICKET_FEE)
                    + " επιστροφή τέλους ανά εισιτήριο\n\nΠοσό που θα επιστραφεί: " + Ui.money(refund);
        } else {
            title = "Ακύρωση κράτησης " + b.getCode() + " [FR-PAY-02]";
            text = "(!) Υπολογισμός επιστροφής (BR-04):\n  • > 7 ημέρες πριν: 90%\n  • 7 ημέρες – 24 ώρες πριν: 50%\n"
                    + "  • < 24 ώρες πριν: 0%\n  • Τέλος " + Ui.money(BusinessRules.TICKET_FEE) + ": δεν επιστρέφεται\n\n"
                    + "Ποσό που θα επιστραφεί: " + Ui.money(refund);
        }
        if (!view.confirm(title, text, "Επιβεβαίωση")) {
            return;
        }
        final Customer owner = customer;
        view.getMyBookingsView().setCancelling(true);
        new SwingWorker<Double, Void>() {
            @Override
            protected Double doInBackground() {
                return facade.cancelBooking(b);
            }

            @Override
            protected void done() {
                view.getMyBookingsView().setCancelling(false);
                if (customer != owner) {
                    return; // αποσυνδέθηκε στο μεταξύ
                }
                try {
                    double refunded = get();
                    view.getMyBookingsView().showBookings(sortedBookings());
                    view.showDialogMessage(refunded > 0
                            ? "(!) Η κράτηση ακυρώθηκε! Τα χρήματα (" + Ui.money(refunded) + ") επιστράφηκαν άμεσα σε Κάρτα/IRIS."
                            : "(!) Η κράτηση ακυρώθηκε. Δεν προκύπτει ποσό επιστροφής.");
                } catch (InterruptedException | ExecutionException ex) {
                    view.showError(cause(ex));
                }
            }
        }.execute();
    }

    // ------------------------------------------------------------------
    // Προφίλ: μέθοδοι πληρωμής (FR-CUST-02)
    // ------------------------------------------------------------------

    private void addPaymentMethod() {
        PaymentMethodDialog d = new PaymentMethodDialog(view);
        d.setVisible(true); // modal: επιστρέφει όταν κλείσει
        if (!d.isSaved()) {
            return;
        }
        if (d.getNumber().isEmpty()) {
            throw new IllegalArgumentException("Συμπληρώστε τον αριθμό κάρτας ή τα στοιχεία IRIS.");
        }
        PaymentMethod method;
        if (d.getPaymentType() == PaymentType.CARD) {
            YearMonth expiry = checkCardDetails(d.getHolder(), d.getExpiry(), d.getCvv());
            method = new PaymentMethod(PaymentType.CARD, d.getNumber(), d.getHolder(), expiry);
        } else {
            method = new PaymentMethod(d.getPaymentType(), d.getNumber());
        }
        if (!method.isValid()) {
            throw new IllegalArgumentException("Μη έγκυρα στοιχεία πληρωμής. Ελέγξτε τον αριθμό κάρτας ή τα στοιχεία IRIS.");
        }
        facade.addPaymentMethod(customer, method);
        view.getProfileView().showCustomer(customer);
        view.showDialogMessage("(!) Η μέθοδος πληρωμής αποθηκεύτηκε στο προφίλ σας!");
    }

    private void removePaymentMethod() {
        PaymentMethod m = view.getProfileView().getSelectedMethod();
        if (m == null) {
            view.showError("Επιλέξτε μέθοδο πληρωμής.");
            return;
        }
        if (view.confirm("Διαγραφή", "Να διαγραφεί η μέθοδος " + m + ";", "Διαγραφή")) {
            facade.removePaymentMethod(customer, m);
            view.getProfileView().showCustomer(customer);
        }
    }

    // ------------------------------------------------------------------

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    /** Εξάγει το φιλικό προς τον χρήστη μήνυμα σφάλματος από τυχόν {@link ExecutionException}. */
    static String cause(Exception ex) {
        Throwable t = ex instanceof ExecutionException && ex.getCause() != null ? ex.getCause() : ex;
        return UserMessages.of(t);
    }
}
