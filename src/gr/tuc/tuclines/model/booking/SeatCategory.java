package gr.tuc.tuclines.model.booking;

/** Κατηγορία διαμονής επιβάτη. Τα ονόματα ταυτίζονται με εκείνα του Agency Service. */
public enum SeatCategory {
    DECK,     // κατάστρωμα (legacy KATASTROMA)
    SEAT,     // αριθμημένη θέση (legacy THESI)
    CABIN_2,  // 2κλινη καμπίνα (legacy KAMPINA2)
    CABIN_4;  // 4κλινη καμπίνα (legacy KAMPINA4)

    /** Επιστρέφει true αν η κατηγορία αφορά καμπίνα. */
    public boolean isCabin() {
        return this == CABIN_2 || this == CABIN_4;
    }

    /** Επιστρέφει τον αριθμό κλινών/θέσεων που αντιστοιχούν στην κατηγορία. */
    public int beds() {
        switch (this) {
            case CABIN_2: return 2;
            case CABIN_4: return 4;
            default:      return 1;
        }
    }
}
