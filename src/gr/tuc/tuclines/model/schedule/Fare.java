package gr.tuc.tuclines.model.schedule;

import java.util.Objects;

/** «entity» Fare — price per route, category and season (TIMES.DAT, FR-ADM-06). */
public class Fare {

    private final FareCategory category;
    private final Season season;
    private double price;

    public Fare(FareCategory category, Season season, double price) {
        this.category = Objects.requireNonNull(category, "category");
        this.season = Objects.requireNonNull(season, "season");
        setPrice(price);
    }

    public boolean appliesTo(FareCategory category, Season season) {
        return this.category == category && this.season == season;
    }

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
