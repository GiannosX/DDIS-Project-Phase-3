
package gr.tuc.tuclines.controller.operations;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.weather.WeatherReport;

/**
 * Εφαρμογή των κανόνων καιρού.
 * FR-OPS-02..05, FR-ADM-09, BR-05.
 */
public class WeatherPolicyEngine {

    private final OperatingPolicy policy =
            OperatingPolicy.getInstance();

    // Ώρα αναχώρησης πριν από την καθυστέρηση.

    private final Map<Sailing, LocalDateTime> departureBeforeDelay =
            new HashMap<>();

    // Αποφυγή επαναλαμβανόμενων προειδοποιήσεων.

    private final Map<Sailing, List<String>> sentWarnings =
            new HashMap<>();

    /**
     * Αποτέλεσμα αξιολόγησης για το SimulationEngine.
     */
    public static final class Result {

        private final boolean cancelledNow;
        private final boolean sailingChanged;
        private final boolean warning;
        private final boolean freeCancellationAllowed;

        public Result(
                boolean cancelledNow,
                boolean sailingChanged,
                boolean warning,
                boolean freeCancellationAllowed) {

            this.cancelledNow = cancelledNow;
            this.sailingChanged = sailingChanged;
            this.warning = warning;
            this.freeCancellationAllowed =
                    freeCancellationAllowed;
        }

        // Getters, equals, hashCode και toString του αποτελέσματος

        public boolean cancelledNow() {

            return cancelledNow;
        }

        public boolean sailingChanged() {

            return sailingChanged;
        }

        public boolean warning() {

            return warning;
        }

        public boolean freeCancellationAllowed() {

            return freeCancellationAllowed;
        }

        @Override
        public boolean equals(Object obj) {

            if (this == obj) {
                return true;
            }

            if (!(obj instanceof Result)) {
                return false;
            }

            Result other = (Result) obj;

            return cancelledNow == other.cancelledNow
                    && sailingChanged == other.sailingChanged
                    && warning == other.warning
                    && freeCancellationAllowed
                            == other.freeCancellationAllowed;
        }

        @Override
        public int hashCode() {

            return Objects.hash(
                    cancelledNow,
                    sailingChanged,
                    warning,
                    freeCancellationAllowed);
        }

        @Override
        public String toString() {

            return "Result[cancelledNow=" + cancelledNow
                    + ", sailingChanged=" + sailingChanged
                    + ", warning=" + warning
                    + ", freeCancellationAllowed="
                    + freeCancellationAllowed + "]";
        }
    }

    /**
     * Αξιολόγηση δρομολογίου στον εικονικό χρόνο.
     */
    public Result evaluate(
            Sailing sailing,
            LocalDateTime now) {

        Objects.requireNonNull(sailing);
        Objects.requireNonNull(now);

        SailingStatus previousStatus =
                sailing.getStatus();

        LocalDateTime previousDeparture =
                sailing.getEstimatedDeparture();

        // Δεν επηρεάζονται ολοκληρωμένα, ακυρωμένα
        // ή ήδη αναχωρημένα δρομολόγια.

        if (!sailing.isPreDeparture()
                && previousStatus != SailingStatus.DELAYED) {

            clearSailingData(sailing);

            return new Result(
                    false, false, false, false);
        }

        Port departurePort =
                sailing.getRoute().getDeparturePort();

        Port arrivalPort =
                sailing.getRoute().getArrivalPort();

        // FR-OPS-02 και FR-OPS-03:
        // Έλεγχος απαγορευτικού και καθυστέρησης.

        boolean cancelled = applySailingBan(
                sailing,
                departurePort,
                now,
                previousStatus,
                previousDeparture);

        if (cancelled) {

            return new Result(
                    true, true, false, false);
        }

        // Συλλογή προγνώσεων στα δύο λιμάνια.

        List<WeatherReport> forecasts =
                new ArrayList<>();

        addForecasts(
                forecasts,
                departurePort,
                sailing.getEstimatedDeparture(),
                now);

        addForecasts(
                forecasts,
                arrivalPort,
                sailing.getEstimatedArrival(),
                now);

        // FR-OPS-04: Ειδικό όριο μποφόρ πλοίου.

        if (exceedsShipLimit(sailing, forecasts)) {

            cancelSailing(sailing);

            return new Result(
                    true, true, false, false);
        }

        // FR-OPS-05: Προειδοποιήσεις καιρού.

        boolean warning =
                checkWarnings(sailing, forecasts);

        // Έλεγχος αλλαγής κατάστασης ή ώρας.

        boolean sailingChanged =
                previousStatus != sailing.getStatus()
                || !previousDeparture.equals(
                        sailing.getEstimatedDeparture());

        boolean freeCancellation =
                isFreeCancellationAllowed(sailing);

        return new Result(
                false,
                sailingChanged,
                warning,
                freeCancellation);
    }

