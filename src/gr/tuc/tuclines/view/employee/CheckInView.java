package gr.tuc.tuclines.view.employee;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.awt.event.ItemListener;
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
import javax.swing.RowFilter;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.PortEmployee;
import gr.tuc.tuclines.view.Ui;

/** «boundary» Check-in επιβατών και οχημάτων (FR-CHK-02, FR-CHK-03, FR-CHK-04). */
public class CheckInView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String[] P_COLUMNS =
        {"Ονοματεπώνυμο", "Ταυτότητα", "Κατηγορία", "Θέση", "Καμπίνα", "Κράτηση", "ΑμΕΑ", "Επιβιβάστηκε"};
    private static final String[] V_COLUMNS = {"Τύπος", "Πινακίδα", "Οδηγός", "Κράτηση", "Επιβιβάστηκε"};

    JLabel employeeLabel, sailingStatus;
    JComboBox<Sailing> sailings;
    JTextField filter;
    JTable passengerTable, vehicleTable;
    DefaultTableModel passengerModel, vehicleModel;
    TableRowSorter<DefaultTableModel> sorter;
    JButton checkInPassenger, checkInVehicle, refresh;
    private final List<Passenger> passengers = new ArrayList<>();
    private final List<Vehicle> vehicles = new ArrayList<>();

    /** Δημιουργεί την οθόνη check-in επιβατών και οχημάτων για τον υπάλληλο λιμένα. */
    public CheckInView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        employeeLabel = new JLabel(" ");
        sailings = new JComboBox<>();
        sailings.setRenderer(new javax.swing.DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                                   boolean selected, boolean focus) {
                Object text = value;
                if (value instanceof Sailing) {
                    Sailing s = (Sailing) value;
                    text = s.getId() + "  " + s.getRoute().code() + "  " + Ui.format(s.getEstimatedDeparture());
                }
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        sailingStatus = new JLabel(" ");
        refresh = Ui.button("Ανανέωση", "RefreshCheckIn");
        JPanel select = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        select.add(new JLabel("Δρομολόγιο:"));
        select.add(sailings);
        select.add(refresh);
        select.add(sailingStatus);

        JPanel top = new JPanel(new BorderLayout());
        top.add(Ui.title("CHECK-IN ΕΠΙΒΑΤΩΝ ΚΑΙ ΟΧΗΜΑΤΩΝ"), BorderLayout.NORTH);
        top.add(employeeLabel, BorderLayout.CENTER);
        top.add(select, BorderLayout.SOUTH);

        passengerModel = readOnlyModel(P_COLUMNS);
        passengerTable = new JTable(passengerModel);
        passengerTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        passengerTable.setRowHeight(passengerTable.getFont().getSize() + 12);
        sorter = new TableRowSorter<>(passengerModel);
        passengerTable.setRowSorter(sorter);

        filter = new JTextField(16);
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        checkInPassenger = Ui.button("✔ Check-in επιβάτη", "CheckInPassenger");
        JPanel pTools = new JPanel(new FlowLayout(FlowLayout.LEFT));
        pTools.add(new JLabel("Αναζήτηση (όνομα / ταυτότητα / κράτηση):"));
        pTools.add(filter);
        pTools.add(checkInPassenger);
        JPanel pPanel = new JPanel(new BorderLayout());
        pPanel.setBorder(Ui.section("Επιβάτες (πληρωμένες κρατήσεις)"));
        pPanel.add(pTools, BorderLayout.NORTH);
        pPanel.add(new JScrollPane(passengerTable), BorderLayout.CENTER);

        vehicleModel = readOnlyModel(V_COLUMNS);
        vehicleTable = new JTable(vehicleModel);
        vehicleTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        vehicleTable.setRowHeight(vehicleTable.getFont().getSize() + 12);
        checkInVehicle = Ui.button("✔ Check-in οχήματος", "CheckInVehicle");
        JPanel vTools = new JPanel(new FlowLayout(FlowLayout.LEFT));
        vTools.add(checkInVehicle);
        vTools.add(new JLabel("(κλείνει 1 ώρα πριν την αναχώρηση)"));
        JPanel vPanel = new JPanel(new BorderLayout());
        vPanel.setBorder(Ui.section("Οχήματα"));
        vPanel.add(vTools, BorderLayout.NORTH);
        vPanel.add(new JScrollPane(vehicleTable), BorderLayout.CENTER);

        JPanel center = new JPanel(new GridLayout(2, 1, 0, 8));
        center.add(pPanel);
        center.add(vPanel);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    /** Δημιουργεί μη επεξεργάσιμο μοντέλο πίνακα ({@link DefaultTableModel}) με τις δοσμένες στήλες. */
    private static DefaultTableModel readOnlyModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /** Φιλτράρει τον πίνακα επιβατών βάσει ονοματεπώνυμου, ταυτότητας ή κωδικού κράτησης. */
    private void applyFilter() {
        String text = filter.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(text), 0, 1, 5));
    }

    /** Εμφανίζει τα στοιχεία του συνδεδεμένου υπαλλήλου και του λιμένα υπηρεσίας του. */
    public void setEmployee(PortEmployee e) {
        employeeLabel.setText("Υπάλληλος: " + e.getFullName() + " (" + e.getEmployeeNumber() + ") · Λιμάνι: "
                + e.getPort().getName());
    }

    /** Γεμίζει τη λίστα δρομολογίων, κρατώντας την τρέχουσα επιλογή αν υπάρχει ακόμη. */
    public void setSailings(List<Sailing> list) {
        Sailing current = getSelectedSailing();
        sailings.setModel(new DefaultComboBoxModel<>(list.toArray(new Sailing[0])));
        if (current != null && list.contains(current)) {
            sailings.setSelectedItem(current);
        }
    }

    /** @return το επιλεγμένο δρομολόγιο, ή {@code null} */
    public Sailing getSelectedSailing() {
        return (Sailing) sailings.getSelectedItem();
    }

    /** Ενημερώνει την ετικέτα κατάστασης και εκτιμώμενης αναχώρησης του δρομολογίου. */
    public void showSailingStatus(Sailing s) {
        sailingStatus.setText(s == null ? " " : "Κατάσταση: " + s.getStatus() + " · Αναχώρηση "
                + Ui.format(s.getEstimatedDeparture()));
    }

    /** Εμφανίζει τη λίστα επιβατών με πληρωμένη κράτηση στον πίνακα check-in. */
    public void showPassengers(List<Passenger> list) {
        passengers.clear();
        passengers.addAll(list);
        passengerModel.setRowCount(0);
        for (Passenger p : list) {
            passengerModel.addRow(new Object[] {
                p.getFullName(), p.getIdNumber() == null ? "-" : p.getIdNumber(), p.getCategory(),
                p.getSeatCategory(), p.getCabin() == null ? "-" : p.getCabin().getNumber(),
                p.getBooking().getCode(), p.isNeedsAssistance() ? "ΝΑΙ" : "", p.isBoarded() ? "✔" : ""
            });
        }
    }

    /** Εμφανίζει τη λίστα οχημάτων του επιλεγμένου δρομολογίου στον πίνακα check-in. */
    public void showVehicles(List<Vehicle> list) {
        vehicles.clear();
        vehicles.addAll(list);
        vehicleModel.setRowCount(0);
        for (Vehicle v : list) {
            vehicleModel.addRow(new Object[] {
                v.getType(), v.getLicensePlate(), v.getDriver().getFullName(), v.getBooking().getCode(),
                v.isBoarded() ? "✔" : ""
            });
        }
    }

    // Getters επιλεγμένου επιβάτη / οχήματος από τους πίνακες
    public Passenger getSelectedPassenger() {
        int row = passengerTable.getSelectedRow();
        return row < 0 ? null : passengers.get(passengerTable.convertRowIndexToModel(row));
    }

    public Vehicle getSelectedVehicle() {
        int row = vehicleTable.getSelectedRow();
        return row < 0 ? null : vehicles.get(row);
    }

    /** Συνδέει παρατηρητή στα κουμπιά check-in επιβάτη, check-in οχήματος και ανανέωσης. */
    public void addButtonObserver(ActionListener listener) {
        checkInPassenger.addActionListener(listener);
        checkInVehicle.addActionListener(listener);
        refresh.addActionListener(listener);
    }

    /** Συνδέει παρατηρητή στην αλλαγή επιλεγμένου δρομολογίου. */
    public void addComboObserver(ItemListener listener) {
        sailings.addItemListener(listener);
    }
}
