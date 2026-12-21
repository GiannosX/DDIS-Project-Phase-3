package gr.tuc.tuclines.model.policy;

/**
 * «entity» OperatingPolicy — τα όρια που ρυθμίζει ο διαχειριστής χωρίς αλλαγή κώδικα
 * (FR-ADM-04, FR-ADM-09). Μία κοινή ρύθμιση για όλο το σύστημα: Singleton.
 */
public final class OperatingPolicy {

    private static final OperatingPolicy INSTANCE = new OperatingPolicy();

    /** Λεπτά: καθυστέρηση >= όριο -> αυτόματη ακύρωση του δρομολογίου (BR-05, FR-OPS-03). */
    private int cancelDelayLimit = 180;
    /** Λεπτά: καθυστέρηση >= όριο -> ο πελάτης μπορεί να ακυρώσει με επιστροφή 100% + πάγιο τέλος (BR-05, FR-PAY-04). */
    private int freeCancelDelayLimit = 90;
    /** Bf: πρόγνωση >= όριο -> ειδοποίηση «πιθανής διαταραχής» (BR-05, FR-OPS-05). */
    private int warningBeaufortLimit = 8;
    /** Λεπτά: προσωρινή δέσμευση θέσεων πελάτη (FR-BK-05). */
    private int holdDuration = 15;
    /** Πολιτική προτεραιότητας για αιτήματα πρακτορείων (BR-06), π.χ. "FIFO". */
    private String agencyPriority = "FIFO";

    private OperatingPolicy() {
    }

    /** Επιστρέφει το μοναδικό στιγμιότυπο (Singleton) της πολιτικής λειτουργίας. */
    public static OperatingPolicy getInstance() {
        return INSTANCE;
    }

    /** Επικυρώνει και ενημερώνει συγχρονισμένα τα επιχειρησιακά όρια της πολιτικής. */
    public synchronized void update(int cancelDelayLimit, int freeCancelDelayLimit,
                                    int warningBeaufortLimit, int holdDuration, String agencyPriority) {
        if (cancelDelayLimit <= 0 || freeCancelDelayLimit <= 0 || holdDuration <= 0) {
            throw new IllegalArgumentException("Time limits must be positive");
        }
        if (freeCancelDelayLimit > cancelDelayLimit) {
            throw new IllegalArgumentException("The free cancellation limit cannot exceed the cancellation limit");
        }
        if (warningBeaufortLimit < 0 || warningBeaufortLimit > 12) {
            throw new IllegalArgumentException("The Beaufort scale is 0-12");
        }
        if (agencyPriority == null || agencyPriority.isBlank()) {
            throw new IllegalArgumentException("A priority policy is required");
        }
        this.cancelDelayLimit = cancelDelayLimit;
        this.freeCancelDelayLimit = freeCancelDelayLimit;
        this.warningBeaufortLimit = warningBeaufortLimit;
        this.holdDuration = holdDuration;
        this.agencyPriority = agencyPriority;
    }

    // Getters
    public synchronized int getCancelDelayLimit() { return cancelDelayLimit; }
    public synchronized int getFreeCancelDelayLimit() { return freeCancelDelayLimit; }
    public synchronized int getWarningBeaufortLimit() { return warningBeaufortLimit; }
    public synchronized int getHoldDuration() { return holdDuration; }
    public synchronized String getAgencyPriority() { return agencyPriority; }
}
