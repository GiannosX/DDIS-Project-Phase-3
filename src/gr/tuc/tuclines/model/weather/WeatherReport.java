package gr.tuc.tuclines.model.weather;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Port;

/**
 * «entity» WeatherReport — κοινό εσωτερικό δελτίο, όποιος κι αν είναι ο πάροχος
 * (MeteoSub Pro ή ΕΜΥ). Η μετατροπή γίνεται στους adapters.
 */
public class WeatherReport {

    /** ΠΡΟΣΘΗΚΗ (όχι στο diagram): bulletin_id / kodikos, για αποφυγή διπλοτύπων και για το supersedes. */
    private final String bulletinId;
    /** ΠΡΟΣΘΗΚΗ (όχι στο diagram): valid_from / isxys_apo. Ένα απαγορευτικό μπορεί να εκδοθεί πριν ισχύσει. */
    private final LocalDateTime validFrom;

    private final Port port;
    private final LocalDateTime receivedAt;
    /** Ένταση ανέμου 0–12 Bf, ή -1 όταν το δελτίο είναι απαγορευτικό χωρίς πρόγνωση. */
    private final int windForceBf;
    private final boolean sailingBan;
    /** Λήξη ισχύος του δελτίου (valid_to). Για απαγορευτικό: η λήξη της απαγόρευσης. */
    private final LocalDateTime banEndsAt;

    public WeatherReport(String bulletinId, Port port, LocalDateTime receivedAt, LocalDateTime validFrom,
                         LocalDateTime banEndsAt, int windForceBf, boolean sailingBan) {
        this.bulletinId = Objects.requireNonNull(bulletinId, "bulletinId");
        this.port = Objects.requireNonNull(port, "port");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
        this.validFrom = Objects.requireNonNull(validFrom, "validFrom");
        this.banEndsAt = Objects.requireNonNull(banEndsAt, "banEndsAt");
        if (!banEndsAt.isAfter(validFrom)) {
            throw new IllegalArgumentException("valid_to ≤ valid_from στο δελτίο " + bulletinId);
        }
        if (!sailingBan && (windForceBf < 0 || windForceBf > 12)) {
            throw new IllegalArgumentException("Bft εκτός 0–12 στο δελτίο " + bulletinId);
        }
        this.windForceBf = sailingBan && windForceBf < 0 ? -1 : windForceBf;
        this.sailingBan = sailingBan;
    }

    /** Ισχύει το δελτίο τη στιγμή {@code at}; */
    public boolean isValidAt(LocalDateTime at) {
        return !at.isBefore(validFrom) && at.isBefore(banEndsAt);
    }

    /** Ενεργό απαγορευτικό απόπλου τη στιγμή {@code at}. */
    public boolean isBanActiveAt(LocalDateTime at) {
        return sailingBan && isValidAt(at);
    }

    /** Η πρόγνωση φτάνει ή ξεπερνά το όριο (π.χ. 8 Bf για ειδοποίηση, 7 Bf για την Αράδαινα). */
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
