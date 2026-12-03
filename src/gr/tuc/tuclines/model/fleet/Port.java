package gr.tuc.tuclines.model.fleet;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.weather.WeatherReport;

/** «entity» Port — λιμάνι (LIMENES.DAT). Ο κωδικός χρησιμοποιείται σε όλες τις υπηρεσίες. */
public class Port {

    private final String code;
    private String name;

    /** Port 1 — concerns — 0..* WeatherReport */
    private final List<WeatherReport> weatherReports = new ArrayList<>();

    public Port(String code, String name) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Απαιτείται κωδικός λιμανιού");
        }
        this.code = code;
        this.name = Objects.requireNonNull(name, "name");
    }

    /** Υπάρχει ενεργό απαγορευτικό απόπλου τη στιγμή {@code at}; (BR-05) */
    public boolean hasSailingBan(LocalDateTime at) {
        return weatherReports.stream().anyMatch(r -> r.isBanActiveAt(at));
    }

    /** Το απαγορευτικό που ισχύει τη στιγμή {@code at} και λήγει τελευταίο, ή null. */
    public LocalDateTime sailingBanEndsAt(LocalDateTime at) {
        return weatherReports.stream()
                .filter(r -> r.isBanActiveAt(at))
                .map(WeatherReport::getBanEndsAt)
                .max(LocalDateTime::compareTo)
                .orElse(null);
    }

    /** Η μέγιστη πρόγνωση ανέμου που ισχύει τη στιγμή {@code at}, ή -1. */
    public int maxForecastBf(LocalDateTime at) {
        return weatherReports.stream()
                .filter(r -> !r.isSailingBan() && r.isValidAt(at))
                .mapToInt(WeatherReport::getWindForceBf)
                .max()
                .orElse(-1);
    }

    /** Προσθέτει δελτίο. Αν το ίδιο bulletinId υπάρχει ήδη, αγνοείται. */
    public boolean addWeatherReport(WeatherReport report) {
        if (report.getPort() != this) {
            throw new IllegalArgumentException("Το δελτίο αφορά άλλο λιμάνι");
        }
        boolean seen = weatherReports.stream().anyMatch(r -> r.getBulletinId().equals(report.getBulletinId()));
        if (seen) {
            return false;
        }
        weatherReports.add(report);
        return true;
    }

    /** Για το supersedes: το νέο δελτίο ακυρώνει το παλιό. */
    public boolean removeWeatherReport(String bulletinId) {
        return weatherReports.removeIf(r -> r.getBulletinId().equals(bulletinId));
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public List<WeatherReport> getWeatherReports() { return Collections.unmodifiableList(weatherReports); }

    @Override
    public String toString() {
        return code + " (" + name + ")";
    }
}
