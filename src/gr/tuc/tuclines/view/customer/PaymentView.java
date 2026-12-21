package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.controller.gui.CostBreakdown;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Ανάλυση κόστους και πληρωμή (FR-BK-03, FR-PAY-01). Βήμα 4 από 5.
 * Storyboard: «ΟΘΟΝΗ ΣΥΝΟΨΗΣ – ΠΛΗΡΩΜΗ» με τον χρόνο δέσμευσης θέσεων πάνω δεξιά.
 */
public class PaymentView extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Τρόποι πληρωμής, όπως τους επιστρέφει το {@link #getPaymentMode()}. */
    public static final String SAVED = "SAVED", CARD = "CARD", IRIS = "IRIS";

    JLabel countdown;
    JTextArea summary;
    JTextField promoCode;
    JButton applyPromo;
    JLabel fares, discounts, fees, total;
    JRadioButton savedRadio, cardRadio, irisRadio;
    JComboBox<PaymentMethod> savedMethods;
    JTextField cardNumber, cardHolder, cardExpiry, irisDetails;
    JPasswordField cardCvv;
    JCheckBox saveMethod;
    JButton payButton, cancelButton;
    /** Η κατάσταση της πληρωμής: απόρριψη με τον λόγο της, ή αναμονή έγκρισης IRIS. */
    JLabel paymentStatus;

    private final Timer timer;
    private int secondsLeft;
    private final List<ActionListener> observers = new ArrayList<>();

