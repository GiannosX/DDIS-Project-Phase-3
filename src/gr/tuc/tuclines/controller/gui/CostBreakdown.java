package gr.tuc.tuclines.controller.gui;

/** Ανάλυση κόστους για την οθόνη πληρωμής (FR-BK-03, FR-PAY-01). */
public class CostBreakdown {

    /** Ναύλοι πριν τις εκπτώσεις (επιβάτες + οχήματα). */
    public final double fares;
    /** Εκπτώσεις κατηγορίας και κωδικού προσφοράς. */
    public final double discounts;
    /** Τέλος 1,50 € ανά εισιτήριο. */
    public final double fees;
    /** Συνολικό πλήθος εισιτηρίων (επιβάτες + οχήματα). */
    public final int tickets;
    /** Τελικό πληρωτέο ποσό. */
    public final double total;

    /** Δημιουργεί το στιγμιότυπο ανάλυσης κόστους. */
    public CostBreakdown(double fares, double discounts, double fees, int tickets, double total) {
        this.fares = fares;
        this.discounts = discounts;
        this.fees = fees;
        this.tickets = tickets;
        this.total = total;
    }
}
