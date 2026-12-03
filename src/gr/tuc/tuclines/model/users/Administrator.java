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
 * «entity» Administrator — διαχειριστής (FR-ADM-01..09, FR-SIM-01..03).
 * Οι μέθοδοι εδώ κάνουν μόνο την αλλαγή στα entities. Οι συνέπειες (ειδοποιήσεις,
 * επιστροφές χρημάτων, αποθήκευση) ανήκουν στις control κλάσεις της Αναφοράς ΙΙΙ.
 */
public class Administrator extends User {

    private String department;

    public Administrator(String fullName, String email, String plainPassword, String department) {
        super(fullName, email, plainPassword);
        this.department = Objects.requireNonNull(department, "department");
    }

    /** Μαζική δημιουργία δρομολογίων από πρότυπο (FR-ADM-01). Όσα sailingId υπάρχουν ήδη παραλείπονται. */
    public void createSailingsFromTemplate(SailingTemplate template, LocalDate from, LocalDate to,
                                           Collection<Sailing> schedule) {
        for (Sailing s : template.generateSailings(from, to)) {
            boolean exists = schedule.stream().anyMatch(x -> x.getId().equals(s.getId()));
            if (!exists) {
                schedule.add(s);
            }
        }
    }

    /** FR-ADM-07 */
    public void changeSailingTime(Sailing sailing, LocalDateTime newDeparture) {
        sailing.changeTime(newDeparture);
    }

    /** FR-ADM-02 */
    public boolean changeSailingShip(Sailing sailing, Ship newShip) {
        return sailing.changeShip(newShip);
    }

    /** FR-ADM-08 */
    public void cancelSailing(Sailing sailing) {
        sailing.cancel();
    }

    /** FR-ADM-05 */
    public void setShipCapacity(Ship ship, int deckSeats, int numberedSeats,
                                int carSpaces, int motorcycleSpaces, int truckSpaces) {
        ship.setCapacity(deckSeats, numberedSeats, carSpaces, motorcycleSpaces, truckSpaces);
    }

    /** FR-ADM-06 */
    public void setFare(Fare fare, double price) {
        fare.setPrice(price);
    }

    /** FR-ADM-03 */
    public void setAgencyCreditLimit(Agency agency, double creditLimit) {
        agency.setCreditLimit(creditLimit);
    }

    /** FR-ADM-03 */
    public void setAgencyCommission(Agency agency, double commissionRate) {
        agency.setCommissionRate(commissionRate);
    }

    /** FR-ADM-04 */
    public void setAgencyPriorityPolicy(String policyName) {
        OperatingPolicy p = OperatingPolicy.getInstance();
        p.update(p.getCancelDelayLimit(), p.getFreeCancelDelayLimit(), p.getWarningBeaufortLimit(),
                p.getHoldDuration(), policyName);
    }

    /** FR-ADM-09 */
    public void setWeatherLimits(int cancelDelayLimit, int freeCancelDelayLimit, int warningBeaufortLimit) {
        OperatingPolicy p = OperatingPolicy.getInstance();
        p.update(cancelDelayLimit, freeCancelDelayLimit, warningBeaufortLimit,
                p.getHoldDuration(), p.getAgencyPriority());
    }

    /**
     * FR-SIM-01..03. Η προσομοίωση είναι δουλειά του SimulationEngine (control).
     * Εδώ ο διαχειριστής απλώς την ξεκινά.
     */
    public void runSimulation(Runnable simulationEngine) {
        Objects.requireNonNull(simulationEngine, "simulationEngine").run();
    }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = Objects.requireNonNull(department); }
}
