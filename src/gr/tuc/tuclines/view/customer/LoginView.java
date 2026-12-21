package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Σύνδεση (storyboard: «ΣΥΝΔΕΣΗ ΠΕΛΑΤΗ»). Η ίδια οθόνη χρησιμεύει και για
 * υπάλληλο / διαχειριστή: ο controller αλλάζει τον τίτλο και κρύβει την εγγραφή.
 */
public class LoginView extends JPanel {

    private static final long serialVersionUID = 1L;

    JLabel titleLabel;
    JTextField email;
    JPasswordField password;
    JButton loginButton, registerButton, backButton;

    /** Δημιουργεί την οθόνη σύνδεσης χρήστη με email και password. */
    public LoginView() {
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(30, 120, 30, 120));

        titleLabel = Ui.title("ΣΥΝΔΕΣΗ ΠΕΛΑΤΗ");
        email = new JTextField(22);
        password = new JPasswordField(22);
        loginButton = Ui.button("Σύνδεση", "Login");
        registerButton = Ui.button("Δημιουργία λογαριασμού", "GoRegister");
        backButton = Ui.button("Πίσω", "Back");

        JPanel center = new JPanel(new BorderLayout());
        center.add(Ui.form(new String[] {"Email:", "Password:"}, new JComponent[] {email, password}),
                BorderLayout.NORTH);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 12));
        buttons.add(backButton);
        buttons.add(registerButton);
        buttons.add(loginButton);
        center.add(buttons, BorderLayout.CENTER);

        add(titleLabel, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        // Enter στον κωδικό = «Σύνδεση»
        password.setActionCommand("Login");
    }

    /** Αλλάζει τον τίτλο της οθόνης ανάλογα με τον επιλεγμένο ρόλο. */
    public void setTitle(String title) {
        titleLabel.setText(title);
    }

    /** Η εγγραφή υπάρχει μόνο για πελάτες (FR-CUST-01). */
    public void setRegisterVisible(boolean visible) {
        registerButton.setVisible(visible);
    }

    // Getters / setters πεδίων σύνδεσης
    public String getEmail() {
        return email.getText().trim();
    }

    public String getPassword() {
        return new String(password.getPassword());
    }

    public void setEmail(String text) {
        email.setText(text);
    }

    /** Καθαρίζει τα πεδία email και password. */
    public void clear() {
        email.setText("");
        password.setText("");
    }

    /** Συνδέει παρατηρητή στα κουμπιά σύνδεσης, εγγραφής, επιστροφής και στο πεδίο κωδικού. */
    public void addButtonObserver(ActionListener listener) {
        loginButton.addActionListener(listener);
        registerButton.addActionListener(listener);
        backButton.addActionListener(listener);
        password.addActionListener(listener);
    }
}
