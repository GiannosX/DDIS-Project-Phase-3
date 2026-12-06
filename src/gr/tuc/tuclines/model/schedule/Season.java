package gr.tuc.tuclines.model.schedule;

import java.time.LocalDate;

/** Price list season. High season: 1/6 - 30/9 (BR-07). */
public enum Season {
    LOW,
    HIGH;

    public static Season of(LocalDate date) {
        int month = date.getMonthValue();
        return month >= 6 && month <= 9 ? HIGH : LOW;
    }
}
