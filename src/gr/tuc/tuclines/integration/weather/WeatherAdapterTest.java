
package gr.tuc.tuclines.integration.weather;

import java.io.FileInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.weather.WeatherReport;

/**
 * Δοκιμαστικό πρόγραμμα ελέγχου ισοδυναμίας των adapters καιρού
 * ({@link MeteoSubAdapter} και {@link HnmsAdapter}).
 */
public class WeatherAdapterTest {

    /** Εκτελεί συγκριτικούς ελέγχους μεταξύ MeteoSub και HNMS για συγκεκριμένο χρονικό διάστημα. */
    public static void main(String[] args) throws Exception {

        Properties config = new Properties();

        try (FileInputStream in =
                new FileInputStream("config/app.properties")) {

            config.load(in);
        }

        NetDataManager gateway = new NetDataManager(
                config.getProperty("api.key"), 5, 3);

        Map<String, Port> ports = Map.of(
                "PIR", new Port("PIR", "Piraeus"),
                "HER", new Port("HER", "Heraklion"));

        WeatherService meteo =
                new MeteoSubAdapter(gateway, ports::get);

        WeatherService hnms =
                new HnmsAdapter(gateway, ports::get);

        LocalDateTime from =
                LocalDateTime.of(2026, 12, 2, 0, 0);

        LocalDateTime to = from.plusDays(1);

        List<WeatherReport> meteoReports =
                meteo.fetch(from, to);

        List<WeatherReport> hnmsReports =
                hnms.fetch(from, to);

        printReports("METEOSUB", meteoReports);
        printReports("HNMS", hnmsReports);

        check("MeteoSub received 2 reports",
                meteoReports.size() == 2);

        check("HNMS received 2 reports",
                hnmsReports.size() == 2);

        for (WeatherReport m : meteoReports) {

            WeatherReport h = hnmsReports.stream()
                    .filter(r -> r.getBulletinId()
                            .equals(m.getBulletinId()))
                    .findFirst()
                    .orElseThrow();

            check("Same data: " + m.getBulletinId(),

                    m.getPort() == h.getPort()

                    && m.getWindForceBf()
                            == h.getWindForceBf()

                    && m.getReceivedAt()
                            .equals(h.getReceivedAt())

                    && m.getValidFrom()
                            .equals(h.getValidFrom())

                    && m.getBanEndsAt()
                            .equals(h.getBanEndsAt())

                    && m.isSailingBan()
                            == h.isSailingBan());
        }

        check("MeteoSub empty day",
                meteo.fetch(from.minusDays(1), from)
                        .isEmpty());

        check("HNMS empty day",
                hnms.fetch(from.minusDays(1), from)
                        .isEmpty());

        System.out.println("-----------------------------");
        System.out.println("ALL WEATHER ADAPTER TESTS PASSED");
    }

    /** Εκτυπώνει συνοπτικά τα δελτία καιρού ενός παρόχου. */
    private static void printReports(
            String provider,
            List<WeatherReport> reports) {

        System.out.println("===== " + provider + " =====");

        for (WeatherReport r : reports) {

            System.out.println(
                    r.getBulletinId()
                    + " | " + r.getPort().getCode()
                    + " | " + r.getWindForceBf() + " Bf");
        }
    }

    /** Ελέγχει συνθήκη δοκιμής και τερματίζει με AssertionError σε αποτυχία. */
    private static void check(
            String name, boolean condition) {

        if (!condition) {
            throw new AssertionError("FAILED: " + name);
        }

        System.out.println("PASS: " + name);
    }
}
