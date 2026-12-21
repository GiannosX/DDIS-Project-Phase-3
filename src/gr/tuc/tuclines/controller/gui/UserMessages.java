package gr.tuc.tuclines.controller.gui;

/**
 * Τα μηνύματα των entities και ορισμένων controllers είναι στα αγγλικά. Εδώ γίνονται ελληνικά,
 * πριν εμφανιστούν στον χρήστη. Μήνυμα που δεν υπάρχει στον πίνακα εμφανίζεται όπως είναι.
 */
final class UserMessages {

    /** {αγγλικό μήνυμα (regex για όλο το κείμενο), ελληνικό} */
    private static final String[][] GREEK = {
        // Λογαριασμός
        {"A full name is required", "Συμπληρώστε το ονοματεπώνυμο."},
        {"The password must have at least 8 characters", "Ο κωδικός πρέπει να έχει τουλάχιστον 8 χαρακτήρες."},
        {"Invalid email: (.*)", "Μη έγκυρο email: $1"},
        {"Invalid mobile: (.*)", "Μη έγκυρο κινητό: $1"},
        {"Invalid payment details", "Μη έγκυρα στοιχεία πληρωμής."},
        // Πληρωμές
        {"The card has no expiry date", "Συμπληρώστε την ημερομηνία λήξης της κάρτας."},
        {"No payment provider for (.*)", "Ο τρόπος πληρωμής $1 δεν υποστηρίζεται."},
        {"The payment (\\S+) was not made through a known provider",
            "Η πληρωμή $1 δεν έγινε μέσω γνωστού παρόχου: η επιστροφή δεν μπορεί να γίνει από την εφαρμογή."},
        {"No payment of booking (\\S+) to refund",
            "Δεν βρέθηκε πληρωμή της κράτησης $1 στον πάροχο: η επιστροφή δεν μπορεί να γίνει από την εφαρμογή."},
        // Κράτηση
        {"An ID card/passport number is required.*", "Συμπληρώστε τον αριθμό ταυτότητας ή διαβατηρίου (FR-BK-06)."},
        {"Category (.*) needs a document number.*", "Η κατηγορία $1 απαιτεί αριθμό δικαιολογητικού (FR-BK-02)."},
        {"A plate number is required", "Συμπληρώστε τον αριθμό πινακίδας."},
        {"An infant cannot be a driver", "Βρέφος δεν μπορεί να είναι οδηγός."},
        {"(.*) is already the driver of another vehicle.*", "$1: είναι ήδη οδηγός άλλου οχήματος (BR-03)."},
        {"Cabin (\\S+) .* is full", "Η καμπίνα $1 είναι γεμάτη. Επιλέξτε άλλη."},
        {"Cabin (\\S+) .* is not available", "Η καμπίνα $1 μόλις δεσμεύτηκε. Επιλέξτε άλλη."},
        // Check-in
        {"Check-in is not open\\.?", "Το check-in δεν είναι ανοιχτό αυτή την ώρα."},
        {"Vehicle check-in has closed", "Το check-in οχημάτων έχει κλείσει (FR-CHK-04)."},
        {"Ticket is cancelled or already used\\.", "Το εισιτήριο έχει ακυρωθεί ή έχει ήδη χρησιμοποιηθεί."},
        {"Booking is not paid\\.", "Η κράτηση δεν είναι πληρωμένη."},
        {"Employee is not authorized for this port\\.", "Το δρομολόγιο δεν αναχωρεί από το λιμάνι σας (NFR-08)."},
        // Διαχειριστής
        {"The free cancellation limit cannot exceed the cancellation limit",
            "Το όριο δωρεάν ακύρωσης δεν μπορεί να ξεπερνά το όριο ακύρωσης του δρομολογίου."},
        {"Weather service failed.*|Invalid (MeteoSub|HNMS) response.*",
            "Η υπηρεσία καιρού δεν έδωσε έγκυρη απάντηση. Το βήμα δεν ολοκληρώθηκε: πατήστε ξανά «Εκτέλεση»."},
        {"Booking or agency processing failed.*", "Αποτυχία στην επεξεργασία κρατήσεων ή αιτημάτων πρακτορείων. "
            + "Το βήμα δεν ολοκληρώθηκε: πατήστε ξανά «Εκτέλεση»."},
        {"Result submission failed.*", "Τα αποτελέσματα δεν στάλθηκαν στα πρακτορεία. "
            + "Το βήμα δεν ολοκληρώθηκε: πατήστε ξανά «Εκτέλεση»."},
        {"Transition .* not allowed from (\\S+) .*", "Η ενέργεια δεν επιτρέπεται στην κατάσταση $1."},
    };

    /** Βοηθητική κλάση — δεν αρχικοποιείται. */
    private UserMessages() {
    }

    /** Μεταφράζει το μήνυμα μιας εξαίρεσης στα ελληνικά, αν υπάρχει αντιστοιχία στον πίνακα {@link #GREEK}. */
    static String of(Throwable error) {
        String message = error.getMessage();
        if (message == null) {
            return error.toString();
        }
        for (String[] pair : GREEK) {
            if (message.matches(pair[0])) {
                return message.replaceFirst(pair[0], pair[1]);
            }
        }
        return message;
    }
}
