package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerDateModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Αναζήτηση δρομολογίων (FR-BK-01). Storyboard: «ΑΝΑΖΗΤΗΣΗ ΔΡΟΜΟΛΟΓΙΟΥ» και ο
 * πίνακας αποτελεσμάτων με το κουμπί «Επιλογή» στην ίδια οθόνη (βήματα 1–2 από 5, NFR-01).
 */
public class SearchView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String[] COLUMNS =
        {"Αναχώρηση", "Άφιξη", "Πλοίο", "Διάρκεια", "Ελεύθερες θέσεις", "Τιμή από", "Κατάσταση"};

    JComboBox<Port> fromPort, toPort;
    JSpinner date;
    JButton searchButton, selectButton;
    JLabel status;
    JTable results;
    DefaultTableModel tableModel;
    private final List<Sailing> shown = new ArrayList<>();

    /** Δημιουργεί την οθόνη αναζήτησης δρομολογίων και επιλογής αποτελέσματος. */
    public SearchView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        fromPort = new JComboBox<>();
        toPort = new JComboBox<>();
        date = new JSpinner(new SpinnerDateModel());
        date.setEditor(new JSpinner.DateEditor(date, "dd/MM/yyyy"));
        searchButton = Ui.button("ΑΝΑΖΗΤΗΣΗ", "Search");
        selectButton = Ui.button("Επιλογή δρομολογίου ▶", "SelectSailing");
        status = new JLabel(" ");

        // Όπως στο storyboard: τα τρία πεδία το ένα κάτω από το άλλο και το κουμπί από κάτω.
        JPanel form = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        JPanel fields = Ui.form(new String[] {"Λιμάνι αναχώρησης:", "Λιμάνι άφιξης:", "Ημερομηνία:", ""},
                new javax.swing.JComponent[] {fromPort, toPort, date, searchButton});
        form.add(fields);

        JPanel top = new JPanel(new BorderLayout());
        top.add(Ui.title("ΑΝΑΖΗΤΗΣΗ ΔΡΟΜΟΛΟΓΙΟΥ"), BorderLayout.NORTH);
        top.add(form, BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);

        tableModel = new DefaultTableModel(COLUMNS, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        results = new JTable(tableModel);
        results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        results.setRowHeight(results.getFont().getSize() + 12);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(selectButton);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(results), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    /** Γεμίζει τις λίστες λιμένων αναχώρησης και άφιξης. */
    public void setPorts(List<Port> ports) {
        fromPort.removeAllItems();
        toPort.removeAllItems();
        for (Port p : ports) {
            fromPort.addItem(p);
            toPort.addItem(p);
        }
        if (ports.size() > 1) {
            toPort.setSelectedIndex(1);
        }
    }

    // Getters / setters κριτηρίων αναζήτησης
    public Port getFromPort() {
        return (Port) fromPort.getSelectedItem();
    }

    public Port getToPort() {
        return (Port) toPort.getSelectedItem();
    }

    public LocalDate getDate() {
        Date d = (Date) date.getValue();
        return d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public void setDate(LocalDate d) {
        date.setValue(Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant()));
    }

    /** Κατά την αναζήτηση (SwingWorker) το κουμπί απενεργοποιείται. */
    public void setSearching(boolean searching) {
        searchButton.setEnabled(!searching);
        status.setText(searching ? "Αναζήτηση..." : " ");
    }

    /** Εμφανίζει τα διαθέσιμα δρομολόγια στον πίνακα αποτελεσμάτων. */
    public void showSailings(List<Sailing> sailings) {
        shown.clear();
        shown.addAll(sailings);
        tableModel.setRowCount(0);
        for (Sailing s : sailings) {
            int hours = s.getRoute().getDurationMinutes() / 60;
            int minutes = s.getRoute().getDurationMinutes() % 60;
            tableModel.addRow(new Object[] {
                Ui.format(s.getEstimatedDeparture()),
                Ui.format(s.getEstimatedArrival()),
                s.getShip().getName(),
                hours + "ω " + (minutes > 0 ? minutes + "'" : ""),
                "Κατ. " + s.availableSeats(SeatCategory.DECK) + " / Αριθ. " + s.availableSeats(SeatCategory.SEAT),
                priceFrom(s),
                s.getStatus()
            });
        }
        status.setText(sailings.isEmpty() ? "Δεν βρέθηκαν δρομολόγια με ανοιχτές πωλήσεις." : sailings.size() + (sailings.size() == 1 ? " δρομολόγιο" : " δρομολόγια"));
        if (!sailings.isEmpty()) {
            results.setRowSelectionInterval(0, 0);
        }
    }

    /** Ο φθηνότερος ναύλος επιβάτη. Δεν έχουν όλες οι γραμμές κατάστρωμα (π.χ. Ηράκλειο – Σαντορίνη). */
    private static String priceFrom(Sailing s) {
        Season season = Season.of(s.getScheduledDeparture().toLocalDate());
        double min = Double.MAX_VALUE;
        for (Fare f : s.getRoute().getFares()) {
            for (SeatCategory c : SeatCategory.values()) {
                if (f.appliesTo(FareCategory.of(c), season)) {
                    min = Math.min(min, f.getPrice());
                }
            }
        }
        return min == Double.MAX_VALUE ? "-" : Ui.money(min);
    }

    /** @return το επιλεγμένο δρομολόγιο, ή null */
    public Sailing getSelectedSailing() {
        int row = results.getSelectedRow();
        return row < 0 ? null : shown.get(row);
    }

    /** Συνδέει παρατηρητή στα κουμπιά αναζήτησης και επιλογής δρομολογίου. */
    public void addButtonObserver(ActionListener listener) {
        searchButton.addActionListener(listener);
        selectButton.addActionListener(listener);
    }
}
