package gr.tuc.tuclines.model.schedule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Port;

/** «entity» Route — απευθείας ακτοπλοϊκή γραμμή μεταξύ δύο λιμανιών (GRAMMES.DAT). */
public class Route {

    /** Συσχέτιση: Route 0..* — αναχωρεί από — 1 Port */
    private final Port departurePort;
    /** Συσχέτιση: Route 0..* — φτάνει σε — 1 Port */
    private final Port arrivalPort;
    private int durationMinutes;

    /** Συσχέτιση: Fare 0..* — ισχύει για — 1 Route */
    private final List<Fare> fares = new ArrayList<>();

    /** Δημιουργεί ακτοπλοϊκή γραμμή με λιμάνι αναχώρησης, άφιξης και διάρκεια σε λεπτά. */
    public Route(Port departurePort, Port arrivalPort, int durationMinutes) {
        this.departurePort = Objects.requireNonNull(departurePort, "departurePort");
        this.arrivalPort = Objects.requireNonNull(arrivalPort, "arrivalPort");
        if (departurePort == arrivalPort) {
            throw new IllegalArgumentException("Departure and arrival at the same port");
        }
        setDurationMinutes(durationMinutes);
    }

    /** Επιστρέφει τον ναύλο για συγκεκριμένη κατηγορία και περίοδο. */
    public Fare findFare(FareCategory category, Season season) {
        return fares.stream()
                .filter(f -> f.appliesTo(category, season))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No fare " + category + "/" + season + " for route " + code()));
    }

    /** Προσθέτει ή αντικαθιστά τον ναύλο της ίδιας κατηγορίας και περιόδου. */
    public void setFare(Fare fare) {
        fares.removeIf(f -> f.appliesTo(fare.getCategory(), fare.getSeason()));
        fares.add(fare);
    }

    /** Αφαιρεί τον ναύλο μιας κατηγορίας και περιόδου (χρησιμοποιείται για αναίρεση νέου ναύλου, FR-ADM-06). */
    public void removeFare(FareCategory category, Season season) {
        fares.removeIf(f -> f.appliesTo(category, season));
    }

    /** Π.χ. "CHQ-PIR", όπως το πεδίο route του Agency Service. */
    public String code() {
        return departurePort.getCode() + "-" + arrivalPort.getCode();
    }

    // Getters και setters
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
