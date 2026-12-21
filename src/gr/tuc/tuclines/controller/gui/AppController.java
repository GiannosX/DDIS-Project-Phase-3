package gr.tuc.tuclines.controller.gui;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.model.users.Administrator;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.model.users.PortEmployee;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.customer.LoginView;

/**
 * Κεντρικός controller του GUI (όπως ο AppController του εργαστηρίου MVC): επιλογή ρόλου,
 * σύνδεση, μενού πελάτη, αποσύνδεση, κλείσιμο παραθύρου. Οι οθόνες κάθε ρόλου έχουν δικό τους
 * controller ({@link CustomerController}, {@link EmployeeController}, {@link AdminController}).
 */
public class AppController extends WindowAdapter implements ActionListener {

    /** Διαθέσιμοι ρόλοι χρήστη για τη σύνδεση στην εφαρμογή. */
    private enum Role { CUSTOMER, EMPLOYEE, ADMIN }

    /** Κύριο παράθυρο GUI. */
    private final MainFrame view;
    /** Facade προς τη λογική της εφαρμογής. */
    private final TucLinesFacade facade;
    /** Επιμέρους controllers για τις οθόνες κάθε ρόλου. */
    private final CustomerController customerCtrl;
    private final EmployeeController employeeCtrl;
    private final AdminController adminCtrl;
    private Role loginRole = Role.CUSTOMER;

    /**
     * Δημιουργεί τον κεντρικό controller του GUI και αρχικοποιεί τους controllers των ρόλων.
     *
     * @param view          το κεντρικό παράθυρο
     * @param facade        η πρόσοψη ({@link TucLinesFacade}) προς το σύστημα
     * @param notifications η υπηρεσία ειδοποιήσεων
     */
    public AppController(MainFrame view, TucLinesFacade facade, NotificationService notifications) {
        this.view = view;
        this.facade = facade;
        this.customerCtrl = new CustomerController(view, facade);
        this.employeeCtrl = new EmployeeController(view, facade);
        this.adminCtrl = new AdminController(view, facade, notifications);

        view.addButtonObserver(this);
        view.getLoginView().addButtonObserver(this);
        view.addWindowObserver(this);
        view.showScreen(MainFrame.WELCOME);
    }

    /** Εμφανίζει στην αρχική οθόνη τα στοιχεία δοκιμαστικών λογαριασμών. */
    public void setDemoHint(String text) {
        view.setDemoHint(text);
    }

    /** Δρομολογεί τα κεντρικά συμβάντα πλοήγησης, σύνδεσης και αποσύνδεσης. */
    @Override
    public void actionPerformed(ActionEvent e) {
        try {
            switch (e.getActionCommand()) {
                case "RoleCustomer":
                    openLogin(Role.CUSTOMER, "ΣΥΝΔΕΣΗ ΠΕΛΑΤΗ");
                    break;
                case "RoleEmployee":
                    openLogin(Role.EMPLOYEE, "ΣΥΝΔΕΣΗ ΥΠΑΛΛΗΛΟΥ ΛΙΜΕΝΑ");
                    break;
                case "RoleAdmin":
                    openLogin(Role.ADMIN, "ΣΥΝΔΕΣΗ ΔΙΑΧΕΙΡΙΣΤΗ");
                    break;
                case "Login":
                    login();
                    break;
                case "GoRegister":
                    view.getRegisterView().clear();
                    view.showScreen(MainFrame.REGISTER);
                    break;
                case "Back":
                    view.showScreen(MainFrame.WELCOME);
                    break;
                case "MenuHome":
                case "MenuMyBookings":
                case "MenuProfile":
                case "MenuNotifications":
                    customerCtrl.navigate(e.getActionCommand());
                    break;
                case "Logout":
                    logout();
                    break;
                case "LargeText":
                    view.applyTextSize(); // NFR-02
                    break;
                default:
                    break;
            }
        } catch (RuntimeException ex) {
            view.showError(UserMessages.of(ex));
        }
    }

    /** Προετοιμάζει και εμφανίζει την οθόνη σύνδεσης για τον επιλεγμένο ρόλο. */
    private void openLogin(Role role, String title) {
        loginRole = role;
        LoginView login = view.getLoginView();
        login.clear();
        login.setTitle(title);
        login.setRegisterVisible(role == Role.CUSTOMER);
        view.showScreen(MainFrame.LOGIN);
    }

    /** Πραγματοποιεί την αυθεντικοποίηση και μεταβαίνει στην οθόνη του αντίστοιχου ρόλου. */
    private void login() {
        LoginView login = view.getLoginView();
        if (login.getEmail().isEmpty() || login.getPassword().isEmpty()) {
            view.showError("Συμπληρώστε email και κωδικό.");
            return;
        }
        switch (loginRole) {
            case CUSTOMER:
                Customer c = facade.loginCustomer(login.getEmail(), login.getPassword());
                view.setLoggedInUser(c.getFullName());
                view.showScreen(MainFrame.CUSTOMER);
                customerCtrl.start(c);
                break;
            case EMPLOYEE:
                PortEmployee pe = facade.loginEmployee(login.getEmail(), login.getPassword());
                view.setLoggedInUser(pe.getFullName());
                view.showScreen(MainFrame.EMPLOYEE);
                employeeCtrl.start(pe);
                break;
            default:
                Administrator a = facade.loginAdmin(login.getEmail(), login.getPassword());
                view.setLoggedInUser(a.getFullName());
                view.showScreen(MainFrame.ADMIN);
                adminCtrl.start(a);
                break;
        }
        login.clear();
    }

    /** Αποσυνδέει τον τρέχοντα χρήστη, σταματά τους controllers και επιστρέφει στην αρχική οθόνη. */
    private void logout() {
        customerCtrl.stop();
        employeeCtrl.stop();
        adminCtrl.stop();
        facade.logout();
        view.setLoggedInUser(null);
        view.showScreen(MainFrame.WELCOME);
    }

    /** Διαχειρίζεται το κλείσιμο του παραθύρου: σταματά την προσομοίωση και αποθηκεύει τα δεδομένα. */
    @Override
    public void windowClosing(WindowEvent event) {
        System.out.println("Exit Window Application");
        adminCtrl.stop();
        facade.close();
        System.exit(0);
    }
}
