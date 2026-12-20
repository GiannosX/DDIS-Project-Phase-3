package gr.tuc.tuclines.view.admin;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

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
    JTextField newTime;
    JComboBox<Ship> ships;
    JButton changeTime, delay, changeShip, cancel, refresh;
    private final List<Sailing> shown = new ArrayList<>();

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

        newTime = new JTextField(14);
        ships = new JComboBox<>();
        changeTime = Ui.button("Αλλαγή ώρας", "ChangeTime");
        delay = Ui.button("Καθυστέρηση", "DelaySailing");
        delay.setToolTipText("Για δοκιμή: δρομολόγιο σε «Καθυστέρηση» έως τη νέα ώρα (FR-OPS-02/06)");
        changeShip = Ui.button("Αλλαγή πλοίου", "ChangeShip");
        cancel = Ui.button("Ακύρωση δρομολογίου", "CancelSailing");
        refresh = Ui.button("Ανανέωση", "RefreshSchedule");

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
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(actions, BorderLayout.NORTH);
        bottom.add(actions2, BorderLayout.SOUTH);

        add(Ui.title("ΔΡΟΜΟΛΟΓΙΑ"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    public void setShips(List<Ship> list) {
        ships.setModel(new DefaultComboBoxModel<>(list.toArray(new Ship[0])));
    }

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
        if (idx >= 0) {
            table.setRowSelectionInterval(idx, idx);
        }
    }

    public Sailing getSelectedSailing() {
        int row = table.getSelectedRow();
        return row < 0 || row >= shown.size() ? null : shown.get(row);
    }

    public String getNewTime() {
        return newTime.getText();
    }

    public Ship getSelectedShip() {
        return (Ship) ships.getSelectedItem();
    }

    public void addButtonObserver(ActionListener listener) {
        changeTime.addActionListener(listener);
        delay.addActionListener(listener);
        changeShip.addActionListener(listener);
        cancel.addActionListener(listener);
        refresh.addActionListener(listener);
    }
}
