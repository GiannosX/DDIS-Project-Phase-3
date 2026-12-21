package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.view.Ui;

/** «boundary» Εγγραφή (FR-CUST-01). Storyboard: «Δημιουργία Λογαριασμού». */
public class RegisterView extends JPanel {

    private static final long serialVersionUID = 1L;

    JTextField name, surname, email, mobile;
    JPasswordField password;
    JRadioButton sms, mail, inApp;
    JButton registerButton, backButton;

    /** Δημιουργεί τη φόρμα εγγραφής νέου πελάτη. */
    public RegisterView() {
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(20, 120, 20, 120));

        name = new JTextField(20);
        surname = new JTextField(20);
        email = new JTextField(20);
        password = new JPasswordField(20);
        mobile = new JTextField(20);

        sms = new JRadioButton("SMS");
        mail = new JRadioButton("Email");
        inApp = new JRadioButton("In-app", true);
        ButtonGroup group = new ButtonGroup();
        group.add(sms);
        group.add(mail);
        group.add(inApp);
        JPanel channels = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        channels.add(sms);
        channels.add(mail);
        channels.add(inApp);

        registerButton = Ui.button("ΕΓΓΡΑΦΗ", "Register");
        backButton = Ui.button("Πίσω", "BackToLogin");

        add(Ui.title("Δημιουργία Λογαριασμού"), BorderLayout.NORTH);
        add(Ui.form(
                new String[] {"Όνομα:", "Επώνυμο:", "Email:", "Κωδικός (≥ 8 χαρ.):", "Κινητό τηλέφωνο:",
                    "Προτιμώμενο κανάλι ειδοποιήσεων:"},
                new JComponent[] {name, surname, email, password, mobile, channels}),
                BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 12));
        buttons.add(backButton);
        buttons.add(registerButton);
        add(buttons, BorderLayout.SOUTH);
    }

    // Getters στοιχείων εγγραφής
    public String getFullName() {
        return (name.getText().trim() + " " + surname.getText().trim()).trim();
    }

    public String getEmail() {
        return email.getText().trim();
    }

    public String getPassword() {
        return new String(password.getPassword());
    }

    public String getMobile() {
        return mobile.getText().trim();
    }

    public NotificationChannel getChannel() {
        if (sms.isSelected()) {
            return NotificationChannel.SMS;
        }
        return mail.isSelected() ? NotificationChannel.EMAIL : NotificationChannel.IN_APP;
    }

    /** Καθαρίζει όλα τα πεδία της φόρμας εγγραφής και επαναφέρει το προεπιλεγμένο κανάλι. */
    public void clear() {
        name.setText("");
        surname.setText("");
        email.setText("");
        password.setText("");
        mobile.setText("");
        inApp.setSelected(true);
    }

    /** Συνδέει παρατηρητή στα κουμπιά εγγραφής και επιστροφής. */
    public void addButtonObserver(ActionListener listener) {
        registerButton.addActionListener(listener);
        backButton.addActionListener(listener);
    }
}
