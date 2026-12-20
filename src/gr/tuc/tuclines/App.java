package gr.tuc.tuclines;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

import javax.swing.SwingUtilities;

import gr.tuc.tuclines.controller.gui.AppController;
import gr.tuc.tuclines.controller.gui.DemoFacade;
import gr.tuc.tuclines.controller.gui.TucLinesFacade;
import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.integration.MockGateway;
import gr.tuc.tuclines.persistence.DAOFactory;
import gr.tuc.tuclines.persistence.memory.InMemoryDAOFactory;
import gr.tuc.tuclines.view.MainFrame;

/**
 * Σημείο εκκίνησης: εδώ συνδέονται όλα (καταμερισμός: App.java → ρόλος 5).
 *
 * <ol>
 *   <li>DAOFactory (ρόλος 1) και NotificationService (ρόλος 5).</li>
 *   <li>Το Facade των οθονών. Προσωρινά {@link DemoFacade} με ψεύτικα δεδομένα. Όταν
 *       ετοιμαστούν οι controllers των ρόλων 3 και 4, αλλάζει μόνο η γραμμή του facade.</li>
 *   <li>MainFrame (view) και AppController (controller) στο Swing thread.</li>
 *   <li>Έλεγχος σύνδεσης με τον mock server σε ξεχωριστό thread, ώστε να μην καθυστερεί το GUI.</li>
 * </ol>
 */
public class App {

    public static void main(String[] args) {
        DAOFactory dao = new InMemoryDAOFactory();
        NotificationService notifications = new NotificationService(dao.getAgencyDAO());
        TucLinesFacade facade = new DemoFacade(dao, notifications);

        SwingUtilities.invokeLater(() -> {
            MainFrame view = new MainFrame();
            AppController controller = new AppController(view, facade, notifications);
            controller.setDemoHint("Λογαριασμοί δοκιμής – " + DemoFacade.DEMO_ACCOUNTS);
            view.setVisible(true);
        });

        Thread check = new Thread(App::checkServer, "mock-server-check");
        check.setDaemon(true);
        check.start();
    }

    /** Ο αρχικός έλεγχος του σκελετού: τυπώνει το JSON της ομάδας. Αποτυχία δεν σταματά το GUI. */
    private static void checkServer() {
        Properties cfg = new Properties();
        try (FileInputStream in = new FileInputStream("config/app.properties")) {
            cfg.load(in);
        } catch (IOException e) {
            System.out.println("Δεν βρέθηκε το config/app.properties: το GUI τρέχει χωρίς mock server.");
            return;
        }
        MockGateway gateway = new MockGateway(
                cfg.getProperty("api.key"),
                Integer.parseInt(cfg.getProperty("timeout.seconds", "5")),
                Integer.parseInt(cfg.getProperty("retry.maxAttempts", "3")));
        try {
            System.out.println(gateway.getTeam());
        } catch (MockGateway.GatewayException e) {
            System.out.println("Αποτυχία κλήσης: " + e.getMessage());
        }
    }
}
