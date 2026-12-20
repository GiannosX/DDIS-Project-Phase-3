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
