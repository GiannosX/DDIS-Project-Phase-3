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
 * [Out of scope] Step 5: checks that the sailings made by LegacyImporter match the server's
 * timetable, gateway.getTimetable(null, null) (ReadMe §3.1, team milestone 2).
 * Run it from the project root. It needs the network and the team key in config/app.properties.
 */
public class TimetableCheck {

    public static void main(String[] args) {
        try {
            Properties cfg = new Properties();
            try (FileInputStream in = new FileInputStream("config/app.properties")) {
                cfg.load(in);
            }
            NetDataManager gateway = new NetDataManager(cfg.getProperty("api.key"),
                    Integer.parseInt(cfg.getProperty("timeout.seconds", "5")),
                    Integer.parseInt(cfg.getProperty("retry.maxAttempts", "3")));

            // 1. our sailings, from the legacy files
            TucresDataLoader importer = new TucresDataLoader();
            importer.run(gateway);
            importer.getSummary().forEach(System.out::println);

            // 2. the server's sailings
            String json = gateway.getTimetable(null, null);
            System.out.println("\nServer timetable: " + field(json, "start") + " to " + field(json, "end")
                    + ", count " + json.replaceAll("(?s).*\"count\"\\s*:\\s*(\\d+).*", "$1"));

            // 3. every server sailing must exist in our SailingDAO with the same ports, ship and times
            SailingDAO sailingDAO = DAOFactory.getDAOFactory().getSailingDAO();
            Set<String> serverIds = new HashSet<>();
            int checked = 0;
            int matching = 0;
            // no JSON parser here: only MockGateway may use SimpleJson, so each sailing {...} is read with a regex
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

            // 4. our sailings in the same period that the server does not have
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

    /** The text value of "name": "..." in a piece of JSON, or null. */
    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
