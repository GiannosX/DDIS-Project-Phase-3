package gr.tuc.tuclines.model.schedule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Ship;

/** «entity» SailingTemplate — πρότυπο δρομολογίου (PROGRAMMA.DAT, FR-ADM-01). */
public class SailingTemplate {

    /** ΠΡΟΣΘΗΚΗ (όχι στο diagram): κωδικός προτύπου, π.χ. "T101". Από αυτόν βγαίνει το sailingId. */
    private final String code;
    /** SailingTemplate 0..* — defined for — 1 Route */
    private final Route route;
    /** SailingTemplate 0..* — uses — 1 Ship */
    private Ship ship;
    private LocalTime departureTime;
    /** Μάσκα ημερών Δευτέρα→Κυριακή, π.χ. "1010101". */
    private String weekDays;
    private LocalDate validFrom;
    private LocalDate validTo;

    public SailingTemplate(String code, Route route, Ship ship, LocalTime departureTime,
                           String weekDays, LocalDate validFrom, LocalDate validTo) {
        this.code = Objects.requireNonNull(code, "code");
        this.route = Objects.requireNonNull(route, "route");
        this.ship = Objects.requireNonNull(ship, "ship");
        this.departureTime = Objects.requireNonNull(departureTime, "departureTime");
        setWeekDays(weekDays);
        setValidity(validFrom, validTo);
    }

    /** Ισχύει το πρότυπο την ημέρα {@code date}; */
    public boolean runsOn(LocalDate date) {
        boolean inRange = !date.isBefore(validFrom) && !date.isAfter(validTo);
        return inRange && weekDays.charAt(date.getDayOfWeek().getValue() - 1) == '1';
    }

    /**
     * Δημιουργεί τα δρομολόγια στο διάστημα [from, to], με sailingId
     * {@code <κωδικός>-<ΕΕΕΕΜΜΗΗ>}, όπως στο Agency Service.
     */
    public List<Sailing> generateSailings(LocalDate from, LocalDate to) {
        List<Sailing> sailings = new ArrayList<>();
        LocalDate start = from.isAfter(validFrom) ? from : validFrom;
        LocalDate end = to.isBefore(validTo) ? to : validTo;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (runsOn(d)) {
                String id = code + "-" + d.format(DateTimeFormatter.BASIC_ISO_DATE);
                sailings.add(new Sailing(id, route, ship, this, LocalDateTime.of(d, departureTime)));
            }
        }
        return sailings;
    }

    public String getCode() { return code; }
    public Route getRoute() { return route; }
    public Ship getShip() { return ship; }
    public LocalTime getDepartureTime() { return departureTime; }
    public String getWeekDays() { return weekDays; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidTo() { return validTo; }

    public void setShip(Ship ship) { this.ship = Objects.requireNonNull(ship); }
    public void setDepartureTime(LocalTime t) { this.departureTime = Objects.requireNonNull(t); }

    public final void setWeekDays(String weekDays) {
        if (weekDays == null || !weekDays.matches("[01]{7}")) {
            throw new IllegalArgumentException("Η μάσκα ημερών πρέπει να είναι 7 ψηφία 0/1: " + weekDays);
        }
        this.weekDays = weekDays;
    }

    public final void setValidity(LocalDate validFrom, LocalDate validTo) {
        Objects.requireNonNull(validFrom, "validFrom");
        Objects.requireNonNull(validTo, "validTo");
        if (validTo.isBefore(validFrom)) {
            throw new IllegalArgumentException("validTo πριν από validFrom");
        }
        this.validFrom = validFrom;
        this.validTo = validTo;
    }
}
