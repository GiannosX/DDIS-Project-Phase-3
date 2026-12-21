package gr.tuc.tuclines.view.admin;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.List;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.view.Ui;

/** «boundary» Όρια καιρού / καθυστέρησης και πολιτική προτεραιότητας (FR-ADM-04, FR-ADM-09). */
public class PolicyView extends JPanel {

    private static final long serialVersionUID = 1L;

    JSpinner cancelDelay, freeCancelDelay, warningBf, holdDuration;
    JComboBox<String> priority;
    JButton saveButton, reloadButton;

    /** Δημιουργεί την οθόνη διαμόρφωσης πολιτικής λειτουργίας. */
    public PolicyView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 60, 10, 60));

        cancelDelay = new JSpinner(new SpinnerNumberModel(180, 1, 24 * 60, 10));
        freeCancelDelay = new JSpinner(new SpinnerNumberModel(90, 1, 24 * 60, 10));
        warningBf = new JSpinner(new SpinnerNumberModel(8, 0, 12, 1));
        holdDuration = new JSpinner(new SpinnerNumberModel(15, 1, 120, 1));
        priority = new JComboBox<>();

        JPanel form = Ui.form(
                new String[] {
                    "Ακύρωση δρομολογίου όταν η καθυστέρηση φτάσει (λεπτά):",
                    "Δωρεάν ακύρωση για τον πελάτη από καθυστέρηση (λεπτά):",
                    "Προειδοποίηση «πιθανής διαταραχής» από (Bf):",
                    "Χρόνος δέσμευσης θέσεων πελάτη (λεπτά):",
                    "Πολιτική προτεραιότητας πρακτορείων:"},
                new JComponent[] {cancelDelay, freeCancelDelay, warningBf, holdDuration, priority});
        form.setBorder(Ui.section("Ρυθμίσεις λειτουργίας (χωρίς αλλαγή κώδικα)"));

        JLabel fixed = new JLabel("<html>Σταθεροί κανόνες: τέλος " + Ui.money(BusinessRules.TICKET_FEE)
                + " ανά εισιτήριο · check-in ανοίγει " + BusinessRules.CHECK_IN_OPENS_HOURS_BEFORE
                + " ώρες πριν · κλείνει " + BusinessRules.PASSENGER_SALES_CLOSE_MINUTES + "' (επιβάτες) / "
                + BusinessRules.VEHICLE_SALES_CLOSE_MINUTES + "' (οχήματα) πριν. Το ειδικό όριο Bf κάθε πλοίου "
                + "(π.χ. 7 Bf για την «Αράδαινα») ορίζεται στο πλοίο.</html>");

        saveButton = Ui.button("Αποθήκευση", "SavePolicy");
        reloadButton = Ui.button("Επαναφορά", "LoadPolicy");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(reloadButton);
        buttons.add(saveButton);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(form, BorderLayout.NORTH);
        center.add(fixed, BorderLayout.CENTER);
        center.add(buttons, BorderLayout.SOUTH);

        add(Ui.title("ΠΟΛΙΤΙΚΗ ΛΕΙΤΟΥΡΓΙΑΣ"), BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    /** Γεμίζει τις διαθέσιμες στρατηγικές προτεραιότητας πρακτορείων. */
    public void setPolicies(List<String> names) {
        priority.setModel(new DefaultComboBoxModel<>(names.toArray(new String[0])));
    }

    /** Προβάλλει τις τρέχουσες τιμές της {@link OperatingPolicy} στα πεδία της φόρμας. */
    public void showPolicy(OperatingPolicy p) {
        cancelDelay.setValue(p.getCancelDelayLimit());
        freeCancelDelay.setValue(p.getFreeCancelDelayLimit());
        warningBf.setValue(p.getWarningBeaufortLimit());
        holdDuration.setValue(p.getHoldDuration());
        priority.setSelectedItem(p.getAgencyPriority());
    }

    // Getters ρυθμίσεων πολιτικής
    public int getCancelDelayLimit() {
        return (Integer) cancelDelay.getValue();
    }

    public int getFreeCancelDelayLimit() {
        return (Integer) freeCancelDelay.getValue();
    }

    public int getWarningBeaufortLimit() {
        return (Integer) warningBf.getValue();
    }

    public int getHoldDuration() {
        return (Integer) holdDuration.getValue();
    }

    public String getAgencyPriority() {
        return (String) priority.getSelectedItem();
    }

    /** Συνδέει παρατηρητή στα κουμπιά αποθήκευσης και επαναφοράς πολιτικής. */
    public void addButtonObserver(ActionListener listener) {
        saveButton.addActionListener(listener);
        reloadButton.addActionListener(listener);
    }
}
