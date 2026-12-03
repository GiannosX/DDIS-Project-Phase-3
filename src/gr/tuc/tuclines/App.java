package gr.tuc.tuclines;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

import gr.tuc.tuclines.integration.MockGateway;

/** Σημείο εκκίνησης. Προς το παρόν: έλεγχος σύνδεσης με τον mock server. */
public class App {

    public static void main(String[] args) throws IOException {
        Properties cfg = new Properties();
        try (FileInputStream in = new FileInputStream("config/app.properties")) {
            cfg.load(in);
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
