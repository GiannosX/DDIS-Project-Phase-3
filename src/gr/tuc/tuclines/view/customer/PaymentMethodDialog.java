package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.model.finance.PaymentType;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Προσθήκη μεθόδου πληρωμής (FR-CUST-02). Storyboard: «Μέθοδοι πληρωμής [Προσθήκη]».
 * Modal: ο controller την ανοίγει, και μετά το {@code setVisible(true)} ρωτά {@link #isSaved()}.
 */
public class PaymentMethodDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    JRadioButton card, iris;
    JTextField number, holder, expiry;
    JPasswordField cvv;
    JButton cancelButton, saveButton;
    private boolean saved;

    /** Δημιουργεί modal παράθυρο διαλόγου για προσθήκη κάρτας ή λογαριασμού IRIS. */
    public PaymentMethodDialog(Frame owner) {
        super(owner, "TUC LINES – Μέθοδοι πληρωμής [Προσθήκη]", true);

        card = new JRadioButton("Κάρτα", true);
        iris = new JRadioButton("IRIS");
        ButtonGroup g = new ButtonGroup();
        g.add(card);
        g.add(iris);
        JPanel type = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        type.add(card);
        type.add(iris);

        number = new JTextField(19);
        holder = new JTextField(19);
        expiry = new JTextField(5);
        expiry.setToolTipText("ΜΜ/ΕΕ");
        cvv = new JPasswordField(4);

        cancelButton = new JButton("Ακύρωση");
        saveButton = new JButton("Αποθήκευση");
        cancelButton.addActionListener(e -> dispose());
        saveButton.addActionListener(e -> {
            saved = true;
            dispose();
        });
        iris.addItemListener(e -> {
            expiry.setEnabled(!iris.isSelected());
            cvv.setEnabled(!iris.isSelected());
        });

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(new EmptyBorder(10, 14, 10, 14));
        content.add(Ui.form(
                new String[] {"Επιλογή τύπου:", "Αριθμός κάρτας / IRIS:", "Όνομα κατόχου:", "Ημ/νία λήξης (ΜΜ/ΕΕ):", "CVV:"},
                new JComponent[] {type, number, holder, expiry, cvv}), BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancelButton);
        buttons.add(saveButton);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        pack();
        setLocationRelativeTo(owner);
    }

    // Getters επιλογών και στοιχείων μεθόδου πληρωμής
    public boolean isSaved() {
        return saved;
    }

    public PaymentType getPaymentType() {
        return iris.isSelected() ? PaymentType.IRIS : PaymentType.CARD;
    }

    public String getNumber() {
        return number.getText().trim();
    }

    public String getHolder() {
        return holder.getText().trim();
    }

    public String getExpiry() {
        return expiry.getText().trim();
    }

    /** Το CVV ελέγχεται αλλά δεν αποθηκεύεται ποτέ. */
    public String getCvv() {
        return new String(cvv.getPassword());
    }
}
