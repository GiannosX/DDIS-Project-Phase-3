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

    private final MainFrame view;
    private final TucLinesFacade facade;
    private PortEmployee employee;

    public EmployeeController(MainFrame view, TucLinesFacade facade) {
        this.view = view;
        this.facade = facade;
        view.getCheckInView().addButtonObserver(this);
        view.getCheckInView().addComboObserver(this);
    }

    public void start(PortEmployee e) {
        employee = e;
        view.getCheckInView().setEmployee(e);
        refresh();
    }

    public void stop() {
        employee = null;
    }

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

    @Override
    public void itemStateChanged(ItemEvent e) {
        if (e.getStateChange() == ItemEvent.SELECTED && employee != null) {
            showLists();
        }
    }

    private void refresh() {
        view.getCheckInView().setSailings(facade.sailingsFor(employee));
        showLists();
    }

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
