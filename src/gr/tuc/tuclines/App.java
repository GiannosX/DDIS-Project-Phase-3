package gr.tuc.tuclines;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

import gr.tuc.tuclines.integration.MockGateway;
import gr.tuc.tuclines.integration.legacy.LegacyImporter;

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

        // Role 1 (NFR-10): fill the DAOs once from the legacy files, before anything else uses them.
        LegacyImporter importer = new LegacyImporter();
        importer.run(gateway);
        for (String line : importer.getSummary()) {
            System.out.println(line);
        }
        for (String line : importer.getLog()) {
            System.out.println(line);
        }

        try {
            System.out.println(gateway.getTeam());
        } catch (MockGateway.GatewayException e) {
            System.out.println("Failure " + e.getMessage());
        }
    }
}