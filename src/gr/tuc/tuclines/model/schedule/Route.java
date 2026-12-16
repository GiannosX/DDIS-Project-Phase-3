package gr.tuc.tuclines.model.schedule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Port;

/** «entity» Route — direct line between two ports (GRAMMES.DAT). */
public class Route {

    /** Route 0..* — departs from — 1 Port */
    private final Port departurePort;
    /** Route 0..* — arrives at — 1 Port */
    private final Port arrivalPort;
    private int durationMinutes;

    /** Fare 0..* — applies to — 1 Route */
    private final List<Fare> fares = new ArrayList<>();

    public Route(Port departurePort, Port arrivalPort, int durationMinutes) {
        this.departurePort = Objects.requireNonNull(departurePort, "departurePort");
        this.arrivalPort = Objects.requireNonNull(arrivalPort, "arrivalPort");
        if (departurePort == arrivalPort) {
            throw new IllegalArgumentException("Departure and arrival at the same port");
        }
        setDurationMinutes(durationMinutes);
    }

    /** The fare for a category and season. */
    public Fare findFare(FareCategory category, Season season) {
        return fares.stream()
                .filter(f -> f.appliesTo(category, season))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No fare " + category + "/" + season + " for route " + code()));
    }

    /** Adds or replaces the fare of the same category and season. */
    public void setFare(Fare fare) {
        fares.removeIf(f -> f.appliesTo(fare.getCategory(), fare.getSeason()));
        fares.add(fare);
    }

    /** Removes the fare of a category and season (used to undo a new fare, FR-ADM-06). */
    public void removeFare(FareCategory category, Season season) {
        fares.removeIf(f -> f.appliesTo(category, season));
    }

    /** E.g. "CHQ-PIR", like the route field of the Agency Service. */
    public String code() {
        return departurePort.getCode() + "-" + arrivalPort.getCode();
    }

    public Port getDeparturePort() { return departurePort; }
    public Port getArrivalPort() { return arrivalPort; }
    public int getDurationMinutes() { return durationMinutes; }
    public List<Fare> getFares() { return Collections.unmodifiableList(fares); }

    public final void setDurationMinutes(int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("The duration must be positive");
        }
        this.durationMinutes = durationMinutes;
    }

    @Override
    public String toString() {
        return code();
    }
}
