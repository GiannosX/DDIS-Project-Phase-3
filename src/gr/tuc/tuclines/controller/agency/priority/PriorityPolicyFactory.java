package gr.tuc.tuclines.controller.agency.priority;

import gr.tuc.tuclines.model.policy.OperatingPolicy;

/**
 * [Lab 7 — Strategy & Simple Factory] Αντίστοιχη της {@code FeeStrategyFactory}:
 * επιλέγει τη σωστή {@link PriorityPolicy} βάσει ρύθμισης, χωρίς if/else στον {@code AgencyRequestProcessor}.
 * [Lab 5 — Singleton] Διαβάζει την ενεργή πολιτική από το {@link OperatingPolicy#getInstance()} (FR-ADM-04).
 */
public final class PriorityPolicyFactory {

    private PriorityPolicyFactory() {
    }

    /** Επιστρέφει τη στρατηγική προτεραιότητας βάσει του {@link OperatingPolicy#getInstance()}. */
    public static PriorityPolicy fromOperatingPolicy() {
        return getStrategyFor(OperatingPolicy.getInstance().getAgencyPriority());
    }

    /**
     * [Lab 7 — Βήμα 2: getStrategyFor] Επιστρέφει τη {@link PriorityPolicy} για το όνομα πολιτικής.
     *
     * @throws IllegalArgumentException αν το όνομα πολιτικής είναι άγνωστο ή κενό
     */
    public static PriorityPolicy getStrategyFor(String policyName) {
        if (policyName == null || policyName.isBlank()) {
            throw new IllegalArgumentException("Unknown priority policy: " + policyName);
        }
        switch (policyName.trim().toUpperCase()) {
            case "FIFO":
                return new FifoPolicy();
            case "COMMISSION":
            case "PARTNER":
            case "TOP_PARTNERS":
                return new CommissionPriorityPolicy();
            case "CREDIT":
            case "CREDIT_LIMIT":
                return new CreditLimitPriorityPolicy();
            default:
                throw new IllegalArgumentException("Unknown priority policy: " + policyName);
        }
    }

    /** Alias συμβατότητας που αναθέτει στη {@link #getStrategyFor(String)}. */
    public static PriorityPolicy forName(String name) {
        return getStrategyFor(name);
    }
}