    /**
     * Εφαρμογή απαγορευτικού απόπλου.
     * Επιστρέφει true αν ακυρώθηκε το δρομολόγιο.
     */
    private boolean applySailingBan(
            Sailing sailing,
            Port departurePort,
            LocalDateTime now,
            SailingStatus previousStatus,
            LocalDateTime previousDeparture) {

        boolean wasDelayed =
                previousStatus == SailingStatus.DELAYED;

        LocalDateTime baseDeparture;

        if (wasDelayed) {

            baseDeparture =
                    departureBeforeDelay.get(sailing);

            if (baseDeparture == null) {

                baseDeparture =
                        sailing.getScheduledDeparture();
            }

        } else {

            baseDeparture = previousDeparture;
        }

        LocalDateTime banEnd = findBanEnd(
                departurePort, baseDeparture, now);

        boolean affectedByBan =
                banEnd.isAfter(baseDeparture);

        if (!affectedByBan && !wasDelayed) {

            return false;
        }

        LocalDateTime newDeparture = banEnd;

        // Περίπτωση άρσης ή αντικατάστασης
        // του απαγορευτικού.

        if (wasDelayed && !affectedByBan
                && now.isAfter(baseDeparture)) {

            newDeparture = now;
        }

        // Αποθήκευση της ώρας πριν από την καθυστέρηση.

        if (!departureBeforeDelay.containsKey(sailing)) {

            departureBeforeDelay.put(
                    sailing, baseDeparture);
        }

        // Ενημέρωση εκτιμώμενης αναχώρησης.

        if (!wasDelayed
                || !newDeparture.equals(previousDeparture)) {

            sailing.delay(newDeparture);
        }

        // FR-OPS-03: Αυτόματη ακύρωση.

        if (sailing.delayMinutes()
                >= policy.getCancelDelayLimit()) {

            cancelSailing(sailing);

            return true;
        }

        // Λήξη απαγορευτικού.
        // Επιστροφή στο History State.

        if (!newDeparture.isAfter(now)
                || !affectedByBan) {

            sailing.changeTime(newDeparture);

            departureBeforeDelay.remove(sailing);
        }

        return false;
    }

    /**
     * Υπολογισμός λήξης απαγορευτικού.
     * Υποστηρίζει και διαδοχικά απαγορευτικά.
     */
    private LocalDateTime findBanEnd(
            Port port,
            LocalDateTime departure,
            LocalDateTime now) {

        LocalDateTime candidate = departure;

        boolean extended;

        do {

            extended = false;

            for (WeatherReport report :
                    port.getWeatherReports()) {

                // Αγνοούνται δελτία που δεν έχουν
                // ακόμη παραληφθεί στον εικονικό χρόνο.

                if (report.getReceivedAt().isAfter(now)) {

                    continue;
                }

                if (report.isBanActiveAt(candidate)
                        && report.getBanEndsAt()
                                .isAfter(candidate)) {

                    candidate = report.getBanEndsAt();

                    extended = true;
                }
            }

        } while (extended);

        return candidate;
    }

    /**
     * Συλλογή σχετικών προγνώσεων ενός λιμανιού.
     */
    private void addForecasts(
            List<WeatherReport> forecasts,
            Port port,
            LocalDateTime at,
            LocalDateTime now) {

        for (WeatherReport report :
                port.getWeatherReports()) {

            if (!report.isSailingBan()
                    && !report.getReceivedAt().isAfter(now)
                    && report.isValidAt(at)) {

                forecasts.add(report);
            }
        }
    }

    /**
     * FR-OPS-04:
     * Έλεγχος ειδικού ορίου μποφόρ του πλοίου.
     */
    private boolean exceedsShipLimit(
            Sailing sailing,
            List<WeatherReport> forecasts) {

        int shipLimit =
                sailing.getShip().getCancelBeaufortLimit();

        if (shipLimit <= 0) {

            return false;
        }

        for (WeatherReport report : forecasts) {

            if (report.exceedsLimit(shipLimit)) {

                return true;
            }
        }

        return false;
    }

    /**
     * FR-OPS-05:
     * Έλεγχος προειδοποιήσεων πιθανής διαταραχής.
     */
    private boolean checkWarnings(
            Sailing sailing,
            List<WeatherReport> forecasts) {

        boolean warning = false;

        for (WeatherReport report : forecasts) {

            if (report.exceedsLimit(
                    policy.getWarningBeaufortLimit())) {

                String warningId =
                        report.getPort().getCode()
                        + ":"
                        + report.getBulletinId();

                List<String> warnings =
                        sentWarnings.get(sailing);

                if (warnings == null) {

                    warnings = new ArrayList<>();

                    sentWarnings.put(sailing, warnings);
                }

                // Αποφυγή διπλής προειδοποίησης.

                if (!warnings.contains(warningId)) {

                    warnings.add(warningId);

                    warning = true;
                }
            }
        }

        return warning;
    }

    /**
     * Ακύρωση δρομολογίου και καθαρισμός
     * των βοηθητικών δεδομένων του.
     */
    private void cancelSailing(Sailing sailing) {

        sailing.cancel();

        clearSailingData(sailing);
    }

    /**
     * Καθαρισμός των αποθηκευμένων δεδομένων ενός δρομολογίου.
     */
    private void clearSailingData(Sailing sailing) {

        departureBeforeDelay.remove(sailing);

        sentWarnings.remove(sailing);
    }

    /**
     * BR-05, FR-PAY-04:
     * Δικαίωμα πλήρους επιστροφής λόγω καθυστέρησης.
     */
    public boolean isFreeCancellationAllowed(
            Sailing sailing) {

        return (sailing.isPreDeparture()
                || sailing.getStatus() == SailingStatus.DELAYED)
                && sailing.delayMinutes()
                        >= policy.getFreeCancelDelayLimit();
    }

    /**
     * Καθαρισμός βοηθητικών δεδομένων
     * πριν από νέα προσομοίωση.
     */
    public void reset() {

        departureBeforeDelay.clear();

        sentWarnings.clear();
    }
}
