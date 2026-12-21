package gr.tuc.tuclines.model.users;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Objects;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.policy.OperatingPolicy;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingTemplate;

/**
 * «entity» Administrator — διαχειριστής συστήματος (FR-ADM-01..09, FR-SIM-01..03).
 * Οι μέθοδοι εδώ τροποποιούν μόνο τις οντότητες. Οι παρενέργειες (ειδοποιήσεις,
 * επιστροφές χρημάτων, αποθήκευση) ανήκουν στις control κλάσεις της Αναφοράς III.
 */
public class Administrator extends User {

    private String department;

    /** Δημιουργεί διαχειριστή με στοιχεία χρήστη και τμήμα ευθύνης. */
    public Administrator(String fullName, String email, String plainPassword, String department) {
        super(fullName, email, plainPassword);
        this.department = Objects.requireNonNull(department, "department");
    }

    /** Μαζική δημιουργία δρομολογίων από πρότυπο (FR-ADM-01). Τυχόν sailing ids που υπάρχουν ήδη παραλείπονται. */
    public void createSailingsFromTemplate(SailingTemplate template, LocalDate from, LocalDate to,
                                           Collection<Sailing> schedule) {
        for (Sailing s : template.generateSailings(from, to)) {
            boolean exists = schedule.stream().anyMatch(x -> x.getId().equals(s.getId()));
            if (!exists) {
                schedule.add(s);
            }
        }
    }

    /** FR-ADM-07: αλλαγή ώρας αναχώρησης δρομολογίου. */
    public void changeSailingTime(Sailing sailing, LocalDateTime newDeparture) {
        sailing.reschedule(newDeparture);
    }

    /** FR-ADM-02: αλλαγή πλοίου δρομολογίου. */
    public boolean changeSailingShip(Sailing sailing, Ship newShip) {
        return sailing.changeShip(newShip);
    }

    /** FR-ADM-08: ακύρωση δρομολογίου. */
    public void cancelSailing(Sailing sailing) {
        sailing.cancel();
    }

    /** FR-ADM-05: ρύθμιση χωρητικότητας πλοίου. */
    public void setShipCapacity(Ship ship, int deckSeats, int numberedSeats,
                                int carSpaces, int motorcycleSpaces, int truckSpaces) {
        ship.setCapacity(deckSeats, numberedSeats, carSpaces, motorcycleSpaces, truckSpaces);
    }

    /** FR-ADM-06: ενημέρωση τιμής ναύλου. */
    public void setFare(Fare fare, double price) {
        fare.setPrice(price);
    }

    /** FR-ADM-03: ορισμός ορίου πίστωσης πρακτορείου. */
    public void setAgencyCreditLimit(Agency agency, double creditLimit) {
        agency.setCreditLimit(creditLimit);
    }

    /** FR-ADM-03: ορισμός ποσοστού προμήθειας πρακτορείου. */
    public void setAgencyCommission(Agency agency, double commissionRate) {
        agency.setCommissionRate(commissionRate);
    }

    /** FR-ADM-04: ορισμός πολιτικής προτεραιότητας αιτημάτων πρακτορείων. */
    public void setAgencyPriorityPolicy(String policyName) {
        OperatingPolicy p = OperatingPolicy.getInstance();
        p.update(p.getCancelDelayLimit(), p.getFreeCancelDelayLimit(), p.getWarningBeaufortLimit(),
                p.getHoldDuration(), policyName);
    }

    /** FR-ADM-09: ενημέρωση ορίων καιρού στην πολιτική λειτουργίας. */
    public void setWeatherLimits(int cancelDelayLimit, int freeCancelDelayLimit, int warningBeaufortLimit) {
        OperatingPolicy p = OperatingPolicy.getInstance();
        p.update(cancelDelayLimit, freeCancelDelayLimit, warningBeaufortLimit,
                p.getHoldDuration(), p.getAgencyPriority());
    }

    /**
     * FR-SIM-01..03. Η εκτέλεση της προσομοίωσης είναι ευθύνη του SimulationEngine (control).
     * Εδώ ο διαχειριστής απλώς την εκκινεί.
     */
    public void runSimulation(Runnable simulationEngine) {
        Objects.requireNonNull(simulationEngine, "simulationEngine").run();
    }

    // Getter και setter
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = Objects.requireNonNull(department); }
}
