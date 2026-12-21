package gr.tuc.tuclines;

import java.awt.Font;
import java.awt.GridLayout;
import java.io.FileInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

import gr.tuc.plh302.mock.SimpleJson;
import gr.tuc.tuclines.controller.gui.AppController;
import gr.tuc.tuclines.controller.gui.ControllerFacade;
import gr.tuc.tuclines.controller.gui.DemoData;
import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.agency.MockAgencyService;
import gr.tuc.tuclines.integration.legacy.TucresDataLoader;
import gr.tuc.tuclines.integration.payment.FakePaymentProvider;
import gr.tuc.tuclines.integration.weather.HnmsAdapter;
import gr.tuc.tuclines.integration.weather.MeteoSubAdapter;
import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.policy.SystemSettings;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.view.MainFrame;

/**
 * Σημείο εκκίνησης: εδώ συνδέονται όλα.
 * <ol>
 *   <li>Ρυθμίσεις, και δεδομένα στα DAO: τα αποθηκευμένα της προηγούμενης φοράς ή, σε νέα αρχή,
 *       τα αρχεία του παλιού προγράμματος (NFR-10), σενάριο και καθαρή εκτέλεση στον server
 *       (workflow Α: παλιό πρόγραμμα → σενάριο → διάστημα → resetRun).</li>
 *   <li>Οι controllers, πίσω από το {@link ControllerFacade}.</li>
 *   <li>Το παράθυρο ({@link MainFrame}) και ο {@link AppController}, στο Swing thread.</li>
 * </ol>
 */
public class App {

    /** Διαδρομή αρχείου ρυθμίσεων και μορφοποιητής ημερομηνίας/ώρας. */
    private static final String CONFIG = "config/app.properties";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Σημείο εισόδου της εφαρμογής TUC Lines. */
    public static void main(String[] args) {
        Properties cfg = new Properties();
        try (FileInputStream in = new FileInputStream(CONFIG)) {
            cfg.load(in);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Δεν βρέθηκε το " + CONFIG + " με το κλειδί της ομάδας (api.key).",
                    "TUC Lines", JOptionPane.ERROR_MESSAGE);
            return;
        }
        NetDataManager gateway = new NetDataManager(
                cfg.getProperty("server.url", ""),
                cfg.getProperty("api.key"),
                Integer.parseInt(cfg.getProperty("timeout.seconds", "5")),
                Integer.parseInt(cfg.getProperty("retry.maxAttempts", "3")));

        // [Lab 7 — Abstract Factory] Η εφαρμογή χρησιμοποιεί την οικογένεια των αρχείων (data/db).
        // Οι controllers δεν αλλάζουν: ζητούν τα DAO από την ίδια DAOFactory.
        DAOFactory.setEnvironment("FS");
        boolean resume = askResume();
        ScenarioChoice scenario = resume ? null : askScenario(gateway);
        JWindow loading = showLoading(resume
                ? "TUC Lines: φόρτωση των αποθηκευμένων δεδομένων…"
                : "TUC Lines: φόρτωση δεδομένων από τον διακομιστή…");
        if (!resume) {
            importLegacyFiles(gateway);
            startCleanRun(gateway, scenario);
        }

        // Ο πάροχος καιρού αλλάζει από τις ρυθμίσεις, χωρίς αλλαγή κώδικα (NFR-11).
        WeatherService weather = "hnms".equalsIgnoreCase(cfg.getProperty("weather.provider", "meteosub").trim())
                ? new HnmsAdapter(gateway)
                : new MeteoSubAdapter(gateway);
        NotificationService notifications = new NotificationService();
        ControllerFacade facade = new ControllerFacade(notifications, new FakePaymentProvider(),
                new MockAgencyService(gateway), weather);
        if (resume) {
            facade.resume();
        } else {
            useTeamScenario(gateway, facade);
        }
        DemoData.load(facade);

