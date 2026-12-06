package gr.tuc.tuclines.model.finance;

import java.time.LocalDate;
import java.util.Objects;

/** «entity» PromoCode — promotion code (BR-02). */
public class PromoCode {

    private final String code;
    private final PromoType type;
    private final double value;
    private final LocalDate validUntil;

    public PromoCode(String code, PromoType type, double value, LocalDate validUntil) {
        this.code = Objects.requireNonNull(code, "code");
        this.type = Objects.requireNonNull(type, "type");
        this.validUntil = Objects.requireNonNull(validUntil, "validUntil");
        if (value <= 0 || (type == PromoType.PERCENTAGE && value > 100)) {
            throw new IllegalArgumentException("Invalid promotion value: " + value);
        }
        this.value = value;
    }

    public boolean isActive(LocalDate date) {
        return !date.isAfter(validUntil);
    }

    /** The amount after the promotion (never negative). */
    public double apply(double amount) {
        double result = type == PromoType.PERCENTAGE ? amount * (1 - value / 100.0) : amount - value;
        return Math.max(0.0, result);
    }

    public String getCode() { return code; }
    public PromoType getType() { return type; }
    public double getValue() { return value; }
    public LocalDate getValidUntil() { return validUntil; }
}
