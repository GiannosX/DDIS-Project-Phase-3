package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.awt.event.ItemListener;
import java.util.List;

import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.controller.gui.PassengerData;
import gr.tuc.tuclines.controller.gui.VehicleData;
import gr.tuc.tuclines.model.booking.PassengerCategory;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Στοιχεία επιβατών, οχήματος, καμπίνας (FR-BK-02, 04, 06, 07, 08). Βήμα 3 από 5.
 * Storyboard: «ΤΜΗΜΑ ΕΠΙΛΟΓΗΣ ΘΕΣΕΩΝ», «ΤΜΗΜΑ ΣΤΟΙΧΕΙΩΝ ΕΠΙΒΑΤΗ», «ΠΡΟΣΘΗΚΗ ΟΧΗΜΑΤΟΣ»,
 * «ΑΝΑΓΚΗ ΒΟΗΘΕΙΑΣ ΕΠΙΒΙΒΑΣΗΣ / ΑμΕΑ», «ΠΡΟΣΘΗΚΗ ΣΤΟ ΚΑΛΑΘΙ (ΔΕΣΜΕΥΣΗ 15')».
 */
public class BookingView extends JPanel {

    private static final long serialVersionUID = 1L;

    JLabel sailingLabel, countLabel;
    JComboBox<SeatCategory> seatCategory;
    JComboBox<Cabin> cabin;
    JTextField fullName, idNumber, discountDoc;
    JComboBox<PassengerCategory> passengerCategory;
    JCheckBox assistance;
    JButton addPassenger, removePassenger;
    JList<PassengerData> passengerList;

    JComboBox<VehicleType> vehicleType;
    JTextField plate;
    JComboBox<String> driver;
    JButton addVehicle, removeVehicle;
    JList<VehicleData> vehicleList;

    JButton backButton, holdButton;

    /** Δημιουργεί την οθόνη εισαγωγής στοιχείων επιβατών, καμπίνας και οχήματος. */
    public BookingView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        sailingLabel = new JLabel(" ");
        JPanel top = new JPanel(new BorderLayout());
        top.add(Ui.title("ΣΤΟΙΧΕΙΑ ΚΡΑΤΗΣΗΣ"), BorderLayout.NORTH);
        top.add(sailingLabel, BorderLayout.CENTER);

        // ---- Τμήμα επιλογής θέσεων + στοιχεία επιβάτη ----
        seatCategory = new JComboBox<>(SeatCategory.values());
        cabin = new JComboBox<>();
        cabin.setRenderer(new javax.swing.DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                   boolean selected, boolean focus) {
                Object text = value;
                if (value instanceof Cabin) {
                    text = "Καμπίνα " + ((Cabin) value).getNumber() + " (" + ((Cabin) value).getBeds() + " κλίνες)";
                }
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        cabin.setEnabled(false);
        fullName = new JTextField(18);
        idNumber = new JTextField(18);
        passengerCategory = new JComboBox<>(PassengerCategory.defaults().toArray(new PassengerCategory[0]));
        discountDoc = new JTextField(18);
        assistance = new JCheckBox("Ανάγκη βοήθειας επιβίβασης / ΑμΕΑ");
        addPassenger = Ui.button("Προσθήκη επιβάτη", "AddPassenger");
        removePassenger = Ui.button("Αφαίρεση", "RemovePassenger");

        JPanel seats = Ui.form(new String[] {"Κατηγορία θέσης:", "Καμπίνα (ολόκληρη μονάδα):"},
                new JComponent[] {seatCategory, cabin});
        seats.setBorder(Ui.section("ΤΜΗΜΑ ΕΠΙΛΟΓΗΣ ΘΕΣΕΩΝ"));

        JPanel person = Ui.form(
                new String[] {"Ονοματεπώνυμο:", "Αρ. Ταυτότητας / Διαβατηρίου:", "Κατηγορία έκπτωσης:",
                    "Αρ. δικαιολογητικού:", ""},
                new JComponent[] {fullName, idNumber, passengerCategory, discountDoc, assistance});
        person.setBorder(Ui.section("ΤΜΗΜΑ ΣΤΟΙΧΕΙΩΝ ΕΠΙΒΑΤΗ"));

        passengerList = new JList<>();
        countLabel = new JLabel();
        JScrollPane pScroll = new JScrollPane(passengerList);
        pScroll.setPreferredSize(new Dimension(300, 110));
        JPanel pButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        pButtons.add(addPassenger);
        pButtons.add(removePassenger);
        pButtons.add(countLabel);
        JPanel pList = new JPanel(new BorderLayout());
        pList.add(pButtons, BorderLayout.NORTH);
        pList.add(pScroll, BorderLayout.CENTER);

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.PAGE_AXIS));
        left.add(seats);
        left.add(person);
        left.add(pList);

        // ---- Προσθήκη οχήματος ----
        vehicleType = new JComboBox<>(VehicleType.values());
        plate = new JTextField(12);
        driver = new JComboBox<>();
        addVehicle = Ui.button("Προσθήκη οχήματος", "AddVehicle");
        removeVehicle = Ui.button("Αφαίρεση", "RemoveVehicle");
        vehicleList = new JList<>();

        JPanel vehicleForm = Ui.form(new String[] {"Τύπος οχήματος:", "Αρ. πινακίδας:", "Οδηγός οχήματος:"},
                new JComponent[] {vehicleType, plate, driver});
        JPanel vButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        vButtons.add(addVehicle);
        vButtons.add(removeVehicle);
        JScrollPane vScroll = new JScrollPane(vehicleList);
        vScroll.setPreferredSize(new Dimension(300, 90));
        JPanel right = new JPanel(new BorderLayout());
        right.setBorder(Ui.section("ΠΡΟΣΘΗΚΗ ΟΧΗΜΑΤΟΣ (προαιρετικό)"));
        right.add(vehicleForm, BorderLayout.NORTH);
        right.add(vButtons, BorderLayout.CENTER);
        right.add(vScroll, BorderLayout.SOUTH);
        JPanel rightWrap = new JPanel(new BorderLayout());
        rightWrap.add(right, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 10, 0));
        center.add(left);
        center.add(rightWrap);

        backButton = Ui.button("◀ Πίσω", "BackToSearch");
        holdButton = Ui.button("ΠΡΟΣΘΗΚΗ ΣΤΟ ΚΑΛΑΘΙ (ΔΕΣΜΕΥΣΗ "
                + OperatingPolicy.getInstance().getHoldDuration() + "') ▶", "Hold");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(backButton);
        bottom.add(holdButton);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(center), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        updateCount(0);
    }

    /** Εμφανίζει τα στοιχεία του επιλεγμένου δρομολογίου και ενημερώνει τον χρόνο δέσμευσης στο κουμπί. */
    public void setSailing(Sailing s) {
        sailingLabel.setText("Δρομολόγιο " + s.getId() + ": " + s.getRoute().getDeparturePort().getName() + " → "
                + s.getRoute().getArrivalPort().getName() + ", " + Ui.format(s.getEstimatedDeparture())
                + ", πλοίο " + s.getShip().getName());
        holdButton.setText("ΠΡΟΣΘΗΚΗ ΣΤΟ ΚΑΛΑΘΙ (ΔΕΣΜΕΥΣΗ " + OperatingPolicy.getInstance().getHoldDuration() + "') ▶");
    }

    /** Ελεύθερες καμπίνες. Κενή λίστα = η κατηγορία δεν είναι καμπίνα. */
    public void setCabins(List<Cabin> cabins) {
        cabin.setModel(new DefaultComboBoxModel<>(cabins.toArray(new Cabin[0])));
        cabin.setEnabled(getSeatCategory().isCabin());
    }

    // Getters στοιχείων επιβάτη και επιλογής θέσης/καμπίνας
    public SeatCategory getSeatCategory() {
        return (SeatCategory) seatCategory.getSelectedItem();
    }

    public Cabin getSelectedCabin() {
        return cabin.isEnabled() ? (Cabin) cabin.getSelectedItem() : null;
    }

    public String getFullName() {
        return fullName.getText().trim();
    }

    public String getIdNumber() {
        return idNumber.getText().trim();
    }

    public PassengerCategory getPassengerCategory() {
        return (PassengerCategory) passengerCategory.getSelectedItem();
    }

    public String getDiscountDoc() {
        String s = discountDoc.getText().trim();
        return s.isEmpty() ? null : s;
    }

    public boolean needsAssistance() {
        return assistance.isSelected();
    }

    /** Καθαρίζει τη φόρμα επιβάτη και επαναφέρει την εστίαση στο ονοματεπώνυμο. */
    public void clearPassengerForm() {
        fullName.setText("");
        idNumber.setText("");
        discountDoc.setText("");
        passengerCategory.setSelectedIndex(0);
        assistance.setSelected(false);
        fullName.requestFocusInWindow();
    }

    /** Εμφανίζει τους επιβάτες της κράτησης, ενημερώνοντας και τη λίστα υποψήφιων οδηγών. */
    public void showPassengers(List<PassengerData> passengers) {
        passengerList.setListData(passengers.toArray(new PassengerData[0]));
        String[] names = new String[passengers.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = passengers.get(i).fullName;
        }
        driver.setModel(new DefaultComboBoxModel<>(names));
        updateCount(passengers.size());
    }

    /** @return ο δείκτης του επιλεγμένου επιβάτη στη λίστα, ή -1 */
    public int getSelectedPassengerIndex() {
        return passengerList.getSelectedIndex();
    }

    // Getters στοιχείων οχήματος
    public VehicleType getVehicleType() {
        return (VehicleType) vehicleType.getSelectedItem();
    }

    public String getPlate() {
        return plate.getText().trim().toUpperCase();
    }

    /** Θέση του οδηγού στη λίστα επιβατών, ή -1. */
    public int getDriverIndex() {
        return driver.getSelectedIndex();
    }

    public String getDriverName() {
        return (String) driver.getSelectedItem();
    }

    /** Καθαρίζει το πεδίο πινακίδας οχήματος. */
    public void clearVehicleForm() {
        plate.setText("");
    }

    /** Εμφανίζει τα οχήματα της κράτησης στη λίστα. */
    public void showVehicles(List<VehicleData> vehicles) {
        vehicleList.setListData(vehicles.toArray(new VehicleData[0]));
    }

    /** @return ο δείκτης του επιλεγμένου οχήματος στη λίστα, ή -1 */
    public int getSelectedVehicleIndex() {
        return vehicleList.getSelectedIndex();
    }

    /** Επαναφέρει τις φόρμες επιβάτη, οχήματος και κατηγορίας θέσης. */
    public void reset() {
        clearPassengerForm();
        clearVehicleForm();
        seatCategory.setSelectedIndex(0);
    }

    /** Ενημερώνει την ένδειξη πλήθους επιβατών σε σχέση με το ανώτατο όριο. */
    private void updateCount(int n) {
        countLabel.setText("Επιβάτες: " + n + " / " + BusinessRules.MAX_PASSENGERS_PER_BOOKING);
    }

    /** Συνδέει παρατηρητή στα κουμπιά προσθήκης/αφαίρεσης, επιστροφής και δέσμευσης. */
    public void addButtonObserver(ActionListener listener) {
        addPassenger.addActionListener(listener);
        removePassenger.addActionListener(listener);
        addVehicle.addActionListener(listener);
        removeVehicle.addActionListener(listener);
        backButton.addActionListener(listener);
        holdButton.addActionListener(listener);
    }

    /** Αλλαγή κατηγορίας θέσης → ο controller φορτώνει τις ελεύθερες καμπίνες. */
    public void addComboObserver(ItemListener listener) {
        seatCategory.addItemListener(listener);
    }
}