        SwingUtilities.invokeLater(() -> {
            MainFrame view = new MainFrame();
            AppController controller = new AppController(view, facade, notifications);
            controller.setDemoHint("Λογαριασμοί δοκιμής   ·   " + DemoData.ACCOUNTS);
            loading.dispose();
            view.setVisible(true);
            if (facade.getPorts().isEmpty()) {
                view.showError("Ο διακομιστής δεν έδωσε τα δεδομένα (λιμάνια, δρομολόγια).\n"
                        + "Ελέγξτε τη σύνδεση και ανοίξτε ξανά την εφαρμογή.");
            }
        });
    }

    /**
     * Αν υπάρχουν δεδομένα από την προηγούμενη φορά, ο χρήστης διαλέγει αν θα συνεχίσει από εκεί.
     * Αν κλείσει το παράθυρο χωρίς να διαλέξει, συνεχίζει, ώστε να μη διαγραφεί τίποτα κατά λάθος.
     */
    private static boolean askResume() {
        DAOFactory dao = DAOFactory.getDAOFactory();
        SystemSettings saved = dao.getSettingsDAO().loadSettings();
        if (saved == null || dao.getPortDAO().loadPorts().isEmpty()) {
            return false;
        }
        Object[] options = {"Συνέχεια", "Νέα αρχή"};
        int answer = JOptionPane.showOptionDialog(null,
                "Υπάρχουν αποθηκευμένα δεδομένα έως " + saved.getCurrentTime().format(TIME) + ".\n\n"
                        + "Η «Νέα αρχή» διαγράφει τις αποθηκευμένες κρατήσεις και τους λογαριασμούς\n"
                        + "και φορτώνει ξανά τα αρχεία του παλιού προγράμματος.",
                "TUC Lines", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        return answer != 1;
    }

<<<<<<< HEAD
    /** Το σενάριο που διάλεξε ο χρήστης. anchor null: η ημέρα D+0 που προτείνει το σενάριο. */
    private static final class ScenarioChoice {
        private final String scenario;
        private final String anchor;
        private final boolean changed;

        private ScenarioChoice(String scenario, String anchor, boolean changed) {
            this.scenario = scenario;
            this.anchor = anchor;
            this.changed = changed;
        }
    }

    /**
     * Workflow Α, βήμα 2: σε νέα αρχή διαλέγεται σενάριο και ημέρα D+0 (ή η προεπιλογή τους).
     * Χωρίς απάντηση από τον server επιστρέφει null, και μένει ό,τι ισχύει ήδη εκεί.
     */
    private static ScenarioChoice askScenario(NetDataManager gateway) {
        List<Map<?, ?>> scenarios = new ArrayList<>();
        String current;
        String currentAnchor;
        try {
            for (Object item : (List<?>) SimpleJson.parse(gateway.getScenarios())) {
                Map<?, ?> s = (Map<?, ?>) item;
                if (!Boolean.FALSE.equals(s.get("valid"))) {
                    scenarios.add(s);
                }
            }
            Map<String, Object> team = SimpleJson.parseObject(gateway.getTeam());
            current = String.valueOf(team.get("scenario"));
            currentAnchor = String.valueOf(team.get("anchor"));
        } catch (NetDataManager.GatewayException | RuntimeException e) {
            System.out.println("No scenarios from the server: " + e.getMessage());
            return null;
        }
        if (scenarios.isEmpty()) {
            return null;
        }

        JComboBox<String> box = new JComboBox<>();
        int selected = 0;
        for (int i = 0; i < scenarios.size(); i++) {
            Map<?, ?> s = scenarios.get(i);
            box.addItem(s.get("id") + " · " + s.get("title") + " (" + s.get("days") + " ημέρες)");
            if (String.valueOf(s.get("id")).equals(current)) {
                selected = i;
            }
        }
        box.setSelectedIndex(selected);
        boolean found = String.valueOf(scenarios.get(selected).get("id")).equals(current);
        JTextField anchor = new JTextField(found ? currentAnchor : String.valueOf(scenarios.get(selected).get("anchor")), 10);
        box.addActionListener(e -> anchor.setText(String.valueOf(scenarios.get(box.getSelectedIndex()).get("anchor"))));

        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 4));
        panel.add(new JLabel("Σενάριο της προσομοίωσης:"));
        panel.add(box);
        panel.add(new JLabel("Ημέρα D+0 (εεεε-μμ-ηη):"));
        panel.add(anchor);
        panel.add(new JLabel("<html>Η εκτέλεση της ομάδας στον server ξεκινά από την αρχή: σβήνονται<br>"
                + "τα αποτελέσματα και οι δηλώσεις πωλήσεων που έχουν σταλεί ως τώρα.</html>"));
        while (true) {
            JOptionPane.showMessageDialog(null, panel, "TUC Lines · Νέα αρχή", JOptionPane.QUESTION_MESSAGE);
            Map<?, ?> s = scenarios.get(box.getSelectedIndex());
            String id = String.valueOf(s.get("id"));
            String day = anchor.getText().trim();
            try {
                LocalDate.parse(day);
            } catch (DateTimeParseException e) {
                JOptionPane.showMessageDialog(null, "Η ημέρα D+0 γράφεται π.χ. " + s.get("anchor") + ".",
                        "TUC Lines", JOptionPane.ERROR_MESSAGE);
                continue;
            }
            boolean same = id.equals(current) && day.equals(currentAnchor);
            return new ScenarioChoice(id, day.equals(String.valueOf(s.get("anchor"))) ? null : day, !same);
        }
    }

    /**
     * Workflow Α, βήμα 4: καθαρή εκτέλεση στον server, ώστε τα αιτήματα των πρακτορείων να
     * ξαναρχίσουν από την αρχή. Το setSession καθαρίζει ήδη την εκτέλεση· με το ίδιο σενάριο
     * και την ίδια ημέρα D+0 αρκεί το resetRun.
     */
    private static void startCleanRun(NetDataManager gateway, ScenarioChoice choice) {
        try {
            if (choice != null && choice.changed) {
                gateway.setSession(choice.scenario, choice.anchor);
                System.out.println("Scenario " + choice.scenario
                        + (choice.anchor == null ? "" : ", D+0 " + choice.anchor) + ": new run on the server");
            } else {
                gateway.resetRun();
                System.out.println("New run on the server");
            }
        } catch (NetDataManager.GatewayException e) {
            System.out.println("The run on the server was not reset: " + e.getMessage());
        }
    }

    /** Role 1 (NFR-10): fill the DAOs once from the legacy files, before anything else uses them. */
