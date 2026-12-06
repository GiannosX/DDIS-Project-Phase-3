package gr.tuc.tuclines.model.agency;

import java.time.LocalDateTime;

/** The result of one request, for postResults: ACCEPTED, or REJECTED with a reason. */
public class AgencyResult {

    public enum Status { ACCEPTED, REJECTED }

    private final String requestId;
    private final Status status;
    private final String reason;
    private final LocalDateTime processedAt;
    // TODO: bookingCode, netAmount, walletBalance, assignments (guide §3.3)

    public AgencyResult(String requestId, Status status, String reason, LocalDateTime processedAt) {
        if (status == Status.REJECTED && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("A rejection needs a reason");
        }
        this.requestId = requestId;
        this.status = status;
        this.reason = reason;
        this.processedAt = processedAt;
    }

    public String getRequestId() { return requestId; }
    public Status getStatus() { return status; }
    public String getReason() { return reason; }
    public LocalDateTime getProcessedAt() { return processedAt; }
}
