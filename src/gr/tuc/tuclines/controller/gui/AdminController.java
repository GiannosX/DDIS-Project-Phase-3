package gr.tuc.tuclines.controller.gui;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

import javax.swing.SwingWorker;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.users.Administrator;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Ui;
import gr.tuc.tuclines.view.admin.FleetView;
import gr.tuc.tuclines.view.admin.PolicyView;
import gr.tuc.tuclines.view.admin.ScheduleView;
import gr.tuc.tuclines.view.admin.SimulationView;

/**
 * Controller των οθονών διαχειριστή: δρομολόγια (FR-ADM-02, 07, 08), στόλος και ναύλοι
 * (FR-ADM-01, 05, 06), πολιτική (FR-ADM-04, 09), προσομοίωση (FR-SIM-01..03). Η προσομοίωση τρέχει σε {@link SwingWorker}: κάθε βήμα
 * δημοσιεύεται ({@code publish}) και εμφανίζεται αμέσως, χωρίς να «παγώνει» το παράθυρο.
 */
public class AdminController implements ActionListener {

    /** Παύση ανάμεσα στα βήματα, για να προλαβαίνει ο χρήστης να βλέπει τα αποτελέσματα. */
    private static final long STEP_PAUSE_MS = 400;

    private static final String UNDO_HINT = "Αναιρείται από την καρτέλα «Δρομολόγια».";

    /** Βασικό παράθυρο της εφαρμογής (view). */
    private final MainFrame view;
    /** Facade επικοινωνίας με τους controllers του συστήματος. */
    private final TucLinesFacade facade;
    /** Ο τρέχων συνδεδεμένος διαχειριστής (null όταν δεν είναι συνδεδεμένος). */
    private Administrator admin;
    /** Εργάτης παρασκηνίου ({@link SwingWorker}) για ασύγχρονη εκτέλεση της προσομοίωσης. */
    private SwingWorker<Void, List<String>> worker;
    private boolean simStarted;
    private LocalDateTime simFrom, simTo;
    private int stepsDone;
    /** Ειδοποιήσεις που στάλθηκαν μέσα σε βήμα: μπαίνουν στο log κάτω από το βήμα τους. */
    private final List<String> pendingNotes = new ArrayList<>();
    /** Flag που δείχνει αν εκτελείται αυτή τη στιγμή ένα βήμα προσομοίωσης. */
    private volatile boolean stepping;

    /**
     * Δημιουργεί τον controller διαχειριστή και συνδέει τα κουμπιά και τις ειδοποιήσεις.
     *
     * @param view          το κεντρικό παράθυρο του GUI
     * @param facade        η πρόσοψη ({@link TucLinesFacade}) προς τη λογική του συστήματος
     * @param notifications η υπηρεσία ειδοποιήσεων για καταγραφή στο log προσομοίωσης
     */
    public AdminController(MainFrame view, TucLinesFacade facade, NotificationService notifications) {
        this.view = view;
        this.facade = facade;
        view.getScheduleView().addButtonObserver(this);
        view.getPolicyView().addButtonObserver(this);
        view.getSimulationView().addButtonObserver(this);
        view.getFleetView().addButtonObserver(this);
        // FR-SIM-03: οι ειδοποιήσεις κάθε βήματος φαίνονται στο log της προσομοίωσης.
        notifications.addListener(this::onNotification);
    }

    /** Αρχικοποιεί τις οθόνες διαχειριστή κατά τη σύνδεσή του. */
    public void start(Administrator a) {
        admin = a;
        ScheduleView s = view.getScheduleView();
        s.setShips(facade.getShips());
        showSchedule();
        PolicyView p = view.getPolicyView();
        p.setPolicies(facade.getPriorityPolicies());
        p.showPolicy(OperatingPolicy.getInstance());
        if (!simStarted) {
            LocalDateTime now = facade.currentTime();
            LocalDateTime end = facade.suggestedSimulationEnd();
            view.getSimulationView().setRange(now, end);
            view.getSimulationView().showClock(now, 0, (int) Duration.between(now, end).toHours());
        }
    }

    /** Σταματά τυχόν ενεργή προσομοίωση και καθαρίζει τον συνδεδεμένο διαχειριστή. */
    public void stop() {
        stopSimulation();
        admin = null;
    }

