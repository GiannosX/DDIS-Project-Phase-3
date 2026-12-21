package gr.tuc.tuclines.view.admin;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.view.Ui;

/** «boundary» Δρομολόγια: αλλαγή ώρας, αλλαγή πλοίου, ακύρωση (FR-ADM-02, 07, 08). */
public class ScheduleView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String[] COLUMNS =
        {"ID", "Γραμμή", "Πλοίο", "Προγραμματισμένη", "Εκτιμώμενη", "Κατάσταση", "Κρατήσεις", "Ελεύθ. θέσεις"};

    JTable table;
    DefaultTableModel tableModel;
    TableRowSorter<DefaultTableModel> sorter;
    JTextField filter, newTime;
    JComboBox<Ship> ships;
    JComboBox<String> history;
    JButton changeTime, delay, changeShip, cancel, refresh, undo;
    private final List<Sailing> shown = new ArrayList<>();

    /** Δημιουργεί την οθόνη διαχείρισης δρομολογίων με φίλτρο, πίνακα και ιστορικό αλλαγών. */
    public ScheduleView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        tableModel = new DefaultTableModel(COLUMNS, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(table.getFont().getSize() + 10);
        table.getSelectionModel().addListSelectionListener(e -> {
            Sailing s = getSelectedSailing();
            if (s != null) {
                newTime.setText(s.getEstimatedDeparture().format(Ui.DATE_TIME));
                ships.setSelectedItem(s.getShip());
            }
        });

        sorter = new TableRowSorter<>(tableModel);
        table.setRowSorter(sorter);
        for (int i = 0; i < COLUMNS.length; i++) {
            sorter.setSortable(i, false); // η σειρά μένει κατά ώρα αναχώρησης
        }

        filter = new JTextField(16);
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterPanel.add(new JLabel("Φίλτρο (κωδικός / γραμμή / πλοίο / ημερομηνία):"));
        filterPanel.add(filter);

        newTime = new JTextField(14);
        ships = new JComboBox<>();
        changeTime = Ui.button("Αλλαγή ώρας", "ChangeTime");
        delay = Ui.button("Καθυστέρηση", "DelaySailing");
        delay.setToolTipText("Για δοκιμή χωρίς απαγορευτικό: ισχύει έως το επόμενο βήμα προσομοίωσης (FR-OPS-03/06)");
        changeShip = Ui.button("Αλλαγή πλοίου", "ChangeShip");
        cancel = Ui.button("Ακύρωση δρομολογίου", "CancelSailing");
        refresh = Ui.button("Ανανέωση", "RefreshSchedule");

        history = new JComboBox<>();
        history.setPrototypeDisplayValue("Χωρητικότητα του ΠΛΟ → [0000, 0000, 000, 000, 00]");
        history.addItemListener(e -> enableUndo());
        undo = Ui.button("Επιστροφή εδώ", "UndoChanges");
        undo.setToolTipText("Αναιρεί όσες αλλαγές έγιναν μετά από την επιλεγμένη");

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        actions.add(new JLabel("Νέα ώρα (ηη/μμ/εεεε ωω:λλ):"));
        actions.add(newTime);
        actions.add(changeTime);
        actions.add(delay);
        actions.add(new JLabel("   Πλοίο:"));
        actions.add(ships);
        actions.add(changeShip);
        JPanel actions2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        actions2.add(cancel);
        actions2.add(refresh);
        actions2.add(new JLabel("   Αλλαγές:"));
        actions2.add(history);
        actions2.add(undo);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(actions, BorderLayout.NORTH);
        bottom.add(actions2, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.add(Ui.title("ΔΡΟΜΟΛΟΓΙΑ"), BorderLayout.NORTH);
        top.add(filterPanel, BorderLayout.SOUTH);
        showHistory(new ArrayList<>());

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    /** Ορίζει τα διαθέσιμα πλοία για αντικατάσταση πλοίου σε δρομολόγιο. */
    public void setShips(List<Ship> list) {
        ships.setModel(new DefaultComboBoxModel<>(list.toArray(new Ship[0])));
    }

    /** Εμφανίζει τα δρομολόγια στον πίνακα διατηρώντας την τρέχουσα επιλογή αν υπάρχει ακόμη. */
    public void showSailings(List<Sailing> sailings) {
        Sailing selected = getSelectedSailing();
        shown.clear();
        shown.addAll(sailings);
        tableModel.setRowCount(0);
        for (Sailing s : sailings) {
            long active = s.getBookings().stream().filter(Booking::holdsCapacity).count();
            tableModel.addRow(new Object[] {
                s.getId(), s.getRoute().code(), s.getShip().getName(), Ui.format(s.getScheduledDeparture()),
                Ui.format(s.getEstimatedDeparture()), s.getStatus(), active,
                s.availableSeats(SeatCategory.DECK) + s.availableSeats(SeatCategory.SEAT)
            });
        }
        int idx = selected == null ? -1 : shown.indexOf(selected);
        int row = idx < 0 ? -1 : table.convertRowIndexToView(idx);
        if (row >= 0) {
            table.setRowSelectionInterval(row, row);
        }
    }

    /** Φιλτράρει τις γραμμές του πίνακα βάσει κωδικού, γραμμής, πλοίου ή εκτιμώμενης ώρας. */
    private void applyFilter() {
        String text = filter.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(text), 0, 1, 2, 4));
    }

    /**
     * [Lab 10 — Command] Οι αλλαγές, με επιλεγμένη τη νεότερη, όπως στο JComboBox του SwingCalculator.
     * Στη θέση 0 είναι πάντα η αρχική κατάσταση.
     */
    public void showHistory(List<String> changes) {
        history.setModel(new DefaultComboBoxModel<>(changes.toArray(new String[0])));
        history.setSelectedIndex(changes.size() - 1);
        enableUndo();
    }

    /** Αναίρεση γίνεται μόνο αν υπάρχουν αλλαγές μετά από την επιλεγμένη. */
    private void enableUndo() {
        undo.setEnabled(history.getSelectedIndex() < history.getItemCount() - 1);
    }

    /** @return η θέση της επιλεγμένης αλλαγής στο ιστορικό, ή -1 */
    public int getSelectedChange() {
        return history.getSelectedIndex();
    }

    // Getters επιλογών και πεδίων επεξεργασίας
    public Sailing getSelectedSailing() {
        int row = table.getSelectedRow();
        int index = row < 0 ? -1 : table.convertRowIndexToModel(row);
        return index < 0 || index >= shown.size() ? null : shown.get(index);
    }

    public String getNewTime() {
        return newTime.getText();
    }

    public Ship getSelectedShip() {
        return (Ship) ships.getSelectedItem();
    }

    /** Συνδέει παρατηρητή σε όλα τα κουμπιά ενεργειών δρομολογίου και αναίρεσης. */
    public void addButtonObserver(ActionListener listener) {
        changeTime.addActionListener(listener);
        delay.addActionListener(listener);
        changeShip.addActionListener(listener);
        cancel.addActionListener(listener);
        refresh.addActionListener(listener);
        undo.addActionListener(listener);
    }
}
