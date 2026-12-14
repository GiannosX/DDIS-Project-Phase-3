package gr.tuc.tuclines.controller.agency.priority;

import gr.tuc.tuclines.model.policy.OperatingPolicy;

/**
 * Επιλέγει την ενεργή {@link PriorityPolicy} από το {@link OperatingPolicy}
 * χωρίς αλλαγή κώδικα (FR-ADM-04).
 */
public final class PriorityPolicyFactory {

    private PriorityPolicyFactory() {
    }

    public static PriorityPolicy fromOperatingPolicy() {
        return forName(OperatingPolicy.getInstance().getAgencyPriority());
    }

    public static PriorityPolicy forName(String name) {
        if (name == null || name.isBlank()) {
            return new FifoPolicy();
        }
        switch (name.trim().toUpperCase()) {
            case "COMMISSION":
            case "PARTNER":
            case "TOP_PARTNERS":
                return new CommissionPriorityPolicy();
            case "CREDIT":
            case "CREDIT_LIMIT":
                return new CreditLimitPriorityPolicy();
            case "FIFO":
            default:
                return new FifoPolicy();
        }
    }
}
