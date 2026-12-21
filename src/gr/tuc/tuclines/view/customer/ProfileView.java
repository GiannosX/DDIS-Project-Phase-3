package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.view.Ui;

/** «boundary» Προφίλ και μέθοδοι πληρωμής (FR-CUST-02). Storyboard: «TUC LINES – Προφίλ». */
public class ProfileView extends JPanel {

    private static final long serialVersionUID = 1L;

    JLabel fullName, email, mobile, channel;
    JList<PaymentMethod> methods;
    JButton addButton, removeButton;

    /** Δημιουργεί την οθόνη προφίλ πελάτη και διαχείρισης μεθόδων πληρωμής. */
    public ProfileView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        fullName = new JLabel();
        email = new JLabel();
        mobile = new JLabel();
        channel = new JLabel();
        JPanel info = Ui.form(new String[] {"Ονοματεπώνυμο:", "Email:", "Κινητό τηλέφωνο:", "Κανάλι ειδοποιήσεων:"},
                new JComponent[] {fullName, email, mobile, channel});
        info.setBorder(Ui.section("Στοιχεία λογαριασμού"));

        methods = new JList<>();
        addButton = Ui.button("+ Προσθήκη", "AddMethod");
        removeButton = Ui.button("Διαγραφή", "RemoveMethod");
        JPanel mButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        mButtons.add(addButton);
        mButtons.add(removeButton);
        JPanel pay = new JPanel(new BorderLayout());
        pay.setBorder(Ui.section("Μέθοδοι πληρωμής"));
        pay.add(new JScrollPane(methods), BorderLayout.CENTER);
        pay.add(mButtons, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(info, BorderLayout.NORTH);
        center.add(pay, BorderLayout.CENTER);

        add(Ui.title("ΠΡΟΦΙΛ"), BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    /** Εμφανίζει τα στοιχεία λογαριασμού και τις αποθηκευμένες μεθόδους πληρωμής του πελάτη. */
    public void showCustomer(Customer c) {
        fullName.setText(c.getFullName());
        email.setText(c.getEmail());
        mobile.setText(c.getMobile());
        channel.setText(c.getNotificationChannel().toString());
        methods.setListData(c.getPaymentMethods().toArray(new PaymentMethod[0]));
    }

    /** @return η επιλεγμένη μέθοδος πληρωμής από τη λίστα, ή {@code null} */
    public PaymentMethod getSelectedMethod() {
        return methods.getSelectedValue();
    }

    /** Συνδέει παρατηρητή στα κουμπιά προσθήκης και διαγραφής μεθόδου πληρωμής. */
    public void addButtonObserver(ActionListener listener) {
        addButton.addActionListener(listener);
        removeButton.addActionListener(listener);
    }
}
