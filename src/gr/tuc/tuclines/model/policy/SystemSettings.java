package gr.tuc.tuclines.model.policy;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * «entity» SystemSettings — where the system was when it was stored: the time of its clock and the
 * end of the simulation that it suggests. The limits of the {@link OperatingPolicy} are stored with them.
 */
public class SystemSettings {

    private final LocalDateTime currentTime;
    private final LocalDateTime simulationEnd;

    public SystemSettings(LocalDateTime currentTime, LocalDateTime simulationEnd) {
        this.currentTime = Objects.requireNonNull(currentTime, "currentTime");
        this.simulationEnd = Objects.requireNonNull(simulationEnd, "simulationEnd");
    }

    public LocalDateTime getCurrentTime() { return currentTime; }
    public LocalDateTime getSimulationEnd() { return simulationEnd; }
}
