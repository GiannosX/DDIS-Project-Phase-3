package gr.tuc.tuclines.model.policy;

/**
 * «entity» OperatingPolicy — the limits the administrator sets without changing code
 * (FR-ADM-04, FR-ADM-09). One shared setting for the whole system: Singleton.
 */
public final class OperatingPolicy {

    private static final OperatingPolicy INSTANCE = new OperatingPolicy();

    /** Minutes: delay >= limit -> automatic cancellation of the sailing (BR-05, FR-OPS-03). */
    private int cancelDelayLimit = 180;
    /** Minutes: delay >= limit -> the customer may cancel with 100% + fee (BR-05, FR-PAY-04). */
    private int freeCancelDelayLimit = 90;
    /** Bf: forecast >= limit -> "possible disruption" notification (BR-05, FR-OPS-05). */
    private int warningBeaufortLimit = 8;
    /** Minutes: temporary hold of a customer's seats (FR-BK-05). */
    private int holdDuration = 15;
    /** Priority policy for agency requests (BR-06), e.g. "FIFO". */
    private String agencyPriority = "FIFO";

    private OperatingPolicy() {
    }

    public static OperatingPolicy getInstance() {
        return INSTANCE;
    }

    public synchronized void update(int cancelDelayLimit, int freeCancelDelayLimit,
                                    int warningBeaufortLimit, int holdDuration, String agencyPriority) {
        if (cancelDelayLimit <= 0 || freeCancelDelayLimit <= 0 || holdDuration <= 0) {
            throw new IllegalArgumentException("Time limits must be positive");
        }
        if (freeCancelDelayLimit > cancelDelayLimit) {
            throw new IllegalArgumentException("The free cancellation limit cannot exceed the cancellation limit");
        }
        if (warningBeaufortLimit < 0 || warningBeaufortLimit > 12) {
            throw new IllegalArgumentException("The Beaufort scale is 0-12");
        }
        if (agencyPriority == null || agencyPriority.isBlank()) {
            throw new IllegalArgumentException("A priority policy is required");
        }
        this.cancelDelayLimit = cancelDelayLimit;
        this.freeCancelDelayLimit = freeCancelDelayLimit;
        this.warningBeaufortLimit = warningBeaufortLimit;
        this.holdDuration = holdDuration;
        this.agencyPriority = agencyPriority;
    }

    public synchronized int getCancelDelayLimit() { return cancelDelayLimit; }
    public synchronized int getFreeCancelDelayLimit() { return freeCancelDelayLimit; }
    public synchronized int getWarningBeaufortLimit() { return warningBeaufortLimit; }
    public synchronized int getHoldDuration() { return holdDuration; }
    public synchronized String getAgencyPriority() { return agencyPriority; }
}
