package gr.tuc.tuclines.model.policy;

/**
 * «entity» OperatingPolicy — τα όρια που ρυθμίζει ο διαχειριστής χωρίς αλλαγή κώδικα
 * (FR-ADM-04, FR-ADM-09). Μία κοινή ρύθμιση για όλο το σύστημα: Singleton.
 */
public final class OperatingPolicy {

    private static final OperatingPolicy INSTANCE = new OperatingPolicy();

    /** Λεπτά: καθυστέρηση ≥ όριο → αυτόματη ακύρωση δρομολογίου (BR-05, FR-OPS-03). */
    private int cancelDelayLimit = 180;
    /** Λεπτά: καθυστέρηση ≥ όριο → ο πελάτης ακυρώνει με 100% + τέλος (BR-05, FR-PAY-04). */
    private int freeCancelDelayLimit = 90;
    /** Bf: πρόγνωση ≥ όριο → ειδοποίηση «πιθανής διαταραχής» (BR-05, FR-OPS-05). */
    private int warningBeaufortLimit = 8;
    /** Λεπτά: προσωρινή δέσμευση θέσεων πελάτη (FR-BK-05). */
    private int holdDuration = 15;
    /** Πολιτική προτεραιότητας αιτημάτων πρακτορείων (BR-06), π.χ. "FIFO". */
    private String agencyPriority = "FIFO";

    private OperatingPolicy() {
    }

    public static OperatingPolicy getInstance() {
        return INSTANCE;
    }

    public synchronized void update(int cancelDelayLimit, int freeCancelDelayLimit,
                                    int warningBeaufortLimit, int holdDuration, String agencyPriority) {
        if (cancelDelayLimit <= 0 || freeCancelDelayLimit <= 0 || holdDuration <= 0) {
            throw new IllegalArgumentException("Τα χρονικά όρια πρέπει να είναι θετικά");
        }
        if (freeCancelDelayLimit > cancelDelayLimit) {
            throw new IllegalArgumentException("Το όριο δωρεάν ακύρωσης δεν μπορεί να ξεπερνά το όριο ακύρωσης");
        }
        if (warningBeaufortLimit < 0 || warningBeaufortLimit > 12) {
            throw new IllegalArgumentException("Η κλίμακα Beaufort είναι 0–12");
        }
        if (agencyPriority == null || agencyPriority.isBlank()) {
            throw new IllegalArgumentException("Απαιτείται πολιτική προτεραιότητας");
        }
        this.cancelDelayLimit = cancelDelayLimit;
        this.freeCancelDelayLimit = freeCancelDelayLimit;
        this.warningBeaufortLimit = warningBeaufortLimit;
        this.holdDuration = holdDuration;
        this.agencyPriority = agencyPriority;
    }

    public synchronized int getCancelDelayLimit() { return cancelDelayLimit; }
    public synchronized int getFreeCancelDelayLimit() { return freeCancelDelayLimit; }
    public synchronized int getWarningBeaufortLimit() { return warningBeaufortLimit; }
    public synchronized int getHoldDuration() { return holdDuration; }
    public synchronized String getAgencyPriority() { return agencyPriority; }
}
