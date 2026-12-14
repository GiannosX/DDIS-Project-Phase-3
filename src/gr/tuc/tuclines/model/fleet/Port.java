package gr.tuc.tuclines.model.fleet;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.weather.WeatherReport;

/** «entity» Port — port (LIMENES.DAT). The code is used by all the services. */
public class Port {

    private final String code;
    private String name;

    /** Port 1 — concerns — 0..* WeatherReport */
    private final List<WeatherReport> weatherReports = new ArrayList<>();

    public Port(String code, String name) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("A port code is required");
        }
        this.code = code;
        this.name = Objects.requireNonNull(name, "name");
    }

    /** Is there an active sailing ban at time {@code at}? (BR-05) */
    public boolean hasSailingBan(LocalDateTime at) {
        return weatherReports.stream().anyMatch(r -> r.isBanActiveAt(at));
    }

    /** The ban that is valid at time {@code at} and ends last, or null. */
    public LocalDateTime sailingBanEndsAt(LocalDateTime at) {
        return weatherReports.stream()
                .filter(r -> r.isBanActiveAt(at))
                .map(WeatherReport::getBanEndsAt)
                .max(LocalDateTime::compareTo)
                .orElse(null);
    }

    /** The highest wind forecast valid at time {@code at}, or -1. */
    public int maxForecastBf(LocalDateTime at) {
        return weatherReports.stream()
                .filter(r -> !r.isSailingBan() && r.isValidAt(at))
                .mapToInt(WeatherReport::getWindForceBf)
                .max()
                .orElse(-1);
    }

    /** Adds a bulletin. If the same bulletinId already exists, it is ignored. */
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

    /** For supersedes: the new bulletin replaces the old one. */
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
