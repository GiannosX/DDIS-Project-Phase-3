package gr.tuc.tuclines.model.booking;

/** Passenger accommodation category. The names are the same as in the Agency Service. */
public enum SeatCategory {
    DECK,     // deck (legacy KATASTROMA)
    SEAT,     // numbered seat (legacy THESI)
    CABIN_2,  // 2-bed cabin (legacy KAMPINA2)
    CABIN_4;  // 4-bed cabin (legacy KAMPINA4)

    public boolean isCabin() {
        return this == CABIN_2 || this == CABIN_4;
    }

    public int beds() {
        switch (this) {
            case CABIN_2: return 2;
            case CABIN_4: return 4;
            default:      return 1;
        }
    }
}
