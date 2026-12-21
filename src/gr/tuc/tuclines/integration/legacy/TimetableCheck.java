package gr.tuc.tuclines.integration.legacy;

import java.io.FileInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.persistence.dao.DAOFactory;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

/**
 * [Εκτός πεδίου (out of scope)] Βήμα 5: ελέγχει ότι τα δρομολόγια (sailings) που δημιουργήθηκαν από το LegacyImporter
 * συμφωνούν με το timetable του διακομιστή, gateway.getTimetable(null, null) (ReadMe §3.1, team milestone 2).
 * Εκτελείται από το root του project. Απαιτεί δίκτυο και το κλειδί της ομάδας στο config/app.properties.
 */
public class TimetableCheck {

    /** Εκτελεί τον έλεγχο συμφωνίας δρομολογίων μεταξύ τοπικών αρχείων και διακομιστή. */
    public static void main(String[] args) {
        try {
            Properties cfg = new Properties();
            try (FileInputStream in = new FileInputStream("config/app.properties")) {
                cfg.load(in);
            }
            NetDataManager gateway = new NetDataManager(cfg.getProperty("api.key"),
                    Integer.parseInt(cfg.getProperty("timeout.seconds", "5")),
                    Integer.parseInt(cfg.getProperty("retry.maxAttempts", "3")));

            // 1. τα δικά μας δρομολόγια, από τα legacy αρχεία
            TucresDataLoader importer = new TucresDataLoader();
            importer.run(gateway);
            importer.getSummary().forEach(System.out::println);

            // 2. τα δρομολόγια του διακομιστή
            String json = gateway.getTimetable(null, null);
            System.out.println("\nServer timetable: " + field(json, "start") + " to " + field(json, "end")
                    + ", count " + json.replaceAll("(?s).*\"count\"\\s*:\\s*(\\d+).*", "$1"));

            // 3. κάθε δρομολόγιο του διακομιστή πρέπει να υπάρχει στο SailingDAO μας με τα ίδια λιμάνια, πλοίο και ώρες
            SailingDAO sailingDAO = DAOFactory.getDAOFactory().getSailingDAO();
            Set<String> serverIds = new HashSet<>();
            int checked = 0;
            int matching = 0;
            // χωρίς JSON parser εδώ: μόνο το MockGateway επιτρέπεται να χρησιμοποιεί SimpleJson, οπότε κάθε sailing {...} διαβάζεται με regex
            Matcher m = Pattern.compile("\\{[^{}]*\"sailingId\"[^{}]*\\}").matcher(json);
            while (m.find()) {
                String s = m.group();
                String id = field(s, "sailingId");
                serverIds.add(id);
                checked++;

                Sailing ours = sailingDAO.loadSailing(id);
                String problem = null;
                if (ours == null) {
                    problem = "missing from our sailings";
                } else if (!ours.getRoute().getDeparturePort().getCode().equals(field(s, "fromPort"))) {
                    problem = "fromPort: ours " + ours.getRoute().getDeparturePort().getCode() + ", server " + field(s, "fromPort");
                } else if (!ours.getRoute().getArrivalPort().getCode().equals(field(s, "toPort"))) {
                    problem = "toPort: ours " + ours.getRoute().getArrivalPort().getCode() + ", server " + field(s, "toPort");
                } else if (!ours.getShip().getCode().equals(field(s, "shipCode"))) {
                    problem = "ship: ours " + ours.getShip().getCode() + ", server " + field(s, "shipCode");
                } else if (!ours.getScheduledDeparture().equals(LocalDateTime.parse(field(s, "departure")))) {
                    problem = "departure: ours " + ours.getScheduledDeparture() + ", server " + field(s, "departure");
                } else if (!ours.getEstimatedArrival().equals(LocalDateTime.parse(field(s, "arrival")))) {
                    problem = "arrival: ours " + ours.getEstimatedArrival() + ", server " + field(s, "arrival");
                }

                if (problem == null) {
                    matching++;
                } else {
                    System.out.println("DIFFERENT " + id + ": " + problem);
                }
            }

            // 4. τα δικά μας δρομολόγια στο ίδιο διάστημα που δεν έχει ο διακομιστής
            LocalDate start = LocalDate.parse(field(json, "start"));
            LocalDate end = LocalDate.parse(field(json, "end"));
            int extra = 0;
            for (Sailing sailing : sailingDAO.loadSailings()) {
                LocalDate day = sailing.getScheduledDeparture().toLocalDate();
                if (!day.isBefore(start) && !day.isAfter(end) && !serverIds.contains(sailing.getId())) {
                    System.out.println("EXTRA " + sailing.getId() + ": not in the server timetable");
                    extra++;
                }
            }

            System.out.println("\nServer sailings checked: " + checked + ", matching: " + matching
                    + ", different or missing: " + (checked - matching) + ", extra on our side: " + extra);
            System.out.println(checked > 0 && matching == checked && extra == 0
                    ? "RESULT: the import matches the server timetable."
                    : "RESULT: differences found, see above.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** Η τιμή κειμένου του "name": "..." μέσα σε ένα τμήμα JSON, ή null. */
    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
