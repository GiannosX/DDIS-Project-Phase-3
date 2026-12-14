package gr.tuc.tuclines.model.schedule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gr.tuc.tuclines.model.fleet.Ship;

/**
 * «entity» SailingTemplate: a sailing template (PROGRAMMA.DAT, FR-ADM-01).
 *
 * [Lab 8 — Prototype] ConcretePrototype: like {@code vm.consumable.Consumable}, the class
 * implements Cloneable and has a public clone(). ScheduleController copies an existing
 * template and changes only what differs.
 */
public class SailingTemplate implements Cloneable {

    /** ADDITION (not in the diagram): template code, e.g. "T101". The sailingId is built from it. */
    private String code;
    /** SailingTemplate 0..* — defined for — 1 Route */
    private final Route route;
    /** SailingTemplate 0..* — uses — 1 Ship */
    private Ship ship;
    private LocalTime departureTime;
    /** Day mask Monday to Sunday, e.g. "1010101". */
    private String weekDays;
    private LocalDate validFrom;
    private LocalDate validTo;

    public SailingTemplate(String code, Route route, Ship ship, LocalTime departureTime,
                           String weekDays, LocalDate validFrom, LocalDate validTo) {
        setCode(code);
        this.route = Objects.requireNonNull(route, "route");
        this.ship = Objects.requireNonNull(ship, "ship");
        this.departureTime = Objects.requireNonNull(departureTime, "departureTime");
        setWeekDays(weekDays);
        setValidity(validFrom, validTo);
    }

    /**
     * [Lab 8 — Prototype] Returns a copy of this template. Same code as Consumable.clone().
     * A shallow copy is enough here: the copy must use the same Route and Ship objects
     * (they are shared, not owned), and the other fields are immutable values.
     * The lab needs a deep copy only in ProcessedIngredient, which owns a list.
     */
    @Override
    public SailingTemplate clone() {
        try {
            return (SailingTemplate) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Does the template run on {@code date}? */
    public boolean runsOn(LocalDate date) {
        boolean inRange = !date.isBefore(validFrom) && !date.isAfter(validTo);
        return inRange && weekDays.charAt(date.getDayOfWeek().getValue() - 1) == '1';
    }

    /**
     * Creates the sailings in [from, to], with sailingId
     * {@code <code>-<YYYYMMDD>}, as in the Agency Service.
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

    /** ADDITION (Lab 8 — Prototype): a copy made with clone() gets its own code. */
    public final void setCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Template code is required");
        }
        this.code = code;
    }

    public void setShip(Ship ship) { this.ship = Objects.requireNonNull(ship); }
    public void setDepartureTime(LocalTime t) { this.departureTime = Objects.requireNonNull(t); }

    public final void setWeekDays(String weekDays) {
        if (weekDays == null || !weekDays.matches("[01]{7}")) {
            throw new IllegalArgumentException("The day mask must be 7 digits 0/1: " + weekDays);
        }
        this.weekDays = weekDays;
    }

    public final void setValidity(LocalDate validFrom, LocalDate validTo) {
        Objects.requireNonNull(validFrom, "validFrom");
        Objects.requireNonNull(validTo, "validTo");
        if (validTo.isBefore(validFrom)) {
            throw new IllegalArgumentException("validTo is before validFrom");
        }
        this.validFrom = validFrom;
        this.validTo = validTo;
    }
}