    /** Δημιουργεί την οθόνη σύνοψης κόστους, επιλογής πληρωμής και αντίστροφης μέτρησης δέσμευσης. */
    public PaymentView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        countdown = new JLabel(" ");
        countdown.setFont(countdown.getFont().deriveFont(Font.BOLD));
        countdown.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createEtchedBorder(), new EmptyBorder(6, 10, 6, 10)));
        JPanel top = new JPanel(new BorderLayout());
        top.add(Ui.title("ΟΘΟΝΗ ΣΥΝΟΨΗΣ – ΠΛΗΡΩΜΗ"), BorderLayout.CENTER);
        top.add(countdown, BorderLayout.EAST);

        summary = new JTextArea(5, 40);
        summary.setEditable(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);
        summary.setBorder(Ui.section("Σύνοψη κράτησης"));

        promoCode = new JTextField(10);
        applyPromo = Ui.button("Εφαρμογή", "ApplyPromo");
        JPanel promo = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        promo.add(promoCode);
        promo.add(applyPromo);
        fares = new JLabel();
        discounts = new JLabel();
        fees = new JLabel();
        total = new JLabel();
        total.setFont(total.getFont().deriveFont(Font.BOLD, total.getFont().getSize2D() + 3f));
        JPanel cost = Ui.form(
                new String[] {"Κωδικός προσφοράς:", "Ναύλος:", "Εκπτώσεις:",
                    "Τέλος " + Ui.money(BusinessRules.TICKET_FEE) + " ανά εισιτήριο:", "Σύνολο (€):"},
                new JComponent[] {promo, fares, discounts, fees, total});
        cost.setBorder(Ui.section("Ανάλυση κόστους"));

        savedRadio = new JRadioButton("Αποθηκευμένη μέθοδος");
        cardRadio = new JRadioButton("Κάρτα");
        irisRadio = new JRadioButton("IRIS");
        ButtonGroup g = new ButtonGroup();
        g.add(savedRadio);
        g.add(cardRadio);
        g.add(irisRadio);
        savedMethods = new JComboBox<>();
        // Ίδια πεδία με το παράθυρο «Μέθοδοι πληρωμής [Προσθήκη]» (PaymentMethodDialog).
        cardNumber = new JTextField(19);
        cardHolder = new JTextField(19);
        cardExpiry = new JTextField(5);
        cardExpiry.setToolTipText("ΜΜ/ΕΕ");
        cardCvv = new JPasswordField(4);
        cardCvv.setToolTipText("Και για αποθηκευμένη κάρτα: το CVV δεν αποθηκεύεται");
        irisDetails = new JTextField(19);
        irisDetails.setToolTipText("Κινητό ή αριθμός λογαριασμού IRIS");
        saveMethod = new JCheckBox("Αποθήκευση της μεθόδου στο προφίλ μου");

        JPanel cardFields = Ui.form(
                new String[] {"Αριθμός κάρτας:", "Όνομα κατόχου:", "Ημ/νία λήξης (ΜΜ/ΕΕ):", "CVV:"},
                new JComponent[] {cardNumber, cardHolder, cardExpiry, cardCvv});
        cardFields.setBorder(new EmptyBorder(0, 24, 0, 0));
        JPanel irisFields = Ui.form(new String[] {"Κινητό / λογαριασμός IRIS:"}, new JComponent[] {irisDetails});
        irisFields.setBorder(new EmptyBorder(0, 24, 0, 0));

        JPanel methods = new JPanel();
        methods.setLayout(new javax.swing.BoxLayout(methods, javax.swing.BoxLayout.PAGE_AXIS));
        methods.add(row(savedRadio, savedMethods));
        methods.add(row(cardRadio));
        methods.add(cardFields);
        methods.add(row(irisRadio));
        methods.add(irisFields);
        methods.add(row(saveMethod));
        for (java.awt.Component c : methods.getComponents()) {
            ((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        }
        JPanel methodsWrap = new JPanel(new BorderLayout());
        methodsWrap.setBorder(Ui.section("Τρόπος πληρωμής"));
        methodsWrap.add(methods, BorderLayout.NORTH);

        // Ενεργά μόνο τα πεδία του τρόπου που επιλέχθηκε.
        java.awt.event.ItemListener modeChanged = e -> updateFields();
        savedRadio.addItemListener(modeChanged);
        cardRadio.addItemListener(modeChanged);
        irisRadio.addItemListener(modeChanged);
        savedMethods.addItemListener(modeChanged);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(summary, BorderLayout.NORTH);
        JPanel costAndPay = new JPanel(new java.awt.GridLayout(1, 2, 10, 0));
        costAndPay.add(cost);
        costAndPay.add(methodsWrap);
        center.add(costAndPay, BorderLayout.CENTER);

        cancelButton = Ui.button("Ακύρωση κράτησης", "CancelHold");
        payButton = Ui.button("ΠΛΗΡΩΜΗ ▶", "Pay");
        paymentStatus = new JLabel(" ");
        paymentStatus.setFont(paymentStatus.getFont().deriveFont(Font.BOLD));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancelButton);
        buttons.add(payButton);
        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.add(paymentStatus, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        timer = new Timer(1000, e -> tick());
    }

    /** Τοποθετεί στοιχεία σε μια οριζόντια γραμμή σταθερού ύψους. */
    private static JPanel row(JComponent... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        for (JComponent c : parts) {
            p.add(c);
        }
        p.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }

    /** Ενεργοποιεί μόνο τα πεδία που αντιστοιχούν στον επιλεγμένο τρόπο πληρωμής. */
    private void updateFields() {
        boolean card = cardRadio.isSelected();
        boolean iris = irisRadio.isSelected();
        savedMethods.setEnabled(savedRadio.isSelected());
        cardNumber.setEnabled(card);
        cardHolder.setEnabled(card);
        cardExpiry.setEnabled(card);
        // Το CVV δεν αποθηκεύεται: ζητείται και για αποθηκευμένη κάρτα.
        PaymentMethod saved = savedRadio.isSelected() ? getSelectedSavedMethod() : null;
        cardCvv.setEnabled(card || (saved != null && saved.getType() == PaymentType.CARD));
        irisDetails.setEnabled(iris);
        saveMethod.setEnabled(card || iris);
    }

    /** Ορίζει το κείμενο σύνοψης της κράτησης. */
    public void setSummary(String text) {
        summary.setText(text);
    }

    /** Εμφανίζει την ανάλυση κόστους (ναύλοι, εκπτώσεις, τέλη, σύνολο). */
    public void showCost(CostBreakdown c) {
        fares.setText(Ui.money(c.fares));
        discounts.setText(c.discounts > 0 ? "− " + Ui.money(c.discounts) : Ui.money(0));
        fees.setText(c.tickets + " × " + Ui.money(BusinessRules.TICKET_FEE) + " = " + Ui.money(c.fees));
        total.setText(Ui.money(c.total));
    }

    /** Φορτώνει τις αποθηκευμένες μεθόδους πληρωμής και προεπιλέγει την κατάλληλη επιλογή. */
    public void setSavedMethods(List<PaymentMethod> methods) {
        savedMethods.setModel(new DefaultComboBoxModel<>(methods.toArray(new PaymentMethod[0])));
        savedRadio.setEnabled(!methods.isEmpty());
        if (methods.isEmpty()) {
            cardRadio.setSelected(true);
        } else {
            savedRadio.setSelected(true);
        }
        updateFields();
    }

    // Getters τρόπου πληρωμής και στοιχείων φόρμας
    public String getPromoCode() {
        return promoCode.getText().trim();
    }

    public String getPaymentMode() {
        if (savedRadio.isSelected()) {
            return SAVED;
        }
        return irisRadio.isSelected() ? IRIS : CARD;
    }

    public PaymentMethod getSelectedSavedMethod() {
        return (PaymentMethod) savedMethods.getSelectedItem();
    }

    public String getCardNumber() {
        return cardNumber.getText().trim();
    }

    public String getCardHolder() {
        return cardHolder.getText().trim();
    }

    public String getCardExpiry() {
        return cardExpiry.getText().trim();
    }

    /** Το CVV ελέγχεται αλλά δεν αποθηκεύεται ποτέ. */
    public String getCardCvv() {
        return new String(cardCvv.getPassword());
    }

    public String getIrisDetails() {
        return irisDetails.getText().trim();
    }

    /** Να μπει η νέα κάρτα / IRIS στο προφίλ μετά την πληρωμή; (FR-CUST-02) */
    public boolean isSaveMethod() {
        return saveMethod.isEnabled() && saveMethod.isSelected();
    }

    /** Κατά την πληρωμή (SwingWorker) τα κουμπιά απενεργοποιούνται. */
    public void setPaying(boolean paying) {
        payButton.setEnabled(!paying);
        cancelButton.setEnabled(!paying);
        payButton.setText(paying ? "Πληρωμή..." : "ΠΛΗΡΩΜΗ ▶");
        cancelButton.setText("Ακύρωση κράτησης");
        applyPromo.setEnabled(!paying); // το ποσό δεν αλλάζει όσο στέλνεται η χρέωση
    }

    /**
     * IRIS: η πληρωμή περιμένει την έγκριση του πελάτη. Η πληρωμή δεν ξαναστέλνεται, αλλά ο πελάτης
     * μπορεί να την εγκαταλείψει (οδηγός §5.4).
     */
    public void setAwaitingApproval(String message) {
        payButton.setEnabled(false);
        payButton.setText("Αναμονή έγκρισης...");
        applyPromo.setEnabled(false);
        cancelButton.setEnabled(true);
        cancelButton.setText("Εγκατάλειψη πληρωμής");
        showPaymentStatus(message, false);
    }

    /** Μήνυμα κατάστασης της πληρωμής κάτω από τη φόρμα (κόκκινο για απόρριψη). Κενό: τίποτα. */
    public void showPaymentStatus(String message, boolean error) {
        if (message == null || message.isBlank()) {
            paymentStatus.setText(" ");
            return;
        }
        paymentStatus.setForeground(error ? Color.RED.darker() : getForeground());
        paymentStatus.setText("<html>" + message.replace("&", "&amp;").replace("<", "&lt;")
                .replace("\n", "<br>") + "</html>");
    }

    /** Καθαρίζει όλα τα πεδία κωδικού προσφοράς και στοιχείων πληρωμής. */
    public void reset() {
        promoCode.setText("");
        cardNumber.setText("");
        cardHolder.setText("");
        cardExpiry.setText("");
        cardCvv.setText("");
        irisDetails.setText("");
        saveMethod.setSelected(false);
        showPaymentStatus(null, false);
        setPaying(false);
    }

    // ---------------- Χρόνος δέσμευσης (FR-BK-05) ----------------

    /** Ξεκινά την αντίστροφη μέτρηση. Στο 0 οι παρατηρητές λαμβάνουν το "HoldExpired". */
    public void startCountdown(int seconds) {
        secondsLeft = seconds;
        showCountdown();
        timer.restart();
    }

    /** Σταματά το χρονόμετρο αντίστροφης μέτρησης δέσμευσης. */
    public void stopCountdown() {
        timer.stop();
    }

    /** Όσο εκκρεμεί μια πληρωμή IRIS η δέσμευση δεν λήγει: η μέτρηση σταματά εκεί που είναι. */
    public void pauseCountdown() {
        timer.stop();
        countdown.setText("Οι θέσεις μένουν δεσμευμένες όσο εκκρεμεί η πληρωμή");
        countdown.setForeground(getForeground());
    }

    /** Η μέτρηση συνεχίζει από εκεί που σταμάτησε (π.χ. μετά από απόρριψη της πληρωμής IRIS). */
    public void resumeCountdown() {
        showCountdown();
        if (secondsLeft > 0) {
            timer.restart();
        }
    }

    /** Μειώνει τον χρόνο δέσμευσης κατά 1 δευτερόλεπτο και ειδοποιεί στη λήξη. */
    private void tick() {
        secondsLeft--;
        showCountdown();
        if (secondsLeft <= 0) {
            timer.stop();
            ActionEvent e = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "HoldExpired");
            for (ActionListener l : observers) {
                l.actionPerformed(e);
            }
        }
    }

    /** Ενημερώνει την ένδειξη εναπομείναντος χρόνου (κόκκινη στο τελευταίο λεπτό). */
    private void showCountdown() {
        int s = Math.max(0, secondsLeft);
        countdown.setText(String.format("Χρόνος δέσμευσης θέσεων: %02d:%02d", s / 60, s % 60));
        countdown.setForeground(s <= 60 ? Color.RED.darker() : getForeground());
    }

    /** Συνδέει παρατηρητή στα κουμπιά προσφοράς, πληρωμής, ακύρωσης και στη λήξη δέσμευσης. */
    public void addButtonObserver(ActionListener listener) {
        applyPromo.addActionListener(listener);
        payButton.addActionListener(listener);
        cancelButton.addActionListener(listener);
        observers.add(listener);
    }
}
