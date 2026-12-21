package gr.tuc.tuclines.model.schedule;

import java.util.Objects;

/** «entity» Fare — τιμή ναύλου ανά γραμμή, κατηγορία και περίοδο (TIMES.DAT, FR-ADM-06). */
public class Fare {

    private final FareCategory category;
    private final Season season;
    private double price;

    /** Δημιουργεί ναύλο για συγκεκριμένη {@link FareCategory}, {@link Season} και τιμή. */
    public Fare(FareCategory category, Season season, double price) {
        this.category = Objects.requireNonNull(category, "category");
        this.season = Objects.requireNonNull(season, "season");
        setPrice(price);
    }

    /** Ελέγχει αν ο ναύλος αντιστοιχεί στη δοθείσα κατηγορία και περίοδο. */
    public boolean appliesTo(FareCategory category, Season season) {
        return this.category == category && this.season == season;
    }

    // Getters και setters

    public FareCategory getCategory() { return category; }
    public Season getSeason() { return season; }
    public double getPrice() { return price; }

    public final void setPrice(double price) {
        if (price < 0) {
            throw new IllegalArgumentException("The price cannot be negative");
        }
        this.price = price;
    }
}
