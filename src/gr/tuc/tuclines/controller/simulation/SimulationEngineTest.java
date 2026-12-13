
package gr.tuc.tuclines.controller.simulation;

import java.time.LocalDateTime;

public class SimulationEngineTest {

    public static void main(String[] args) {

        SimulationEngine engine = new SimulationEngine();

        LocalDateTime from =
                LocalDateTime.of(2026, 7, 1, 8, 0);

        LocalDateTime to =
                LocalDateTime.of(2026, 7, 1, 13, 0);

        engine.start(from, to);

        engine.runToEnd();

        System.out.println("Final clock time: "
                + SimulationClock.getInstance().now());
    }
}
