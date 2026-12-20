package gr.tuc.tuclines;

import java.awt.Font;
import java.io.FileInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Properties;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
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
import gr.tuc.tuclines.view.MainFrame;

/**
 * Σημείο εκκίνησης: εδώ συνδέονται όλα.
 * <ol>
 *   <li>Ρυθμίσεις και φόρτωση των αρχείων του παλιού προγράμματος στα DAO (NFR-10).</li>
 *   <li>Οι controllers, πίσω από το {@link ControllerFacade}.</li>
 *   <li>Το παράθυρο ({@link MainFrame}) και ο {@link AppController}, στο Swing thread.</li>
 * </ol>
 */
public class App {

    private static final String CONFIG = "config/app.properties";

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
                cfg.getProperty("api.key"),
                Integer.parseInt(cfg.getProperty("timeout.seconds", "5")),
                Integer.parseInt(cfg.getProperty("retry.maxAttempts", "3")));

        JWindow loading = showLoading();

        // Role 1 (NFR-10): fill the DAOs once from the legacy files, before anything else uses them.
        TucresDataLoader importer = new TucresDataLoader();
        importer.run(gateway);
        for (String line : importer.getSummary()) {
            System.out.println(line);
        }
        for (String line : importer.getLog()) {
            System.out.println(line);
        }

        // Ο πάροχος καιρού αλλάζει από τις ρυθμίσεις, χωρίς αλλαγή κώδικα (NFR-11).
        WeatherService weather = "hnms".equalsIgnoreCase(cfg.getProperty("weather.provider", "meteosub").trim())
                ? new HnmsAdapter(gateway)
                : new MeteoSubAdapter(gateway);
        NotificationService notifications = new NotificationService();
        ControllerFacade facade = new ControllerFacade(notifications, new FakePaymentProvider(),
                new MockAgencyService(gateway), weather);
        useTeamScenario(gateway, facade);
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

    /** Η φόρτωση από το δίκτυο κρατά μερικά δευτερόλεπτα: φαίνεται ότι η εφαρμογή ξεκίνησε. */
    private static JWindow showLoading() {
        JLabel label = new JLabel("TUC Lines: φόρτωση δεδομένων από τον διακομιστή…");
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
