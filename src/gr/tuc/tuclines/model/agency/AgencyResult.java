package gr.tuc.tuclines.model.agency;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** Το αποτέλεσμα ενός αιτήματος για το postResults: ACCEPTED, ή REJECTED με αιτιολογία (οδηγός §3.3). */
public class AgencyResult {

    /** Κατάσταση αποτελέσματος αιτήματος πρακτορείου. */
    public enum Status { ACCEPTED, REJECTED }

    /** Ανάθεση θέσης ή καμπίνας για έναν επιβάτη σε αποτέλεσμα ISSUE (οδηγός §3.3). */
    public static final class SeatAssignment {
        private final int passengerIndex;
        private final String seat;

        public SeatAssignment(int passengerIndex, String seat) {
            this.passengerIndex = passengerIndex;
            this.seat = seat;
        }

        public int getPassengerIndex() { return passengerIndex; }
        public String getSeat() { return seat; }
    }

    private final String requestId;
    private final Status status;
    private final String reason;
    private final LocalDateTime processedAt;

    // Προαιρετικά πεδία (οδηγός §3.3)
    private final String bookingCode;
    private final Double netAmount;
    private final Double walletBalance;
    private final List<SeatAssignment> assignments;

    public AgencyResult(String requestId, Status status, String reason, LocalDateTime processedAt) {
        this(requestId, status, reason, processedAt, null, null, null, null);
    }

    public AgencyResult(String requestId, Status status, String reason, LocalDateTime processedAt,
                        String bookingCode, Double netAmount, Double walletBalance,
                        List<SeatAssignment> assignments) {
        if (status == Status.REJECTED && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("A rejection needs a reason");
        }
        this.requestId = requestId;
        this.status = status;
        this.reason = reason;
        this.processedAt = processedAt;
        this.bookingCode = bookingCode;
        this.netAmount = netAmount;
        this.walletBalance = walletBalance;
        this.assignments = assignments == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(assignments);
    }

    /** Δημιουργεί αποτέλεσμα αποδοχής (ACCEPTED) με τα προαιρετικά οικονομικά στοιχεία και αναθέσεις θέσεων. */
    public static AgencyResult accepted(String requestId, LocalDateTime processedAt,
                                        String bookingCode, Double netAmount, Double walletBalance,
                                        List<SeatAssignment> assignments) {
        return new AgencyResult(requestId, Status.ACCEPTED, null, processedAt,
                bookingCode, netAmount, walletBalance, assignments);
    }

    /** Δημιουργεί αποτέλεσμα απόρριψης (REJECTED) με ασφαλή αιτιολογία. */
    public static AgencyResult rejected(String requestId, String reason, LocalDateTime processedAt) {
        String safeReason = (reason == null || reason.isBlank()) ? "Invalid request" : reason;
        return new AgencyResult(requestId, Status.REJECTED, safeReason, processedAt);
    }

    // Getters αποτελέσματος
    public String getRequestId() { return requestId; }
    public Status getStatus() { return status; }
    public String getReason() { return reason; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public String getBookingCode() { return bookingCode; }
    public Double getNetAmount() { return netAmount; }
    public Double getWalletBalance() { return walletBalance; }
    public List<SeatAssignment> getAssignments() { return assignments; }

    @Override
    public String toString() {
        return requestId + " -> " + status + (reason != null ? " (" + reason + ")" : "");
    }
}
