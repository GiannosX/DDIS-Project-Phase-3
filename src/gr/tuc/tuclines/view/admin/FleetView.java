package gr.tuc.tuclines.view.admin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.util.List;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Στόλος: χωρητικότητα πλοίου (FR-ADM-05), ναύλοι (FR-ADM-06) και νέα δρομολόγια από
 * πρότυπο (FR-ADM-01). Οι δύο πρώτες αλλαγές αναιρούνται από την καρτέλα «Δρομολόγια».
 */
public class FleetView extends JPanel {

    private static final long serialVersionUID = 1L;

    JComboBox<Ship> ships;
    JSpinner deck, numbered, cars, motorcycles, trucks;
    JComboBox<Route> routes;
    JComboBox<FareCategory> category;
    JComboBox<Season> season;
    JTextField price;
    JComboBox<SailingTemplate> templates;
    JTextField newCode, departureTime, from, to;
    JButton saveCapacity, saveFare, createSailings;

    /** Δημιουργεί την οθόνη διαχείρισης στόλου, ναύλων και δημιουργίας δρομολογίων. */
    public FleetView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        // ---- Χωρητικότητα ----
        ships = new JComboBox<>();
        ships.addActionListener(e -> showCapacity());
        deck = spinner();
        numbered = spinner();
        cars = spinner();
        motorcycles = spinner();
        trucks = spinner();
        saveCapacity = Ui.button("Αλλαγή χωρητικότητας", "SaveCapacity");
        JPanel capacity = section("Χωρητικότητα πλοίου (FR-ADM-05)",
                new String[] {"Πλοίο:", "Κατάστρωμα:", "Αριθμημένες θέσεις:", "Αυτοκίνητα:", "Μοτοσυκλέτες:", "Φορτηγά:"},
                new JComponent[] {ships, deck, numbered, cars, motorcycles, trucks}, saveCapacity);

        // ---- Ναύλοι ----
        routes = new JComboBox<>();
        category = new JComboBox<>(FareCategory.values());
        season = new JComboBox<>(Season.values());
        price = new JTextField(8);
        routes.addActionListener(e -> showPrice());
        category.addActionListener(e -> showPrice());
        season.addActionListener(e -> showPrice());
        saveFare = Ui.button("Αλλαγή ναύλου", "SaveFare");
        JPanel fares = section("Ναύλοι (FR-ADM-06)",
                new String[] {"Γραμμή:", "Κατηγορία:", "Περίοδος:", "Τιμή (€):"},
                new JComponent[] {routes, category, season, price}, saveFare);

        // ---- Νέα δρομολόγια από πρότυπο ----
        templates = new JComboBox<>();
        templates.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                Object text = value;
                if (value instanceof SailingTemplate) {
                    SailingTemplate t = (SailingTemplate) value;
                    text = t.getCode() + " · " + t.getRoute().code() + " · " + t.getShip().getCode() + " · "
                            + t.getDepartureTime();
                }
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        newCode = new JTextField(10);
        newCode.setToolTipText("Κωδικός που δεν υπάρχει ήδη, π.χ. T901");
        departureTime = new JTextField(10);
        from = new JTextField(10);
        to = new JTextField(10);
        createSailings = Ui.button("Δημιουργία δρομολογίων", "CreateSailings");
        JPanel creation = section("Νέα δρομολόγια από πρότυπο (FR-ADM-01)",
                new String[] {"Πρότυπο:", "Νέος κωδικός:", "Ώρα (ωω:λλ):", "Από (ηη/μμ/εεεε):", "Έως (ηη/μμ/εεεε):"},
                new JComponent[] {templates, newCode, departureTime, from, to}, createSailings);

