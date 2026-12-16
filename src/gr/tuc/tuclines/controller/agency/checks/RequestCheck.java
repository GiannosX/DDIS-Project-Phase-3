package gr.tuc.tuclines.controller.agency.checks;

import gr.tuc.tuclines.model.agency.AgencyRequest;

/**
 * [Lab 8 — Chain of Responsibility] Handler, like {@code checks.TransferCheck}: a link of the chain
 * of checks of an agency request. The common code of the links is in {@link BaseCheck}.
 */
public interface RequestCheck {

    /** Sets the next link of the chain (Lab 8, Step 3 and 5a). */
    void setNext(RequestCheck next);

    /** Runs the check and passes the request to the next link; throws if a check fails. */
    void handle(AgencyRequest request) throws IllegalStateException;
}
