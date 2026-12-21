package gr.tuc.tuclines.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.awt.event.WindowListener;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

import gr.tuc.tuclines.view.admin.FleetView;
import gr.tuc.tuclines.view.admin.PolicyView;
import gr.tuc.tuclines.view.admin.ScheduleView;
import gr.tuc.tuclines.view.admin.SimulationView;
import gr.tuc.tuclines.view.customer.BookingView;
import gr.tuc.tuclines.view.customer.LoginView;
import gr.tuc.tuclines.view.customer.MyBookingsView;
import gr.tuc.tuclines.view.customer.NotificationsView;
import gr.tuc.tuclines.view.customer.PaymentView;
import gr.tuc.tuclines.view.customer.ProfileView;
import gr.tuc.tuclines.view.customer.RegisterView;
import gr.tuc.tuclines.view.customer.SearchView;
import gr.tuc.tuclines.view.customer.TicketsView;
import gr.tuc.tuclines.view.employee.CheckInView;

/**
 * «boundary» Κύριο παράθυρο: πρώτη οθόνη των storyboards (επιλογή ρόλου) και οι περιοχές
 * πελάτη, υπαλλήλου λιμένα και διαχειριστή. Όπως το RecipeEditor του εργαστηρίου: κρατά τις
 * επιμέρους οθόνες (JPanel) και δίνει getters, ενώ όλες οι ενέργειες πάνε στους controllers.
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    // Κάρτες του παραθύρου
    public static final String WELCOME = "WELCOME", LOGIN = "LOGIN", REGISTER = "REGISTER",
            CUSTOMER = "CUSTOMER", EMPLOYEE = "EMPLOYEE", ADMIN = "ADMIN";
    // Κάρτες της περιοχής πελάτη
    public static final String SEARCH = "SEARCH", BOOKING = "BOOKING", PAYMENT = "PAYMENT", TICKETS = "TICKETS",
            MY_BOOKINGS = "MY_BOOKINGS", PROFILE = "PROFILE", NOTIFICATIONS = "NOTIFICATIONS";

    // Κάρτες επιπέδου εφαρμογής και επιμέρους οθόνες (CardLayout)
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final CardLayout customerCards = new CardLayout();
    private final JPanel customerContent = new JPanel(customerCards);

    // Επιμέρους panels (views) ανά ρόλο
    private final LoginView loginView = new LoginView();
    private final RegisterView registerView = new RegisterView();
    private final SearchView searchView = new SearchView();
    private final BookingView bookingView = new BookingView();
    private final PaymentView paymentView = new PaymentView();
    private final TicketsView ticketsView = new TicketsView();
    private final MyBookingsView myBookingsView = new MyBookingsView();
    private final ProfileView profileView = new ProfileView();
    private final NotificationsView notificationsView = new NotificationsView();
    private final CheckInView checkInView = new CheckInView();
    private final ScheduleView scheduleView = new ScheduleView();
    private final PolicyView policyView = new PolicyView();
    private final SimulationView simulationView = new SimulationView();
    private final FleetView fleetView = new FleetView();

    // Κουμπιά πλοήγησης, ετικέτες κατάστασης και επιλογή μεγάλων γραμμάτων
    private JButton customerButton, employeeButton, adminButton;
    private JButton menuHome, menuBookings, menuProfile, menuNotifications, menuLogout;
    private JButton employeeLogout, adminLogout;
    private JLabel demoHint, stepLabel, customerUser, employeeUser, adminUser;
    private JCheckBoxMenuItem largeText;

    /** Δημιουργεί το κύριο παράθυρο, το μενού προβολής και όλες τις κάρτες οθονών. */
    public MainFrame() {
        super("TUC Lines");
        Ui.setFontSize(Ui.NORMAL_FONT);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE); // το κλείσιμο το χειρίζεται ο controller

        JMenuBar bar = new JMenuBar();
        JMenu view = new JMenu("Προβολή");
        largeText = new JCheckBoxMenuItem("Μεγάλα γράμματα");
        largeText.setActionCommand("LargeText");
        view.add(largeText);
        bar.add(view);
        setJMenuBar(bar);

        root.add(buildWelcome(), WELCOME);
        root.add(loginView, LOGIN);
        root.add(registerView, REGISTER);
        root.add(buildCustomerArea(), CUSTOMER);
        root.add(buildEmployeeArea(), EMPLOYEE);
        root.add(buildAdminArea(), ADMIN);

        Container contPane = getContentPane();
        contPane.add(root, BorderLayout.CENTER);
        setSize(1160, 760);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------
    // Δόμηση
    // ------------------------------------------------------------------

    /** Κατασκευάζει την αρχική οθόνη επιλογής ρόλου (Πελάτης / Υπάλληλος Λιμένα / Διαχειριστής). */
    private JPanel buildWelcome() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.PAGE_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(60, 40, 40, 40));

        JLabel logo = Ui.title("TUC LINES");
        logo.setFont(logo.getFont().deriveFont(Font.BOLD, 40f));
        JLabel welcome = Ui.title("ΚΑΛΩΣ ΗΡΘΑΤΕ");

        customerButton = Ui.button("Πελάτης", "RoleCustomer");
        employeeButton = Ui.button("Υπάλληλος Λιμένα", "RoleEmployee");
        adminButton = Ui.button("Διαχειριστής", "RoleAdmin");
        JPanel buttons = new JPanel(new GridLayout(1, 3, 30, 0));
        buttons.setMaximumSize(new Dimension(720, 70));
        buttons.add(customerButton);
        buttons.add(employeeButton);
        buttons.add(adminButton);
        buttons.setAlignmentX(Component.CENTER_ALIGNMENT);

        demoHint = new JLabel(" ", SwingConstants.CENTER);
        demoHint.setAlignmentX(Component.CENTER_ALIGNMENT);

        p.add(logo);
        p.add(welcome);
        p.add(Box.createRigidArea(new Dimension(0, 40)));
        p.add(buttons);
        p.add(Box.createVerticalGlue());
        p.add(demoHint);
        return p;
    }

    /** Μενού αριστερά όπως στα storyboards: Αρχική, Οι κρατήσεις μου, Προφίλ, Ειδοποιήσεις, Έξοδος. */
    private JPanel buildCustomerArea() {
        menuHome = Ui.button("Αρχική", "MenuHome");
        menuBookings = Ui.button("Οι κρατήσεις μου", "MenuMyBookings");
        menuProfile = Ui.button("Προφίλ", "MenuProfile");
        menuNotifications = Ui.button("Ειδοποιήσεις", "MenuNotifications");
        menuLogout = Ui.button("Έξοδος", "Logout");
        JPanel menu = new JPanel(new GridLayout(0, 1, 0, 6));
        menu.add(menuHome);
        menu.add(menuBookings);
        menu.add(menuProfile);
        menu.add(menuNotifications);
        menu.add(menuLogout);
        JPanel menuWrap = new JPanel(new BorderLayout());
        menuWrap.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, getForeground()),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        menuWrap.add(new JLabel("MENU"), BorderLayout.NORTH);
        menuWrap.add(menu, BorderLayout.CENTER);
        JPanel menuOuter = new JPanel(new BorderLayout());
        menuOuter.add(menuWrap, BorderLayout.NORTH);

        customerContent.add(searchView, SEARCH);
        customerContent.add(bookingView, BOOKING);
        customerContent.add(paymentView, PAYMENT);
        customerContent.add(ticketsView, TICKETS);
        customerContent.add(myBookingsView, MY_BOOKINGS);
        customerContent.add(profileView, PROFILE);
        customerContent.add(notificationsView, NOTIFICATIONS);

        stepLabel = new JLabel(" ");
        stepLabel.setFont(stepLabel.getFont().deriveFont(Font.BOLD));
        customerUser = new JLabel(" ");
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(6, 10, 0, 10));
        header.add(stepLabel, BorderLayout.WEST);
        header.add(customerUser, BorderLayout.EAST);

        JPanel area = new JPanel(new BorderLayout());
        area.add(menuOuter, BorderLayout.WEST);
        area.add(header, BorderLayout.NORTH);
        area.add(customerContent, BorderLayout.CENTER);
        return area;
    }

    /** Κατασκευάζει την περιοχή εργασίας του υπαλλήλου λιμένα (check-in). */
    private JPanel buildEmployeeArea() {
        employeeLogout = Ui.button("Αποσύνδεση", "Logout");
        employeeUser = new JLabel(" ");
        JPanel area = new JPanel(new BorderLayout());
        area.add(topBar(employeeUser, employeeLogout), BorderLayout.NORTH);
        area.add(checkInView, BorderLayout.CENTER);
        return area;
    }

    /** Κατασκευάζει την περιοχή διαχείρισης με καρτέλες (Δρομολόγια, Πολιτική, Προσομοίωση, Στόλος). */
    private JPanel buildAdminArea() {
        adminLogout = Ui.button("Αποσύνδεση", "Logout");
        adminUser = new JLabel(" ");
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Δρομολόγια", scheduleView);
        tabs.addTab("Πολιτική", policyView);
        tabs.addTab("Προσομοίωση", simulationView);
        tabs.addTab("Στόλος & ναύλοι", fleetView);
        JPanel area = new JPanel(new BorderLayout());
        area.add(topBar(adminUser, adminLogout), BorderLayout.NORTH);
        area.add(tabs, BorderLayout.CENTER);
        return area;
    }

    /** Κοινή επάνω μπάρα με το όνομα χρήστη και το κουμπί αποσύνδεσης. */
    private static JPanel topBar(JLabel user, JButton logout) {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        bar.add(user);
        bar.add(logout);
        return bar;
    }

    // ------------------------------------------------------------------
    // Πλοήγηση
    // ------------------------------------------------------------------

    /** Εμφανίζει την αντίστοιχη κύρια οθόνη ({@code WELCOME}, {@code LOGIN}, {@code CUSTOMER}, κ.λπ.). */
    public void showScreen(String card) {
        cards.show(root, card);
    }

    /**
     * Οθόνη της περιοχής πελάτη. {@code step} > 0 δείχνει τη θέση στη ροή κράτησης
     * (NFR-01: έως 5 βήματα), 0 την κρύβει.
     */
    public void showCustomerScreen(String card, int step, String stepTitle) {
        customerCards.show(customerContent, card);
        stepLabel.setText(step > 0 ? "Βήμα " + step + " από 5 · " + stepTitle : stepTitle);
    }

    /** Ενημερώνει την ένδειξη συνδεδεμένου χρήστη σε όλες τις περιοχές. */
    public void setLoggedInUser(String text) {
        String label = text == null ? " " : "Συνδεδεμένος: " + text;
        customerUser.setText(label);
        employeeUser.setText(label);
        adminUser.setText(label);
    }

    /** Ορίζει το βοηθητικό κείμενο με τα demo διαπιστευτήρια στην αρχική οθόνη. */
    public void setDemoHint(String text) {
        demoHint.setText("<html><div style='text-align:center'>" + text.replace("   ·   ", "<br>") + "</div></html>");
    }

    // ------------------------------------------------------------------
    // Μηνύματα (όπως το showDialogMessage του εργαστηρίου)
    // ------------------------------------------------------------------

    /** Εμφανίζει ενημερωτικό παράθυρο διαλόγου στον χρήστη. */
    public void showDialogMessage(String message) {
        JOptionPane.showMessageDialog(this, message, "Ενημέρωση Συστήματος", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Εμφανίζει προειδοποιητικό παράθυρο σφάλματος στον χρήστη. */
    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Σφάλμα", JOptionPane.WARNING_MESSAGE);
    }

    /** Διάλογος επιβεβαίωσης με κουμπιά «Πίσω» / {@code confirmText}. */
    public boolean confirm(String title, String message, String confirmText) {
        Object[] options = {confirmText, "Πίσω"};
        int answer = JOptionPane.showOptionDialog(this, message, title, JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, options, options[1]);
        return answer == 0;
    }

    // ------------------------------------------------------------------
    // NFR-02: μεγάλα γράμματα
    // ------------------------------------------------------------------

    /** @return {@code true} αν είναι ενεργοποιημένη η προβολή με μεγάλα γράμματα */
    public boolean isLargeText() {
        return largeText.isSelected();
    }

    /** Εφαρμόζει το επιλεγμένο μέγεθος γραμματοσειράς σε όλο το παράθυρο. */
    public void applyTextSize() {
        Ui.setFontSize(isLargeText() ? Ui.LARGE_FONT : Ui.NORMAL_FONT);
    }

    // ------------------------------------------------------------------
    // Παρατηρητές
    // ------------------------------------------------------------------

    /** Συνδέει listener για το κλείσιμο του παραθύρου. */
    public void addWindowObserver(WindowListener listener) {
        addWindowListener(listener);
    }

    /** Επιλογή ρόλου, μενού πελάτη, αποσύνδεση, μεγάλα γράμματα. */
    public void addButtonObserver(ActionListener listener) {
        customerButton.addActionListener(listener);
        employeeButton.addActionListener(listener);
        adminButton.addActionListener(listener);
        menuHome.addActionListener(listener);
        menuBookings.addActionListener(listener);
        menuProfile.addActionListener(listener);
        menuNotifications.addActionListener(listener);
        menuLogout.addActionListener(listener);
        employeeLogout.addActionListener(listener);
        adminLogout.addActionListener(listener);
        largeText.addActionListener(listener);
    }

    // Getters επιμέρους οθονών (views)
    public LoginView getLoginView() { return loginView; }
    public RegisterView getRegisterView() { return registerView; }
    public SearchView getSearchView() { return searchView; }
    public BookingView getBookingView() { return bookingView; }
    public PaymentView getPaymentView() { return paymentView; }
    public TicketsView getTicketsView() { return ticketsView; }
    public MyBookingsView getMyBookingsView() { return myBookingsView; }
    public ProfileView getProfileView() { return profileView; }
    public NotificationsView getNotificationsView() { return notificationsView; }
    public CheckInView getCheckInView() { return checkInView; }
    public ScheduleView getScheduleView() { return scheduleView; }
    public PolicyView getPolicyView() { return policyView; }
    public SimulationView getSimulationView() { return simulationView; }
    public FleetView getFleetView() { return fleetView; }
}