    /** Διαχειρίζεται τις ενέργειες κουμπιών από τις καρτέλες του διαχειριστή. */
    @Override
    public void actionPerformed(ActionEvent e) {
        if (admin == null) {
            return;
        }
        try {
            switch (e.getActionCommand()) {
                case "RefreshSchedule":
                    showSchedule();
                    break;
                case "UndoChanges":
                    undoChanges();
                    break;
                case "ChangeTime":
                    changeTime(false);
                    break;
                case "DelaySailing":
                    changeTime(true);
                    break;
                case "ChangeShip":
                    changeShip();
                    break;
                case "CancelSailing":
                    cancelSailing();
                    break;
                case "SaveCapacity":
                    saveCapacity();
                    break;
                case "SaveFare":
                    saveFare();
                    break;
                case "CreateSailings":
                    createSailings();
                    break;
                case "SavePolicy":
                    savePolicy();
                    break;
                case "LoadPolicy":
                    view.getPolicyView().showPolicy(OperatingPolicy.getInstance());
                    break;
                case "SimRun":
                    runSimulation(Integer.MAX_VALUE);
                    break;
                case "SimStep":
                    runSimulation(1);
                    break;
                case "SimPause":
                    togglePause();
                    break;
                case "SimStop":
                    stopSimulation();
                    break;
                case "SimClear":
                    view.getSimulationView().clearLog();
                    break;
                default:
                    break;
            }
        } catch (RuntimeException ex) {
            view.showError(UserMessages.of(ex));
        }
    }

    // ------------------------------------------------------------------
    // Δρομολόγια
    // ------------------------------------------------------------------

    /** Πίνακας δρομολογίων, ιστορικό αλλαγών και στόλος. */
    private void showSchedule() {
        view.getScheduleView().showSailings(facade.getSailings());
        view.getScheduleView().showHistory(facade.changeHistory());
        view.getFleetView().showFleet(facade.getShips(), facade.getRoutes(), facade.getTemplates());
    }

    /** Επιστρέφει το επιλεγμένο δρομολόγιο ή πετά exception αν δεν έχει επιλεγεί κανένα. */
    private Sailing selectedSailing() {
        Sailing s = view.getScheduleView().getSelectedSailing();
        if (s == null) {
            throw new IllegalStateException("Επιλέξτε δρομολόγιο από τον πίνακα.");
        }
        return s;
    }

    /** FR-ADM-07 (αλλαγή ώρας) ή καθυστέρηση για δοκιμή των FR-OPS-02/03/06. */
    private void changeTime(boolean asDelay) {
        Sailing s = selectedSailing();
        LocalDateTime t = Ui.parseDateTime(view.getScheduleView().getNewTime());
        String what = asDelay ? "Καθυστέρηση" : "Αλλαγή ώρας";
        if (!view.confirm(what, what + " του " + s.getId() + " σε " + Ui.format(t)
                + ";\nΘα ειδοποιηθούν πελάτες και πρακτορεία.", "Επιβεβαίωση")) {
            return;
        }
        if (asDelay) {
            facade.delaySailing(s, t);
        } else {
            facade.changeSailingTime(s, t);
        }
        showSchedule();
        view.showDialogMessage(s.getId() + ": " + s.getStatus() + ", αναχώρηση " + Ui.format(s.getEstimatedDeparture()));
    }

    /** Αλλάζει το πλοίο του επιλεγμένου δρομολογίου, αν χωρούν οι υπάρχουσες κρατήσεις (FR-ADM-02). */
    private void changeShip() {
        Sailing s = selectedSailing();
        Ship ship = view.getScheduleView().getSelectedShip();
        if (ship == null || ship == s.getShip()) {
            view.showError("Επιλέξτε διαφορετικό πλοίο.");
            return;
        }
        if (facade.changeSailingShip(s, ship)) {
            showSchedule();
            view.showDialogMessage("Το " + s.getId() + " εκτελείται πλέον με το " + ship.getName() + ".");
        } else {
            view.showError("Δεν επιτρέπεται: οι υπάρχουσες κρατήσεις δεν χωρούν στο " + ship.getName()
                    + " ή το δρομολόγιο έχει αναχωρήσει (FR-ADM-02).");
        }
    }

