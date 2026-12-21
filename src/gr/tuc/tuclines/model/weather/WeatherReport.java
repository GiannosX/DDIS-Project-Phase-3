package gr.tuc.tuclines.model.weather;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Port;

/**
 * «entity» WeatherReport — κοινό εσωτερικό δελτίο καιρού, ανεξάρτητα από τον πάροχο
 * (MeteoSub Pro ή EMY). Η μετατροπή γίνεται στους adapters.
 */
public class WeatherReport {

    /** ΠΡΟΣΘΗΚΗ (δεν υπάρχει στο διάγραμμα): bulletin_id / kodikos, για αποφυγή διπλοτύπων και για αντικατάσταση (supersedes). */
    private final String bulletinId;
    /** ΠΡΟΣΘΗΚΗ (δεν υπάρχει στο διάγραμμα): valid_from / isxys_apo. Ένα απαγορευτικό μπορεί να εκδοθεί πριν αρχίσει να ισχύει. */
    private final LocalDateTime validFrom;

    private final Port port;
    private final LocalDateTime receivedAt;
    /** Ένταση ανέμου 0-12 Bf, ή -1 όταν το δελτίο είναι απαγορευτικό χωρίς πρόγνωση. */
    private final int windForceBf;
    private final boolean sailingBan;
    /** Λήξη ισχύος του δελτίου (valid_to). Για απαγορευτικό: η λήξη του απαγορευτικού. */
    private final LocalDateTime banEndsAt;

    /** Δημιουργεί δελτίο καιρού επικυρώνοντας το διάστημα ισχύος και την κλίμακα Beaufort. */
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

    /** Ελέγχει αν το δελτίο ισχύει τη χρονική στιγμή {@code at}. */
    public boolean isValidAt(LocalDateTime at) {
        return !at.isBefore(validFrom) && at.isBefore(banEndsAt);
    }

    /** Ελέγχει αν υπάρχει ενεργό απαγορευτικό απόπλου τη χρονική στιγμή {@code at}. */
    public boolean isBanActiveAt(LocalDateTime at) {
        return sailingBan && isValidAt(at);
    }

    /** Ελέγχει αν η πρόγνωση φτάνει ή υπερβαίνει το όριο (π.χ. 8 Bf για ειδοποίηση, 7 Bf για το Αράδαινα). */
    public boolean exceedsLimit(int beaufortLimit) {
        return !sailingBan && windForceBf >= beaufortLimit;
    }

    // Getters
    public String getBulletinId() { return bulletinId; }
    public Port getPort() { return port; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public LocalDateTime getValidFrom() { return validFrom; }
    public int getWindForceBf() { return windForceBf; }
    public boolean isSailingBan() { return sailingBan; }
    public LocalDateTime getBanEndsAt() { return banEndsAt; }
}
