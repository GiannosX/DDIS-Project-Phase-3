# TUC Lines — ΠΛΗ302, Ομάδα 18

## Εκκίνηση
1. JDK 17+ και VS Code με το "Extension Pack for Java".
2. File → Open Folder → `tuc-lines`.
3. Το `config/app.properties` (κοινό κλειδί της ομάδας) πρέπει να υπάρχει: `api.key`, `timeout.seconds`, `retry.maxAttempts`, `weather.provider`.
4. Run στο `src/gr/tuc/tuclines/App.java` (ή F5): πρέπει να τυπωθεί το JSON της ομάδας.

## Πακέτα
| Πακέτο | Περιεχόμενο |
|---|---|
| `model.fleet` | Port, Ship, Cabin |
| `model.schedule` | Route, Fare, SailingTemplate, Sailing (+ SailingStatus, FareCategory, Season) |
| `model.booking` | Booking, Passenger, PassengerCategory, Vehicle, Ticket (+ enums) |
| `model.users` | User, Customer, Administrator, PortEmployee |
| `model.agency` | Agency |
| `model.finance` | PaymentMethod, PromoCode, FinancialTransaction (+ enums) |
| `model.notification` | Notification (+ NotificationType, NotificationChannel) |
| `model.weather` | WeatherReport |
| `model.policy` | OperatingPolicy (Singleton), BusinessRules (σταθεροί κανόνες BR) |
| `integration` | MockGateway (το μόνο σημείο που μιλά με τον mock server, με retry), Outbox, adapters καιρού, agency, legacy, payment |
| `controller` | «control» κλάσεις: account, booking, payment, agency (Strategy, CoR), operations, notification, report, simulation |
| `persistence` | DAOFactory (Abstract Factory) + DAO, υλοποίηση στη μνήμη |
| `view` | Swing: MainFrame, customer/, admin/, employee/ |

Κλάσεις με `// TODO` είναι σκελετός προς υλοποίηση.

## Κανόνες
- Μόνο το `integration/MockGateway.java` κάνει import `gr.tuc.plh302.mock`.
- Οι μεταβάσεις καταστάσεων γίνονται μόνο μέσω των μεθόδων των `Sailing` / `Booking`
  (state machines 8β). Μη επιτρεπτή μετάβαση → `IllegalStateException`.
- Πεδία με σχόλιο `ΠΡΟΣΘΗΚΗ` δεν υπάρχουν στο class diagram της Φάσης ΙΙ.
  Χρειάζονται για τις υπηρεσίες και πρέπει να μπουν στο diagram της Αναφοράς ΙΙΙ.
# Πρόσβαση στα δεδομένα (persistence)

Υπεύθυνος: ρόλος 1 (Δεδομένα & Διαχείριση). Αλλαγές στο `persistence/` μόνο με PR που εγκρίνει ο ρόλος 1.

## Πώς παίρνω τα δεδομένα

Κάθε controller παίρνει τις DAO από το `DAOFactory`, όπως ο `RecipeManager` του Εργ. 6:

```java
public class BookingController {

    private DAOFactory daoFactory;
    private BookingDAO bookingDAO;
    private SailingDAO sailingDAO;

    public BookingController() {
        daoFactory = DAOFactory.getDAOFactory();
        bookingDAO = daoFactory.getBookingDAO();
        sailingDAO = daoFactory.getSailingDAO();
    }

    public Booking hold(String sailingId, Customer customer, LocalDateTime now) {
        Sailing sailing = sailingDAO.loadSailing(sailingId);   // 1. load
        Booking booking = Booking.forCustomer(newCode(), sailing, customer, SalesChannel.WEB, now);
        booking.reserve(SeatCategory.DECK, 2);                 // 2. αλλαγή του αντικειμένου
        bookingDAO.storeBooking(booking);                      // 3. store
        return booking;
    }
}
```

Παραδείγματα που υπάρχουν ήδη: `controller/operations/ScheduleController`, `controller/report/ReportGenerator`.

## Κανόνες