    /** Ακυρώνει το επιλεγμένο δρομολόγιο μετά από επιβεβαίωση και επιστρέφει χρήματα (FR-ADM-08). */
    private void cancelSailing() {
        Sailing s = selectedSailing();
        if (!view.confirm("Ακύρωση δρομολογίου", "Ακύρωση του " + s.getId()
                + ";\nΟι πελάτες θα λάβουν αυτόματα 100% + τέλος και θα ειδοποιηθούν μαζί με τα πρακτορεία.",
                "Ακύρωση δρομολογίου")) {
            return;
        }
        int refunded = facade.cancelSailing(s);
        showSchedule();
        view.showDialogMessage("Το " + s.getId() + " ακυρώθηκε. Επιστροφές σε " + refunded + " κρατήσεις.");
    }

    /** [Lab 10 — Command] Όπως η undoOperationsAfterIndex: αναιρεί ό,τι έγινε μετά από την επιλεγμένη αλλαγή. */
    private void undoChanges() {
        int index = view.getScheduleView().getSelectedChange();
        try {
            facade.undoChanges(index);
        } finally {
            showSchedule(); // σε αποτυχία μπορεί να έχουν ήδη αναιρεθεί οι νεότερες αλλαγές
        }
    }

    // ------------------------------------------------------------------
    // Στόλος, ναύλοι, νέα δρομολόγια
    // ------------------------------------------------------------------

    /** FR-ADM-05 */
    private void saveCapacity() {
        FleetView f = view.getFleetView();
        Ship ship = f.getSelectedShip();
        if (ship == null) {
            throw new IllegalStateException("Επιλέξτε πλοίο.");
        }
        facade.changeCapacity(ship, f.getDeckSeats(), f.getNumberedSeats(), f.getCarSpaces(),
                f.getMotorcycleSpaces(), f.getTruckSpaces());
        showSchedule();
        view.showDialogMessage("Η χωρητικότητα του πλοίου " + ship.getName() + " άλλαξε.\n" + UNDO_HINT);
    }

    /** FR-ADM-06 */
    private void saveFare() {
        FleetView f = view.getFleetView();
        if (f.getSelectedRoute() == null) {
            throw new IllegalStateException("Επιλέξτε γραμμή.");
        }
        facade.changeFare(f.getSelectedRoute(), f.getCategory(), f.getSeason(), Ui.parseMoney(f.getPrice()));
        showSchedule();
        view.showDialogMessage("Ο νέος ναύλος ισχύει για τις νέες κρατήσεις.\n" + UNDO_HINT);
    }

    /** FR-ADM-01, [Lab 9 — Prototype]: τα νέα δρομολόγια γίνονται από αντίγραφο του προτύπου. */
    private void createSailings() {
        FleetView f = view.getFleetView();
        if (f.getSelectedTemplate() == null) {
            throw new IllegalStateException("Επιλέξτε πρότυπο.");
        }
        int created = facade.createSailings(f.getSelectedTemplate(), f.getNewCode(),
                Ui.parseTime(f.getDepartureTime()), Ui.parseDate(f.getFrom()), Ui.parseDate(f.getTo()));
        showSchedule();
        view.showDialogMessage("Δημιουργήθηκαν " + created + " δρομολόγια με κωδικό "
                + f.getNewCode().trim().toUpperCase() + ".");
    }

    // ------------------------------------------------------------------
    // Πολιτική
    // ------------------------------------------------------------------

    /** Αποθηκεύει τις νέες παραμέτρους της πολιτικής λειτουργίας (FR-ADM-04, FR-ADM-09). */
    private void savePolicy() {
        PolicyView p = view.getPolicyView();
        facade.updatePolicy(p.getCancelDelayLimit(), p.getFreeCancelDelayLimit(), p.getWarningBeaufortLimit(),
                p.getHoldDuration(), p.getAgencyPriority());
        view.showDialogMessage("Οι ρυθμίσεις αποθηκεύτηκαν και ισχύουν άμεσα.");
    }

    // ------------------------------------------------------------------
    // Προσομοίωση (FR-SIM-01..03)
    // ------------------------------------------------------------------

