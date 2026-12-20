package gr.tuc.tuclines.model.booking;

/** Κατηγορία θέσης επιβάτη. Τα ονόματα ταυτίζονται με αυτά του Agency Service. */
public enum SeatCategory {
    DECK,     // ΚΑΤΑΣΤΡΩΜΑ
    SEAT,     // ΘΕΣΗ (αριθμημένο κάθισμα)
    CABIN_2,  // ΚΑΜΠΙΝΑ2
    CABIN_4;  // ΚΑΜΠΙΝΑ4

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
