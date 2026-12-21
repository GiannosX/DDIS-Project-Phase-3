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

    /** Δημιουργεί αντικείμενο ρυθμίσεων συστήματος με την τρέχουσα ώρα και τη λήξη προσομοίωσης. */
    public SystemSettings(LocalDateTime currentTime, LocalDateTime simulationEnd) {
        this.currentTime = Objects.requireNonNull(currentTime, "currentTime");
        this.simulationEnd = Objects.requireNonNull(simulationEnd, "simulationEnd");
    }

    // Getters

    public LocalDateTime getCurrentTime() { return currentTime; }
    public LocalDateTime getSimulationEnd() { return simulationEnd; }
}
