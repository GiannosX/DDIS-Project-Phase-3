package gr.tuc.tuclines.controller.gui;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.util.Collections;

import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.PortEmployee;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.employee.CheckInView;

/** Controller της οθόνης υπαλλήλου λιμένα: check-in επιβατών και οχημάτων (FR-CHK-02..04). */
public class EmployeeController implements ActionListener, ItemListener {

    /** Κύριο παράθυρο GUI. */
    private final MainFrame view;
    /** Facade προς τη λογική του συστήματος. */
    private final TucLinesFacade facade;
    /** Ο τρέχων συνδεδεμένος υπάλληλος λιμένα. */
    private PortEmployee employee;

    /**
     * Δημιουργεί τον controller υπαλλήλου λιμένα και συνδέει τους listeners της CheckInView.
     *
     * @param view   το κεντρικό παράθυρο
     * @param facade η πρόσοψη ({@link TucLinesFacade}) προς το σύστημα
     */
    public EmployeeController(MainFrame view, TucLinesFacade facade) {
        this.view = view;
        this.facade = facade;
        view.getCheckInView().addButtonObserver(this);
        view.getCheckInView().addComboObserver(this);
    }

    /** Αρχικοποιεί την οθόνη check-in κατά τη σύνδεση του υπαλλήλου λιμένα. */
    public void start(PortEmployee e) {
        employee = e;
        view.getCheckInView().setEmployee(e);
        refresh();
    }

    /** Καθαρίζει την αναφορά στον συνδεδεμένο υπάλληλο κατά την αποσύνδεση. */
    public void stop() {
        employee = null;
    }

    /** Διαχειρίζεται τα κουμπιά check-in επιβάτη, check-in οχήματος και ανανέωσης. */
    @Override
    public void actionPerformed(ActionEvent e) {
        if (employee == null) {
            return;
        }
        try {
            switch (e.getActionCommand()) {
                case "CheckInPassenger":
                    checkInPassenger();
                    break;
                case "CheckInVehicle":
                    checkInVehicle();
                    break;
                case "RefreshCheckIn":
                    refresh();
                    break;
                default:
                    break;
            }
        } catch (RuntimeException ex) {
            view.showError(UserMessages.of(ex));
        }
    }

    /** Ενημερώνει τις λίστες επιβατών και οχημάτων όταν αλλάζει το επιλεγμένο δρομολόγιο. */
    @Override
    public void itemStateChanged(ItemEvent e) {
        if (e.getStateChange() == ItemEvent.SELECTED && employee != null) {
            showLists();
        }
    }

    /** Ανανεώνει τα διαθέσιμα δρομολόγια του λιμένα και τις λίστες επιβίβασης. */
    private void refresh() {
        view.getCheckInView().setSailings(facade.sailingsFor(employee));
        showLists();
    }

    /** Εμφανίζει τους επιβάτες και τα οχήματα του επιλεγμένου δρομολογίου. */
    private void showLists() {
        CheckInView v = view.getCheckInView();
        Sailing s = v.getSelectedSailing();
        v.showSailingStatus(s);
        if (s == null) {
            v.showPassengers(Collections.<Passenger>emptyList());
            v.showVehicles(Collections.<Vehicle>emptyList());
            return;
        }
        v.showPassengers(facade.passengersOf(employee, s));
        v.showVehicles(facade.vehiclesOf(employee, s));
    }

    /** Εκτελεί το check-in του επιλεγμένου επιβάτη (FR-CHK-02). */
    private void checkInPassenger() {
        Passenger p = view.getCheckInView().getSelectedPassenger();
        if (p == null) {
            view.showError("Επιλέξτε επιβάτη από τη λίστα.");
            return;
        }
        facade.checkInPassenger(employee, p);
        showLists();
        view.showDialogMessage(p.getFullName() + ": επιβιβάστηκε."
                + (p.isNeedsAssistance() ? "\n(!) Ο επιβάτης χρειάζεται βοήθεια επιβίβασης." : ""));
    }

    /** Εκτελεί το check-in του επιλεγμένου οχήματος (FR-CHK-04). */
    private void checkInVehicle() {
        Vehicle v = view.getCheckInView().getSelectedVehicle();
        if (v == null) {
            view.showError("Επιλέξτε όχημα από τη λίστα.");
            return;
        }
        facade.checkInVehicle(employee, v);
        showLists();
        view.showDialogMessage("Το όχημα " + v.getLicensePlate() + " επιβιβάστηκε.");
    }
}
