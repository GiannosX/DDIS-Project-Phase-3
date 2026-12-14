package gr.tuc.tuclines.model.agency;

import java.time.LocalDateTime;

/** One request of the Agency Service (RESERVE, ISSUE, CANCEL, SETTLEMENT), after parsing. */
public class AgencyRequest {

    public enum Type { RESERVE, ISSUE, CANCEL, SETTLEMENT }

    private final String requestId;
    private final Type type;
    private final String agencyCode;
    private final String agencyRef;
    private final LocalDateTime createdAt;
    // TODO: sailingId, accommodations, vehicles, passengers, amount ... (guide §3.2)

    public AgencyRequest(String requestId, Type type, String agencyCode, String agencyRef, LocalDateTime createdAt) {
        this.requestId = requestId;
        this.type = type;
        this.agencyCode = agencyCode;
        this.agencyRef = agencyRef;
        this.createdAt = createdAt;
    }

    public String getRequestId() { return requestId; }
    public Type getType() { return type; }
    public String getAgencyCode() { return agencyCode; }
    public String getAgencyRef() { return agencyRef; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
