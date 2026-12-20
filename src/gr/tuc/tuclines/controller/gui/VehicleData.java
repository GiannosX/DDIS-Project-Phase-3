package gr.tuc.tuclines.controller.gui;

import gr.tuc.tuclines.model.booking.VehicleType;

/** Τα στοιχεία ενός οχήματος από τη BookingView. Ο οδηγός είναι θέση στη λίστα επιβατών (BR-03). */
public class VehicleData {

    public final VehicleType type;
    public final String licensePlate;
    public final int driverIndex;
    private final String driverName;

    public VehicleData(VehicleType type, String licensePlate, int driverIndex, String driverName) {
        this.type = type;
        this.licensePlate = licensePlate;
        this.driverIndex = driverIndex;
        this.driverName = driverName;
    }

    @Override
    public String toString() {
        return type + " " + licensePlate + " – οδηγός: " + driverName;
    }
}
