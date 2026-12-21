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
    /** Up to here the agency requests and the weather bulletins were fetched. null: from the start. */
    private final LocalDateTime agencyFetchedUntil;
    private final LocalDateTime weatherFetchedUntil;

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

    public LocalDateTime getCurrentTime() { return currentTime; }
    public LocalDateTime getSimulationEnd() { return simulationEnd; }
    public LocalDateTime getAgencyFetchedUntil() { return agencyFetchedUntil; }
    public LocalDateTime getWeatherFetchedUntil() { return weatherFetchedUntil; }
}
