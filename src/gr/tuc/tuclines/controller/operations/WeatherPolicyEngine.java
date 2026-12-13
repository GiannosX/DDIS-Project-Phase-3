
package gr.tuc.tuclines.controller.operations;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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

    // Ώρα αναχώρησης πριν από την επιβολή καθυστέρησης.
    private final Map<Sailing, LocalDateTime> departureBeforeDelay =
            new HashMap<>();

    // Αποφυγή επαναλαμβανόμενων προειδοποιήσεων.
    private final Map<Sailing, Set<String>> sentWarnings =
            new HashMap<>();

    /**
     * Αποτέλεσμα αξιολόγησης για χρήση από το SimulationEngine.
     */
    public record Result(
            boolean cancelledNow,
            boolean sailingChanged,
            boolean warning,
            boolean freeCancellationAllowed) {
    }

    /**
     * Αξιολόγηση ενός δρομολογίου στον εικονικό χρόνο.
     */
    public Result evaluate(Sailing sailing, LocalDateTime now) {

        Objects.requireNonNull(sailing);
        Objects.requireNonNull(now);

        SailingStatus previousStatus = sailing.getStatus();

        LocalDateTime previousDeparture =
                sailing.getEstimatedDeparture();

        // Δεν επηρεάζονται ολοκληρωμένα, ακυρωμένα
        // ή ήδη αναχωρημένα δρομολόγια.
        if (!sailing.isPreDeparture()
                && previousStatus != SailingStatus.DELAYED) {

            departureBeforeDelay.remove(sailing);
            sentWarnings.remove(sailing);

            return new Result(false, false, false, false);
        }

        Port departurePort =
                sailing.getRoute().getDeparturePort();

        Port arrivalPort =
                sailing.getRoute().getArrivalPort();

        boolean wasDelayed =
                previousStatus == SailingStatus.DELAYED;

        LocalDateTime baseDeparture = wasDelayed
                ? departureBeforeDelay.getOrDefault(
                        sailing, sailing.getScheduledDeparture())
                : previousDeparture;

        // Έλεγχος απαγορευτικού στο λιμάνι αναχώρησης.
        LocalDateTime banEnd = findBanEnd(
                departurePort, baseDeparture, now);

        boolean affectedByBan =
                banEnd.isAfter(baseDeparture);

        if (affectedByBan || wasDelayed) {

            LocalDateTime newDeparture = banEnd;

            // Περίπτωση άρσης ή αντικατάστασης απαγορευτικού.
            if (wasDelayed && !affectedByBan
                    && now.isAfter(baseDeparture)) {

                newDeparture = now;
            }

            departureBeforeDelay.putIfAbsent(
                    sailing, baseDeparture);

            // Ενημέρωση της εκτιμώμενης αναχώρησης.
            if (!wasDelayed
                    || !newDeparture.equals(previousDeparture)) {

                sailing.delay(newDeparture);
            }

            // FR-OPS-03: Αυτόματη ακύρωση.
            if (sailing.delayMinutes()
                    >= policy.getCancelDelayLimit()) {

                sailing.cancel();

                departureBeforeDelay.remove(sailing);
                sentWarnings.remove(sailing);

                return new Result(true, true, false, false);
            }

            // Λήξη απαγορευτικού: επιστροφή στο History State.
            if (!newDeparture.isAfter(now)
                    || !affectedByBan) {

                sailing.changeTime(newDeparture);
                departureBeforeDelay.remove(sailing);
            }
        }

        // Έλεγχος πρόγνωσης στα δύο λιμάνια.
        List<WeatherReport> forecasts = new ArrayList<>();

        addForecasts(forecasts, departurePort,
                sailing.getEstimatedDeparture(), now);

        addForecasts(forecasts, arrivalPort,
                sailing.getEstimatedArrival(), now);

        // FR-OPS-04: Ειδικό όριο μποφόρ πλοίου.
        // Για την Αράδαινα το όριο είναι 7 Bf.
        int shipLimit =
                sailing.getShip().getCancelBeaufortLimit();

        if (shipLimit > 0) {

            for (WeatherReport report : forecasts) {

                if (report.exceedsLimit(shipLimit)) {

                    sailing.cancel();

                    departureBeforeDelay.remove(sailing);
                    sentWarnings.remove(sailing);

                    return new Result(true, true, false, false);
                }
            }
        }

        // FR-OPS-05: Προειδοποίηση πιθανής διαταραχής.
        boolean warning = false;

        for (WeatherReport report : forecasts) {

            if (report.exceedsLimit(
                    policy.getWarningBeaufortLimit())) {

                String warningId = report.getPort().getCode()
                        + ":" + report.getBulletinId();

                Set<String> warnings = sentWarnings
                        .computeIfAbsent(sailing,
                                key -> new HashSet<>());

                if (warnings.add(warningId)) {
                    warning = true;
                }
            }
        }

        boolean sailingChanged =
                previousStatus != sailing.getStatus()
                || !previousDeparture.equals(
                        sailing.getEstimatedDeparture());

        return new Result(
                false,
                sailingChanged,
                warning,
                isFreeCancellationAllowed(sailing));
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

            for (WeatherReport report : port.getWeatherReports()) {

                // Δεν χρησιμοποιούμε δελτία που δεν έχουν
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
     * Συλλογή των σχετικών προγνώσεων ενός λιμανιού.
     */
    private void addForecasts(
            List<WeatherReport> forecasts,
            Port port,
            LocalDateTime at,
            LocalDateTime now) {

        for (WeatherReport report : port.getWeatherReports()) {

            if (!report.isSailingBan()
                    && !report.getReceivedAt().isAfter(now)
                    && report.isValidAt(at)) {

                forecasts.add(report);
            }
        }
    }

    /**
     * BR-05, FR-PAY-04:
     * Δικαίωμα πλήρους επιστροφής λόγω καθυστέρησης.
     */
    public boolean isFreeCancellationAllowed(Sailing sailing) {

        return (sailing.isPreDeparture()
                || sailing.getStatus() == SailingStatus.DELAYED)
                && sailing.delayMinutes()
                        >= policy.getFreeCancelDelayLimit();
    }

    /**
     * Καθαρισμός βοηθητικών δεδομένων πριν από νέα προσομοίωση.
     */
    public void reset() {

        departureBeforeDelay.clear();
        sentWarnings.clear();
    }
}
