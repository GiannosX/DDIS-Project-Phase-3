package gr.tuc.tuclines.model.policy;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * «entity» SystemSettings — η κατάσταση χρόνου του συστήματος κατά την αποθήκευση: η ώρα του ρολογιού του
 * και η προτεινόμενη λήξη της προσομοίωσης. Τα όρια της {@link OperatingPolicy} αποθηκεύονται μαζί τους.
 */
public class SystemSettings {

    private final LocalDateTime currentTime;
    private final LocalDateTime simulationEnd;
    /** Μέχρι πότε έχουν ανακτηθεί τα αιτήματα πρακτορείων και τα δελτία καιρού. null: από την αρχή. */
    private final LocalDateTime agencyFetchedUntil;
    private final LocalDateTime weatherFetchedUntil;

    /** Δημιουργεί αντικείμενο ρυθμίσεων συστήματος με την τρέχουσα ώρα και τη λήξη προσομοίωσης. */
    public SystemSettings(LocalDateTime currentTime, LocalDateTime simulationEnd) {
        this(currentTime, simulationEnd, null, null);
    }

    public SystemSettings(LocalDateTime currentTime, LocalDateTime simulationEnd,
                          LocalDateTime agencyFetchedUntil, LocalDateTime weatherFetchedUntil) {
        this.currentTime = Objects.requireNonNull(currentTime, "currentTime");
        this.simulationEnd = Objects.requireNonNull(simulationEnd, "simulationEnd");
        this.agencyFetchedUntil = agencyFetchedUntil;
        this.weatherFetchedUntil = weatherFetchedUntil;
    }

    // Getters

    public LocalDateTime getCurrentTime() { return currentTime; }
    public LocalDateTime getSimulationEnd() { return simulationEnd; }
    public LocalDateTime getAgencyFetchedUntil() { return agencyFetchedUntil; }
    public LocalDateTime getWeatherFetchedUntil() { return weatherFetchedUntil; }
}
