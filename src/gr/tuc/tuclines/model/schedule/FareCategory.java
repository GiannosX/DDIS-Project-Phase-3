package gr.tuc.tuclines.model.schedule;

import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;

/** Κατηγορία τιμοκαταλόγου (TIMES.DAT): θέσεις επιβατών και οχήματα. */
public enum FareCategory {
    DECK, SEAT, CABIN_2, CABIN_4, CAR, MOTO, TRUCK;

    public static FareCategory of(SeatCategory seat) {
        return valueOf(seat.name());
    }

    public static FareCategory of(VehicleType vehicle) {
        return valueOf(vehicle.name());
    }
}
