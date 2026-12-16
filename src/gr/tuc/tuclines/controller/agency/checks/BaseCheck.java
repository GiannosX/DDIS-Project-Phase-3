package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/**
 * [Lab 8 — Chain of Responsibility] Like {@code checks.BaseCheck}: every link keeps the next one
 * and implements only {@link #apply(AgencyRequest)} and {@link #failMessage()}. If a check fails,
 * {@link #handle(AgencyRequest)} throws {@link IllegalStateException} and the next links do not run.
 */
public abstract class BaseCheck implements RequestCheck {

    private RequestCheck next;

    @Override
    public void setNext(RequestCheck next) {
        this.next = next;
    }

    @Override
    public void handle(AgencyRequest request) {
        if (!apply(request)) {
            throw new IllegalStateException(failMessage());
        }
        if (next != null) {
            next.handle(request);
        }
    }

    /** @return {@code true} if the check passed, {@code false} if it failed (Lab 8, Step 3-4) */
    protected abstract boolean apply(AgencyRequest request);

    /**
     * @return the reason of the rejection when {@link #apply(AgencyRequest)} returns {@code false}.
     *         The links keep the reason of their last failed check, because it goes back to the
     *         agency in the result (e.g. "requested 3, available 1").
     */
    protected abstract String failMessage();
}
