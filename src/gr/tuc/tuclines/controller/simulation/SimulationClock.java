
package gr.tuc.tuclines.controller.simulation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Singleton Design Pattern
 * Διαχειρίζεται τον προσομοιωμένο χρόνο του συστήματος.
 */
public final class SimulationClock {

    private static final SimulationClock INSTANCE =
            new SimulationClock();

    private LocalDateTime now =
            LocalDateTime.now().withNano(0);

    private SimulationClock() {
    }

    /** Επιστρέφει το μοναδικό στιγμιότυπο (Singleton) του ρολογιού προσομοίωσης. */
    public static SimulationClock getInstance() {
        return INSTANCE;
    }

    /** Επιστρέφει την τρέχουσα προσομοιωμένη ώρα. */
    public synchronized LocalDateTime now() {
        return now;
    }

    /** Ορίζει την τρέχουσα προσομοιωμένη ώρα. */
    public synchronized void set(LocalDateTime time) {
        this.now = Objects.requireNonNull(time);
    }

    /** Προωθεί το ρολόι κατά το χρονικό διάστημα {@code step} και επιστρέφει τη νέα ώρα. */
    public synchronized LocalDateTime advance(Duration step) {
        now = now.plus(step);
        return now;
    }
}
