package gr.tuc.tuclines.model.schedule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Port;

/** «entity» Route — απευθείας γραμμή μεταξύ δύο λιμανιών (GRAMMES.DAT). */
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
            throw new IllegalArgumentException("Αναχώρηση και άφιξη στο ίδιο λιμάνι");
        }
        setDurationMinutes(durationMinutes);
    }

    /** Ο ναύλος για κατηγορία και περίοδο. */
    public Fare findFare(FareCategory category, Season season) {
        return fares.stream()
                .filter(f -> f.appliesTo(category, season))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Δεν υπάρχει ναύλος " + category + "/" + season + " για τη γραμμή " + code()));
    }

    /** Προσθέτει ή αντικαθιστά τον ναύλο της ίδιας κατηγορίας και περιόδου. */
    public void setFare(Fare fare) {
        fares.removeIf(f -> f.appliesTo(fare.getCategory(), fare.getSeason()));
        fares.add(fare);
    }

    /** Π.χ. "CHQ-PIR", όπως το πεδίο route του Agency Service. */
    public String code() {
        return departurePort.getCode() + "-" + arrivalPort.getCode();
    }

    public Port getDeparturePort() { return departurePort; }
    public Port getArrivalPort() { return arrivalPort; }
    public int getDurationMinutes() { return durationMinutes; }
    public List<Fare> getFares() { return Collections.unmodifiableList(fares); }

    public final void setDurationMinutes(int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("Η διάρκεια πρέπει να είναι θετική");
        }
        this.durationMinutes = durationMinutes;
    }

    @Override
    public String toString() {
        return code();
    }
}
