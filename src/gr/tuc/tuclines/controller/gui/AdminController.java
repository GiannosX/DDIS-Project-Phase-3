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
import gr.tuc.tuclines.view.admin.PolicyView;
import gr.tuc.tuclines.view.admin.ScheduleView;
import gr.tuc.tuclines.view.admin.SimulationView;

/**
 * Controller των οθονών διαχειριστή: δρομολόγια (FR-ADM-02, 07, 08), πολιτική (FR-ADM-04, 09),
 * προσομοίωση (FR-SIM-01..03). Η προσομοίωση τρέχει σε {@link SwingWorker}: κάθε βήμα
 * δημοσιεύεται ({@code publish}) και εμφανίζεται αμέσως, χωρίς να «παγώνει» το παράθυρο.
 */
public class AdminController implements ActionListener {

    /** Παύση ανάμεσα στα βήματα, για να προλαβαίνει ο χρήστης να βλέπει τα αποτελέσματα. */
    private static final long STEP_PAUSE_MS = 400;

    private final MainFrame view;
    private final TucLinesFacade facade;
    private Administrator admin;
    private SwingWorker<Void, List<String>> worker;
    private boolean simStarted;
    private LocalDateTime simFrom, simTo;
    private int stepsDone;
    /** Ειδοποιήσεις που στάλθηκαν μέσα σε βήμα: μπαίνουν στο log κάτω από το βήμα τους. */
    private final List<String> pendingNotes = new ArrayList<>();
    private volatile boolean stepping;

    public AdminController(MainFrame view, TucLinesFacade facade, NotificationService notifications) {
        this.view = view;
        this.facade = facade;
        view.getScheduleView().addButtonObserver(this);
        view.getPolicyView().addButtonObserver(this);
        view.getSimulationView().addButtonObserver(this);
        // FR-SIM-03: οι ειδοποιήσεις κάθε βήματος φαίνονται στο log της προσομοίωσης.
        notifications.addListener(this::onNotification);
    }

    public void start(Administrator a) {
        admin = a;
        ScheduleView s = view.getScheduleView();
        s.setShips(facade.getShips());
        s.showSailings(facade.getSailings());
        PolicyView p = view.getPolicyView();
        p.setPolicies(facade.getPriorityPolicies());
        p.showPolicy(OperatingPolicy.getInstance());
        if (!simStarted) {
            LocalDateTime now = facade.currentTime();
            view.getSimulationView().setRange(now, now.plusDays(1));
            view.getSimulationView().showClock(now, 0, 24);
        }
    }

    public void stop() {
        if (worker != null) {
            worker.cancel(true);
        }
        admin = null;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (admin == null) {
            return;
        }
        try {
            switch (e.getActionCommand()) {
                case "RefreshSchedule":
                    view.getScheduleView().showSailings(facade.getSailings());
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
                case "SimStop":
                    if (worker != null) {
                        worker.cancel(true);
                    }
                    break;
                case "SimClear":
                    view.getSimulationView().clearLog();
                    break;
                default:
                    break;
            }
        } catch (RuntimeException ex) {
            view.showError(ex.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Δρομολόγια
    // ------------------------------------------------------------------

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
        view.getScheduleView().showSailings(facade.getSailings());
        view.showDialogMessage(s.getId() + ": " + s.getStatus() + ", αναχώρηση " + Ui.format(s.getEstimatedDeparture()));
    }

    private void changeShip() {
        Sailing s = selectedSailing();
        Ship ship = view.getScheduleView().getSelectedShip();
        if (ship == null || ship == s.getShip()) {
            view.showError("Επιλέξτε διαφορετικό πλοίο.");
            return;
        }
        if (facade.changeSailingShip(s, ship)) {
            view.getScheduleView().showSailings(facade.getSailings());
            view.showDialogMessage("Το " + s.getId() + " εκτελείται πλέον με το " + ship.getName() + ".");
        } else {
            view.showError("Δεν επιτρέπεται: οι υπάρχουσες κρατήσεις δεν χωρούν στο " + ship.getName()
                    + " ή το δρομολόγιο έχει αναχωρήσει (FR-ADM-02).");
        }
    }

    private void cancelSailing() {
        Sailing s = selectedSailing();
        if (!view.confirm("Ακύρωση δρομολογίου", "Ακύρωση του " + s.getId()
                + ";\nΟι πελάτες θα λάβουν αυτόματα 100% + τέλος και θα ειδοποιηθούν μαζί με τα πρακτορεία.",
                "Ακύρωση δρομολογίου")) {
            return;
        }
        int refunded = facade.cancelSailing(s);
        view.getScheduleView().showSailings(facade.getSailings());
        view.showDialogMessage("Το " + s.getId() + " ακυρώθηκε. Επιστροφές σε " + refunded + " κρατήσεις.");
    }

    // ------------------------------------------------------------------
    // Πολιτική
    // ------------------------------------------------------------------

    private void savePolicy() {
        PolicyView p = view.getPolicyView();
        facade.updatePolicy(p.getCancelDelayLimit(), p.getFreeCancelDelayLimit(), p.getWarningBeaufortLimit(),
                p.getHoldDuration(), p.getAgencyPriority());
        view.showDialogMessage("Οι ρυθμίσεις αποθηκεύτηκαν και ισχύουν άμεσα.");
    }

    // ------------------------------------------------------------------
    // Προσομοίωση (FR-SIM-01..03)
    // ------------------------------------------------------------------

    private void runSimulation(final int maxSteps) {
        final SimulationView sv = view.getSimulationView();
        LocalDateTime from = Ui.parseDateTime(sv.getFrom());
        LocalDateTime to = Ui.parseDateTime(sv.getTo());
        if (!simStarted || !from.equals(simFrom) || !to.equals(simTo) || !facade.hasNextStep()) {
            facade.startSimulation(from, to); // FR-SIM-01
            simStarted = true;
            simFrom = from;
            simTo = to;
            stepsDone = 0;
            sv.appendLog(Collections.singletonList("=== Προσομοίωση " + Ui.format(from) + " → " + Ui.format(to) + " ==="));
        }
        final int total = (int) Duration.between(simFrom, simTo).toHours();
        sv.setRunning(true);
        worker = new SwingWorker<Void, List<String>>() {
            @Override
            protected Void doInBackground() throws Exception {
                int done = 0;
                while (!isCancelled() && done < maxSteps && facade.hasNextStep()) {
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
                    }
                } catch (CancellationException ex) {
                    sv.appendLog(Collections.singletonList("=== Διακοπή από τον χρήστη ==="));
                } catch (InterruptedException | ExecutionException ex) {
                    view.showError("Σφάλμα στο βήμα της προσομοίωσης: " + CustomerController.cause(ex));
                }
                if (admin != null) {
                    view.getScheduleView().showSailings(facade.getSailings());
                }
            }
        };
        worker.execute();
    }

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
