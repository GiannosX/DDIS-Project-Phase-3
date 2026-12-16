package gr.tuc.tuclines.controller.operations;

/**
 * [Lab 10 — Command] Like {@code lab.com_obs.calc.Command}: one change of the administrator
 * (ship, capacity, fare, departure time) with all the data it needs, so that it can be undone.
 * The Invoker is the {@link ScheduleController}, which keeps the executed commands in its history.
 */
public interface AdminCommand {

    /** Makes the change. Throws IllegalStateException / IllegalArgumentException with the reason if it is not allowed. */
    void execute();

    /** Puts back the value from before {@link #execute()}. Throws IllegalStateException if that is no longer allowed. */
    void undo();
}