=======
    /** Ρόλος 1 (NFR-10): αρχικοποίηση των DAO μία φορά από τα legacy αρχεία, πριν τα χρησιμοποιήσει οτιδήποτε άλλο. */
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
    private static void importLegacyFiles(NetDataManager gateway) {
        DAOFactory.getDAOFactory().clear();
        TucresDataLoader importer = new TucresDataLoader();
        importer.run(gateway);
        for (String line : importer.getSummary()) {
            System.out.println(line);
        }
        for (String line : importer.getLog()) {
            System.out.println(line);
        }
    }

    /**
     * Το ρολόι ξεκινά από την έναρξη του σεναρίου της ομάδας (οδηγός §6), ώστε κρατήσεις, αιτήματα
     * πρακτορείων και δελτία καιρού να αφορούν τις ίδιες ημέρες. Χωρίς απάντηση μένει η τωρινή ώρα.
     */
    private static void useTeamScenario(NetDataManager gateway, ControllerFacade facade) {
        LocalDateTime start = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        int days = 1;
        try {
            Map<String, Object> team = SimpleJson.parseObject(gateway.getTeam());
            Map<?, ?> suggested = (Map<?, ?>) team.get("suggestedSimulation");
            LocalDateTime scenarioStart = LocalDateTime.parse((String) suggested.get("start"));
            days = ((Number) suggested.get("days")).intValue();
            start = scenarioStart;
            System.out.println("Scenario " + team.get("scenario") + ": " + start + ", " + days + " days");
        } catch (NetDataManager.GatewayException | RuntimeException e) {
            System.out.println("No team scenario, the clock stays at the current time: " + e.getMessage());
        }
        facade.setSimulationPeriod(start, start.plusDays(days));
    }

    /** Η φόρτωση κρατά μερικά δευτερόλεπτα: φαίνεται ότι η εφαρμογή ξεκίνησε. */
    private static JWindow showLoading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 16f));
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(label.getForeground()),
                BorderFactory.createEmptyBorder(24, 32, 24, 32)));
        JWindow window = new JWindow();
        window.add(label);
        window.pack();
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        return window;
    }
}
