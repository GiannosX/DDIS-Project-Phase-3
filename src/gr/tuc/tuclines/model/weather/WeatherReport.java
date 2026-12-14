package gr.tuc.tuclines.model.weather;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Port;

/**
 * «entity» WeatherReport — common internal bulletin, whatever the provider is
 * (MeteoSub Pro or EMY). The conversion is done in the adapters.
 */
public class WeatherReport {

    /** ADDITION (not in the diagram): bulletin_id / kodikos, to avoid duplicates and for supersedes. */
    private final String bulletinId;
    /** ADDITION (not in the diagram): valid_from / isxys_apo. A ban can be issued before it is valid. */
    private final LocalDateTime validFrom;

    private final Port port;
    private final LocalDateTime receivedAt;
    /** Wind force 0-12 Bf, or -1 when the bulletin is a ban without a forecast. */
    private final int windForceBf;
    private final boolean sailingBan;
    /** End of validity of the bulletin (valid_to). For a ban: the end of the ban. */
    private final LocalDateTime banEndsAt;

    public WeatherReport(String bulletinId, Port port, LocalDateTime receivedAt, LocalDateTime validFrom,
                         LocalDateTime banEndsAt, int windForceBf, boolean sailingBan) {
        this.bulletinId = Objects.requireNonNull(bulletinId, "bulletinId");
        this.port = Objects.requireNonNull(port, "port");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
        this.validFrom = Objects.requireNonNull(validFrom, "validFrom");
        this.banEndsAt = Objects.requireNonNull(banEndsAt, "banEndsAt");
        if (!banEndsAt.isAfter(validFrom)) {
            throw new IllegalArgumentException("valid_to <= valid_from in bulletin " + bulletinId);
        }
        if (!sailingBan && (windForceBf < 0 || windForceBf > 12)) {
            throw new IllegalArgumentException("Bft outside 0-12 in bulletin " + bulletinId);
        }
        this.windForceBf = sailingBan && windForceBf < 0 ? -1 : windForceBf;
        this.sailingBan = sailingBan;
    }

    /** Is the bulletin valid at time {@code at}? */
    public boolean isValidAt(LocalDateTime at) {
        return !at.isBefore(validFrom) && at.isBefore(banEndsAt);
    }

    /** Active sailing ban at time {@code at}. */
    public boolean isBanActiveAt(LocalDateTime at) {
        return sailingBan && isValidAt(at);
    }

    /** The forecast reaches or exceeds the limit (e.g. 8 Bf for a notification, 7 Bf for the Aradaina). */
    public boolean exceedsLimit(int beaufortLimit) {
        return !sailingBan && windForceBf >= beaufortLimit;
    }

    public String getBulletinId() { return bulletinId; }
    public Port getPort() { return port; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public LocalDateTime getValidFrom() { return validFrom; }
    public int getWindForceBf() { return windForceBf; }
    public boolean isSailingBan() { return sailingBan; }
    public LocalDateTime getBanEndsAt() { return banEndsAt; }
}