    /** Εκκινεί ή συνεχίζει την προσομοίωση σε {@link SwingWorker} για έως {@code maxSteps} βήματα. */
    private void runSimulation(final int maxSteps) {
        final SimulationView sv = view.getSimulationView();
        LocalDateTime from = Ui.parseDateTime(sv.getFrom());
        LocalDateTime to = Ui.parseDateTime(sv.getTo());
        if (!simStarted || !from.equals(simFrom) || !facade.hasNextStep()) {
            facade.startSimulation(from, to); // FR-SIM-01
            simStarted = true;
            simFrom = from;
            simTo = to;
            stepsDone = 0;
            sv.appendLog(Collections.singletonList("=== Προσομοίωση " + Ui.format(from) + " → " + Ui.format(to) + " ==="));
        } else if (!to.equals(simTo)) {
            facade.startSimulation(facade.currentTime(), to); // άλλαξε μόνο η λήξη: συνέχεια από εδώ που είμαστε
            simTo = to;
            sv.appendLog(Collections.singletonList("=== Νέα λήξη: " + Ui.format(to) + " ==="));
        }
        final int total = (int) Duration.between(simFrom, simTo).toHours();
        sv.setRunning(true);
        worker = new SwingWorker<Void, List<String>>() {
            @Override
            protected Void doInBackground() throws Exception {
                int done = 0;
                while (!isCancelled() && done < maxSteps && facade.hasNextStep()) {
                    facade.awaitTurn(); // [Lab 10 — Monitor Object] περιμένει εδώ όσο ισχύει η παύση
                    if (isCancelled()) {
                        break; // διακοπή μέσα στην παύση
                    }
                    stepping = true;
                    List<String> lines;
                    try {
                        lines = new ArrayList<>(facade.step()); // FR-SIM-02: ωριαίο βήμα
                    } finally {
                        stepping = false;
                    }
                    synchronized (pendingNotes) {
                        lines.addAll(pendingNotes);
                        pendingNotes.clear();
                    }
                    publish(lines);
                    done++;
                    if (maxSteps > 1) {
                        Thread.sleep(STEP_PAUSE_MS);
                    }
                }
                return null;
            }

            @Override
            protected void process(List<List<String>> chunks) {
                for (List<String> lines : chunks) {
                    stepsDone++;
                    sv.appendLog(lines); // FR-SIM-03
                }
                sv.showClock(facade.currentTime(), stepsDone, total);
            }

            @Override
            protected void done() {
                sv.setRunning(false);
                sv.showClock(facade.currentTime(), stepsDone, total);
                try {
                    get();
                    if (!facade.hasNextStep()) {
                        sv.appendLog(Collections.singletonList("=== Τέλος προσομοίωσης ==="));
                        sv.setRange(simTo, simTo.plusDays(1)); // η επόμενη εκτέλεση συνεχίζει από το τέλος
                    }
                } catch (CancellationException ex) {
                    sv.appendLog(Collections.singletonList("=== Διακοπή από τον χρήστη ==="));
                } catch (InterruptedException | ExecutionException ex) {
                    view.showError(CustomerController.cause(ex));
                }
                if (admin != null) {
                    showSchedule();
                }
            }
        };
        worker.execute();
    }

    /**
     * Χωρίς interrupt: το βήμα που τρέχει στέλνει αποτελέσματα στο δίκτυο, οπότε το αφήνουμε να
     * τελειώσει και σταματάμε πριν από το επόμενο.
     */
    private void stopSimulation() {
        if (worker != null) {
            worker.cancel(false);
        }
        facade.resumeSimulation(); // αν ήταν σε παύση, το νήμα ξυπνά για να τελειώσει
    }

    /**
     * [Lab 10 — Monitor Object] Όπως τα κουμπιά του SwingNumPad: το Swing thread αλλάζει την
     * κατάσταση και ξυπνά το νήμα που περιμένει.
     */
    private void togglePause() {
        SimulationView sv = view.getSimulationView();
        boolean pause = !sv.isPaused();
        if (pause) {
            facade.pauseSimulation();
        } else {
            facade.resumeSimulation();
        }
        sv.setPaused(pause);
        sv.appendLog(Collections.singletonList(pause ? "=== Παύση ===" : "=== Συνέχεια ==="));
    }

    /** Observer ειδοποιήσεων: καταγράφει κάθε αποστολή στο log της προσομοίωσης (FR-SIM-03). */
    private void onNotification(Notification n) {
        String to = n.getCustomer() != null ? n.getCustomer().getEmail() : n.getAgency().getCode();
        String line = "  ✉ " + n.getType() + " [" + n.getChannel() + " → " + to + "] " + n.getSailing().getId();
        if (stepping) {
            synchronized (pendingNotes) {
                pendingNotes.add(line);
            }
        } else {
            view.getSimulationView().appendLog(Collections.singletonList(line));
        }
    }
}
