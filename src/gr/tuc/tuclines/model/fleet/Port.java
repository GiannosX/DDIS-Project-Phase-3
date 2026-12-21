package gr.tuc.tuclines.model.fleet;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.weather.WeatherReport;

/** «entity» Port — λιμάνι (LIMENES.DAT). Ο κωδικός του χρησιμοποιείται από όλες τις υπηρεσίες. */
public class Port {

    private final String code;
    private String name;

    /** Συσχέτιση: Port 1 — αφορά — 0..* WeatherReport */
    private final List<WeatherReport> weatherReports = new ArrayList<>();

    /** Δημιουργεί λιμάνι με υποχρεωτικό κωδικό και όνομα. */
    public Port(String code, String name) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("A port code is required");
        }
        this.code = code;
        this.name = Objects.requireNonNull(name, "name");
    }

    /** Ελέγχει αν υπάρχει ενεργό απαγορευτικό απόπλου τη χρονική στιγμή {@code at} (BR-05). */
    public boolean hasSailingBan(LocalDateTime at) {
        return weatherReports.stream().anyMatch(r -> r.isBanActiveAt(at));
    }

    /** Επιστρέφει τη λήξη του απαγορευτικού που ισχύει τη στιγμή {@code at} και λήγει τελευταίο, ή null. */
    public LocalDateTime sailingBanEndsAt(LocalDateTime at) {
        return weatherReports.stream()
                .filter(r -> r.isBanActiveAt(at))
                .map(WeatherReport::getBanEndsAt)
                .max(LocalDateTime::compareTo)
                .orElse(null);
    }

    /** Επιστρέφει την υψηλότερη πρόγνωση ανέμου (σε Bf) που ισχύει τη στιγμή {@code at}, ή -1. */
    public int maxForecastBf(LocalDateTime at) {
        return weatherReports.stream()
                .filter(r -> !r.isSailingBan() && r.isValidAt(at))
                .mapToInt(WeatherReport::getWindForceBf)
                .max()
                .orElse(-1);
    }

    /** Προσθέτει ένα δελτίο καιρού. Αν υπάρχει ήδη το ίδιο bulletinId, αγνοείται. */
    public boolean addWeatherReport(WeatherReport report) {
        if (report.getPort() != this) {
            throw new IllegalArgumentException("The bulletin concerns another port");
        }
        boolean seen = weatherReports.stream().anyMatch(r -> r.getBulletinId().equals(report.getBulletinId()));
        if (seen) {
            return false;
        }
        weatherReports.add(report);
        return true;
    }

    /** Για αντικατάσταση (supersedes): το νέο δελτίο αντικαθιστά το παλαιότερο. */
    public boolean removeWeatherReport(String bulletinId) {
        return weatherReports.removeIf(r -> r.getBulletinId().equals(bulletinId));
    }

    // Getters και setters
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public List<WeatherReport> getWeatherReports() { return Collections.unmodifiableList(weatherReports); }

    @Override
    public String toString() {
        return code + " (" + name + ")";
    }
}
