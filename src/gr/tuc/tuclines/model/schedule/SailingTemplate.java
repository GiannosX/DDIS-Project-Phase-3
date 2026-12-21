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
 * «entity» SailingTemplate: πρότυπο δρομολογίου (PROGRAMMA.DAT, FR-ADM-01).
 *
 * [Lab 9 — Prototype] ConcretePrototype: όπως η {@code vm.consumable.Consumable}, η κλάση
 * υλοποιεί το Cloneable και διαθέτει public clone(). Ο ScheduleController αντιγράφει ένα υπάρχον
 * πρότυπο και τροποποιεί μόνο ό,τι διαφέρει.
 */
public class SailingTemplate implements Cloneable {

    /** ΠΡΟΣΘΗΚΗ (δεν υπάρχει στο διάγραμμα): κωδικός προτύπου, π.χ. "T101". Από αυτόν κατασκευάζεται το sailingId. */
    private String code;
    /** Συσχέτιση: SailingTemplate 0..* — ορίζεται για — 1 Route */
    private final Route route;
    /** Συσχέτιση: SailingTemplate 0..* — χρησιμοποιεί — 1 Ship */
    private Ship ship;
    private LocalTime departureTime;
    /** Μάσκα ημερών από Δευτέρα έως Κυριακή, π.χ. "1010101". */
    private String weekDays;
    private LocalDate validFrom;
    private LocalDate validTo;

    /** Δημιουργεί πρότυπο δρομολογίου με κωδικό, γραμμή, πλοίο, ώρα, ημέρες εκτέλεσης και διάστημα ισχύος. */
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
     * [Lab 9 — Prototype] Επιστρέφει αντίγραφο αυτού του προτύπου. Ίδιος κώδικας με το Consumable.clone().
     * Εδώ αρκεί ένα ρηχό αντίγραφο (shallow copy): το αντίγραφο πρέπει να χρησιμοποιεί τα ίδια αντικείμενα Route και Ship
     * (είναι κοινόχρηστα, δεν του ανήκουν), ενώ τα υπόλοιπα πεδία είναι αμετάβλητες (immutable) τιμές.
     * Το εργαστήριο απαιτεί deep copy μόνο στην ProcessedIngredient, η οποία κατέχει μια λίστα.
     */
    @Override
    public SailingTemplate clone() {
        try {
            return (SailingTemplate) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Ελέγχει αν το πρότυπο εκτελείται την ημερομηνία {@code date}. */
    public boolean runsOn(LocalDate date) {
        boolean inRange = !date.isBefore(validFrom) && !date.isAfter(validTo);
        return inRange && weekDays.charAt(date.getDayOfWeek().getValue() - 1) == '1';
    }

    /**
     * Δημιουργεί τα δρομολόγια στο διάστημα [from, to], με sailingId
     * {@code <code>-<YYYYMMDD>}, όπως στο Agency Service.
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

    // Getters
    public String getCode() { return code; }
    public Route getRoute() { return route; }
    public Ship getShip() { return ship; }
    public LocalTime getDepartureTime() { return departureTime; }
    public String getWeekDays() { return weekDays; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidTo() { return validTo; }

    /** ΠΡΟΣΘΗΚΗ (Lab 9 — Prototype): το αντίγραφο που παράγεται με clone() παίρνει τον δικό του κωδικό. */
    public final void setCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Template code is required");
        }
        this.code = code;
    }

    // Setters με ελέγχους εγκυρότητας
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