1. **Ποτέ `new InMemoryXxxDao(...)`** και ποτέ απευθείας πρόσβαση στα `Map`. Μόνο `DAOFactory.getDAOFactory().getXxxDAO()`.
2. **Πρώτα η εισαγωγή.** Το `App` καλεί μία φορά `new LegacyImporter().run(gateway)` στην εκκίνηση. Πριν από αυτό οι DAO είναι άδειες.
3. **Όλοι βλέπουν τα ίδια δεδομένα.** Οι αποθήκες είναι `static`: κάθε `getDAOFactory()`, σε οποιαδήποτε κλάση, βλέπει τα ίδια αντικείμενα. Δεν χρειάζεται να περνάτε δεδομένα από κλάση σε κλάση.
4. **Κάθε νέο αντικείμενο → `storeXxx`.** Μια κράτηση, ένας πελάτης ή ένα πρακτορείο που δεν αποθηκεύτηκε δεν το βλέπει κανείς άλλος: ούτε η αναζήτηση ούτε οι αναφορές.
5. **Και μετά από αλλαγή → `storeXxx`.** Στη μνήμη η αλλαγή φαίνεται και χωρίς αυτό, αλλά με DAO αρχείων ή βάσης θα χαθεί.
6. **Οι οθόνες δεν πιάνουν DAO.** Το `view/**` («boundary») καλεί controllers. Μόνο οι controllers («control») μιλούν με τις DAO.
7. **Δεν σβήνονται κρατήσεις.** Το `deleteBooking` είναι μόνο για διόρθωση δεδομένων. Η ακύρωση είναι `booking.cancel()` και τα χρήματα διορθώνονται με αντιλογισμό `FinancialTransaction.reverse(...)` (NFR-09).
8. **Κάθε κίνηση χρημάτων είναι `new FinancialTransaction(...)`** πάνω στην κράτηση ή στο πρακτορείο που αφορά. Από αυτές βγαίνουν οι ημερήσιες αναφορές (FR-REP-01..05).
9. **Νέα αναζήτηση = αίτημα στον ρόλο 1.** Οι DAO έχουν μόνο `loadXxxs()`, `loadXxx(key)`, `storeXxx`, `deleteXxx`. Μέχρι τότε: `loadXxxs()` και φιλτράρισμα.

## Οι DAO και τα κλειδιά τους

| DAO | Κλειδί για `loadXxx` / `deleteXxx` | Γεμίζει από |
|---|---|---|
| `PortDAO` | κωδικός, π.χ. `CHQ` | LIMENES.DAT |
| `ShipDAO` | κωδικός, π.χ. `KYD` | PLOIA.DAT, THESEIS.DAT |
| `RouteDAO` | `route.code()`, π.χ. `CHQ-PIR` (και η αντίστροφη `PIR-CHQ`) | GRAMMES.DAT, TIMES.DAT |
| `SailingTemplateDAO` | κωδικός, π.χ. `T101` | PROGRAMMA.DAT |
| `SailingDAO` | sailingId, π.χ. `T101-20270706` (ίδιο με του Agency Service) | από τα πρότυπα |
| `AgencyDAO` | κωδικός, π.χ. `KYDT` | PRAKTOREIA.DAT |
| `CustomerDAO` | email (όχι ευαίσθητο σε κεφαλαία) | PELATES.DAT |
| `BookingDAO` | κωδικός κράτησης | άδεια στην αρχή |

## Ποιος χρησιμοποιεί τι (αναμενόμενα)

| Πακέτο | DAO |
|---|---|
| `controller/account` | `CustomerDAO` |
| `controller/booking` | `SailingDAO`, `BookingDAO`, `CustomerDAO`, `RouteDAO` |
| `controller/payment` | `BookingDAO` |
| `controller/agency`, `integration/agency` | `AgencyDAO`, `SailingDAO`, `BookingDAO` |
| `controller/operations` | `SailingDAO`, `ShipDAO` |
| `controller/notification` | `BookingDAO`, `AgencyDAO` |
| `controller/simulation` | `SailingDAO` |
| `view/**` | καμία |

## Γνωστά θέματα των legacy δεδομένων

- Οι 150 πελάτες του PELATES.DAT έχουν τυχαίο κωδικό που δεν τον ξέρει κανείς: χρειάζεται «επαναφορά κωδικού».
- 4 πελάτες δεν έχουν κινητό (`getMobile()` επιστρέφει `null`). Η εγγραφή νέου πελάτη πρέπει να ζητά κινητό.
- Το όριο πίστωσης του KYDT (2500) ανέβηκε στο ελάχιστο 5000 (BR-06).