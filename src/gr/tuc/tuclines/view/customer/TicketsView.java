package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.Ticket;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Τα e-tickets μετά την πληρωμή (FR-BK-09). Βήμα 5 από 5.
 * Storyboard: «(!) Η κράτηση ολοκληρώθηκε», κάρτες «e-Ticket Επιβάτη» και «e-Ticket Οχήματος».
 */
public class TicketsView extends JPanel {

    private static final long serialVersionUID = 1L;

    JLabel header;
    JPanel cards;
    JButton myBookingsButton, newSearchButton;

    /** Δημιουργεί την οθόνη προβολής των εκδοθέντων e-tickets μετά την ολοκλήρωση της κράτησης. */
    public TicketsView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        header = Ui.title("(!) Η κράτηση ολοκληρώθηκε!");
        cards = new JPanel(new java.awt.GridLayout(0, 3, 12, 12));
        myBookingsButton = Ui.button("Οι κρατήσεις μου", "MenuMyBookings");
        newSearchButton = Ui.button("Νέα αναζήτηση", "MenuHome");

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(newSearchButton);
        bottom.add(myBookingsButton);

        add(header, BorderLayout.NORTH);
        JPanel cardsTop = new JPanel(new BorderLayout());
        cardsTop.add(cards, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(cardsTop);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    /** Εμφανίζει τον κωδικό κράτησης και δημιουργεί μια κάρτα για κάθε e-ticket. */
    public void showTickets(Booking booking) {
        header.setText("(!) Η κράτηση " + booking.getCode() + " ολοκληρώθηκε! Τα e-tickets στάλθηκαν.");
        cards.removeAll();
        for (Ticket t : booking.getTickets()) {
            cards.add(card(t, booking));
        }
        cards.revalidate();
        cards.repaint();
    }

    /** Κατασκευάζει την κάρτα ενός e-ticket (επιβάτη ή οχήματος) με ενδεικτικό QR. */
    private static JPanel card(Ticket t, Booking b) {
        String[] labels;
        String[] values;
        String title;
        if (t.getPassenger() != null) {
            Passenger p = t.getPassenger();
            title = "e-Ticket Επιβάτη";
            labels = new String[] {"Όνομα:", "Θέση:", "Καμπίνα:", "Κατηγορία:"};
            values = new String[] {p.getFullName(), p.getSeatCategory().toString(),
                p.getCabin() == null ? "-" : p.getCabin().getNumber(), p.getCategory().toString()};
        } else {
            Vehicle v = t.getVehicle();
            title = "e-Ticket Οχήματος";
            labels = new String[] {"Πινακίδα:", "Τύπος:", "Οδηγός:", ""};
            values = new String[] {v.getLicensePlate(), v.getType().toString(), v.getDriver().getFullName(), ""};
        }
        JComponent[] fields = new JComponent[labels.length + 3];
        String[] allLabels = new String[labels.length + 3];
        allLabels[0] = "Αρ.:";
        fields[0] = new JLabel(t.getNumber());
        allLabels[1] = "Δρομολόγιο:";
        fields[1] = new JLabel(b.getSailing().getRoute().code() + " " + Ui.format(b.getSailing().getEstimatedDeparture()));
        for (int i = 0; i < labels.length; i++) {
            allLabels[i + 2] = labels[i];
            fields[i + 2] = new JLabel(values[i]);
        }
        allLabels[labels.length + 2] = "Τιμή:";
        fields[labels.length + 2] = new JLabel(Ui.money(t.finalPrice()));

        JPanel card = new JPanel(new BorderLayout(6, 6));
        card.setBorder(BorderFactory.createCompoundBorder(Ui.section(title), new EmptyBorder(4, 4, 4, 4)));
        JPanel qr = new JPanel(new FlowLayout(FlowLayout.LEFT));
        qr.add(new JLabel("QR:"));
        qr.add(new QrCode(t.getNumber()));
        card.add(qr, BorderLayout.NORTH);
        card.add(Ui.form(allLabels, fields), BorderLayout.CENTER);
        return card;
    }

    /** Συνδέει παρατηρητή στα κουμπιά πλοήγησης προς τις κρατήσεις ή νέα αναζήτηση. */
    public void addButtonObserver(ActionListener listener) {
        myBookingsButton.addActionListener(listener);
        newSearchButton.addActionListener(listener);
    }

    /** Ενδεικτικό «QR»: σταθερό μοτίβο από τον αριθμό του εισιτηρίου (όχι πραγματικό QR). */
    private static class QrCode extends JComponent {

        private static final long serialVersionUID = 1L;
        private static final int CELLS = 21;
        private static final int CELL = 4;
        private final long seed;

        QrCode(String text) {
            seed = text.hashCode() * 2654435761L;
            setPreferredSize(new Dimension(CELLS * CELL + 8, CELLS * CELL + 8));
        }

        /** Σχεδιάζει το ενδεικτικό τετραγωνικό μοτίβο QR στον καμβά. */
        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(Color.BLACK);
            long x = seed;
            for (int r = 0; r < CELLS; r++) {
                for (int c = 0; c < CELLS; c++) {
                    x ^= x << 13;
                    x ^= x >>> 7;
                    x ^= x << 17;
                    boolean finder = (r < 7 && c < 7) || (r < 7 && c >= CELLS - 7) || (r >= CELLS - 7 && c < 7);
                    boolean on = finder ? finderCell(r % (CELLS - 7), c % (CELLS - 7)) : (x & 1) == 1;
                    if (on) {
                        g.fillRect(4 + c * CELL, 4 + r * CELL, CELL, CELL);
                    }
                }
            }
        }

        /** Υπολογίζει αν ένα κελί ανήκει στα γωνιαία τετράγωνα ευθυγράμμισης (finder patterns). */
        private static boolean finderCell(int r, int c) {
            r = Math.min(r, 6);
            c = Math.min(c, 6);
            boolean ring = r == 0 || r == 6 || c == 0 || c == 6;
            boolean core = r >= 2 && r <= 4 && c >= 2 && c <= 4;
            return ring || core;
        }
    }
}
