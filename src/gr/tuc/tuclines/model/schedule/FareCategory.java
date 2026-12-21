package gr.tuc.tuclines.model.schedule;

import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;

/** Κατηγορία τιμοκαταλόγου (TIMES.DAT): κατηγορίες επιβατών και οχημάτων. */
public enum FareCategory {
    DECK, SEAT, CABIN_2, CABIN_4, CAR, MOTO, TRUCK;

    /** Μετατρέπει μια {@link SeatCategory} στην αντίστοιχη {@link FareCategory}. */
    public static FareCategory of(SeatCategory seat) {
        return valueOf(seat.name());
    }

    /** Μετατρέπει έναν {@link VehicleType} στην αντίστοιχη {@link FareCategory}. */
    public static FareCategory of(VehicleType vehicle) {
        return valueOf(vehicle.name());
    }
}
