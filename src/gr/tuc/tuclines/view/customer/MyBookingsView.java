package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Ticket;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Οι κρατήσεις μου (FR-CUST-03): κατάσταση κράτησης, εισιτήρια και τρέχουσα
 * κατάσταση δρομολογίου. Storyboard: «ΛΙΣΤΑ ΚΡΑΤΗΣΕΩΝ» και «ΛΕΠΤΟΜΕΡΕΙΕΣ ΕΠΙΛΕΓΜΕΝΗΣ ΚΡΑΤΗΣΗΣ».
 */
public class MyBookingsView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String[] COLUMNS =
        {"Κωδ.", "Δρομολόγιο", "Αναχώρηση", "Κράτηση", "Δρομολόγιο (κατάσταση)", "Σύνολο"};

    JTable table;
    DefaultTableModel tableModel;
    JTextArea details;
    JButton cancelButton, refreshButton;
    private final List<Booking> shown = new ArrayList<>();

    /** Δημιουργεί την οθόνη προβολής και ακύρωσης κρατήσεων του πελάτη. */
    public MyBookingsView() {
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
        table.setRowHeight(table.getFont().getSize() + 12);
        table.getSelectionModel().addListSelectionListener(e -> showDetails(getSelectedBooking()));

        details = new JTextArea(8, 40);
        details.setEditable(false);
        details.setBorder(Ui.section("ΛΕΠΤΟΜΕΡΕΙΕΣ ΕΠΙΛΕΓΜΕΝΗΣ ΚΡΑΤΗΣΗΣ"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), new JScrollPane(details));
        split.setResizeWeight(0.55);

        refreshButton = Ui.button("Ανανέωση", "MenuMyBookings");
        cancelButton = Ui.button("Ακύρωση κράτησης", "CancelBooking");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(refreshButton);
        bottom.add(cancelButton);

        add(Ui.title("ΛΙΣΤΑ ΚΡΑΤΗΣΕΩΝ"), BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    /** Εμφανίζει τη λίστα κρατήσεων του πελάτη στον πίνακα. */
    public void showBookings(List<Booking> bookings) {
        shown.clear();
        shown.addAll(bookings);
        tableModel.setRowCount(0);
        for (Booking b : bookings) {
            tableModel.addRow(new Object[] {
                b.getCode(),
                b.getSailing().getRoute().getDeparturePort().getName() + " – "
                    + b.getSailing().getRoute().getArrivalPort().getName(),
                Ui.format(b.getSailing().getEstimatedDeparture()),
                b.getStatus(),
                b.getSailing().getStatus() + (b.getSailing().delayMinutes() > 0
                    ? " (+" + b.getSailing().delayMinutes() + "')" : ""),
                Ui.money(b.getTotalAmount())
            });
        }
        details.setText(bookings.isEmpty() ? "Δεν έχετε κρατήσεις." : "");
    }

    /** @return η επιλεγμένη κράτηση, ή null */
    public Booking getSelectedBooking() {
        int row = table.getSelectedRow();
        return row < 0 || row >= shown.size() ? null : shown.get(row);
    }

    /** Προβάλλει αναλυτικά επιβάτες, οχήματα και e-tickets για την επιλεγμένη κράτηση. */
    private void showDetails(Booking b) {
        if (b == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Κράτηση ").append(b.getCode()).append(" – ").append(b.getStatus())
          .append(", πλοίο ").append(b.getSailing().getShip().getName()).append('\n');
        for (Passenger p : b.getPassengers()) {
            sb.append("• Επιβάτης: ").append(p.getFullName()).append(" (").append(p.getSeatCategory());
            if (p.getCabin() != null) {
                sb.append(", καμπίνα ").append(p.getCabin().getNumber());
            }
            sb.append(", ").append(p.getCategory()).append(")\n");
        }
        for (Vehicle v : b.getVehicles()) {
            sb.append("• Όχημα: ").append(v).append(", οδηγός ").append(v.getDriver().getFullName()).append('\n');
        }
        for (Ticket t : b.getTickets()) {
            sb.append("  e-ticket ").append(t.getNumber()).append(" [").append(t.getStatus()).append("] ")
              .append(Ui.money(t.finalPrice())).append('\n');
        }
        details.setText(sb.toString());
        details.setCaretPosition(0);
    }

    /** Κατά την ακύρωση (SwingWorker) το κουμπί απενεργοποιείται. */
    public void setCancelling(boolean cancelling) {
        cancelButton.setEnabled(!cancelling);
        cancelButton.setText(cancelling ? "Ακύρωση..." : "Ακύρωση κράτησης");
    }

    /** Συνδέει παρατηρητή στα κουμπιά ακύρωσης και ανανέωσης κρατήσεων. */
    public void addButtonObserver(ActionListener listener) {
        cancelButton.addActionListener(listener);
        refreshButton.addActionListener(listener);
    }
}