        JPanel center = new JPanel(new GridLayout(1, 3, 8, 8));
        center.add(capacity);
        center.add(fares);
        center.add(creation);
        add(Ui.title("ΣΤΟΛΟΣ ΚΑΙ ΝΑΥΛΟΙ"), BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    /** Δημιουργεί αριθμητικό πεδίο ({@link JSpinner}) για τιμές χωρητικότητας. */
    private static JSpinner spinner() {
        return new JSpinner(new SpinnerNumberModel(0, 0, 5000, 1));
    }

    /** Κατασκευάζει ενότητα φόρμας με περίγραμμα τίτλου και κουμπί ενέργειας στο κάτω μέρος. */
    private static JPanel section(String title, String[] labels, JComponent[] fields, JButton button) {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(button);
        JPanel p = new JPanel(new BorderLayout());
        p.add(Ui.form(labels, fields), BorderLayout.CENTER);
        p.add(buttons, BorderLayout.SOUTH);
        p.setBorder(Ui.section(title));
        return p;
    }

    /** Γεμίζει τις λίστες. Ό,τι ήταν επιλεγμένο μένει επιλεγμένο. */
    public void showFleet(List<Ship> shipList, List<Route> routeList, List<SailingTemplate> templateList) {
        fill(ships, shipList.toArray(new Ship[0]));
        fill(routes, routeList.toArray(new Route[0]));
        fill(templates, templateList.toArray(new SailingTemplate[0]));
        showCapacity();
        showPrice();
    }

    /** Ενημερώνει το {@link JComboBox} διατηρώντας την προηγούμενη επιλογή αν υπάρχει. */
    private static <T> void fill(JComboBox<T> combo, T[] items) {
        Object selected = combo.getSelectedItem();
        combo.setModel(new DefaultComboBoxModel<>(items));
        if (selected != null) {
            combo.setSelectedItem(selected);
        }
    }

    /** Η τωρινή χωρητικότητα του επιλεγμένου πλοίου. */
    private void showCapacity() {
        Ship s = getSelectedShip();
        if (s != null) {
            deck.setValue(s.getDeckSeats());
            numbered.setValue(s.getNumberedSeats());
            cars.setValue(s.getCarSpaces());
            motorcycles.setValue(s.getMotorcycleSpaces());
            trucks.setValue(s.getTruckSpaces());
        }
    }

    /** Ο τωρινός ναύλος της επιλογής (κενό αν η γραμμή δεν έχει). */
    private void showPrice() {
        price.setText("");
        Route route = getSelectedRoute();
        if (route != null) {
            for (Fare f : route.getFares()) {
                if (f.appliesTo(getCategory(), getSeason())) {
                    price.setText(String.valueOf(f.getPrice()));
                }
            }
        }
    }

    // Getters επιλεγμένων στοιχείων και πεδίων φόρμας
    public Ship getSelectedShip() {
        return (Ship) ships.getSelectedItem();
    }

    public int getDeckSeats() {
        return (Integer) deck.getValue();
    }

    public int getNumberedSeats() {
        return (Integer) numbered.getValue();
    }

    public int getCarSpaces() {
        return (Integer) cars.getValue();
    }

    public int getMotorcycleSpaces() {
        return (Integer) motorcycles.getValue();
    }

    public int getTruckSpaces() {
        return (Integer) trucks.getValue();
    }

    public Route getSelectedRoute() {
        return (Route) routes.getSelectedItem();
    }

    public FareCategory getCategory() {
        return (FareCategory) category.getSelectedItem();
    }

    public Season getSeason() {
        return (Season) season.getSelectedItem();
    }

    public String getPrice() {
        return price.getText();
    }

    public SailingTemplate getSelectedTemplate() {
        return (SailingTemplate) templates.getSelectedItem();
    }

    public String getNewCode() {
        return newCode.getText();
    }

    public String getDepartureTime() {
        return departureTime.getText();
    }

    public String getFrom() {
        return from.getText();
    }

    public String getTo() {
        return to.getText();
    }

    /** Συνδέει παρατηρητή στα κουμπιά αποθήκευσης χωρητικότητας, ναύλου και δημιουργίας δρομολογίων. */
    public void addButtonObserver(ActionListener listener) {
        saveCapacity.addActionListener(listener);
        saveFare.addActionListener(listener);
        createSailings.addActionListener(listener);
    }
}
