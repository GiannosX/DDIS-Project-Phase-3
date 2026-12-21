# TUC Lines — ΠΛΗ302, Ομάδα 18 (Φάση ΙΙΙ)

Σύστημα κρατήσεων ακτοπλοΐας σε Java 17 / Swing, με τις εξωτερικές υπηρεσίες του mock server του
μαθήματος (Agency Service, MeteoSub / ΕΜΥ, PelagosPay, ErmisGate, αρχεία TUCRES).

## Εκκίνηση

Χρειάζονται JDK 17 και VS Code με το «Extension Pack for Java». Η βιβλιοθήκη του μαθήματος είναι
η `lib/tucmock-client.jar`, έκδοση 10/12/2026 (με PelagosPay και ErmisGate).

- **VS Code:** File → Open Folder στον φάκελο του project και μετά Run → «App» (F5). Το
  `.vscode/launch.json` ορίζει έξοδο UTF-8.
- **Τερματικό (PowerShell, από τον φάκελο του project):**

```powershell
javac -encoding UTF-8 -cp lib/tucmock-client.jar -d bin (Get-ChildItem -Recurse -Filter *.java src).FullName
```

```powershell
java "-Dstdout.encoding=UTF-8" -cp "bin;lib/tucmock-client.jar" gr.tuc.tuclines.App
```

### Ρυθμίσεις (`config/app.properties`)

| Κλειδί | Σημασία |
|---|---|
| `api.key` | Το κλειδί της ομάδας (κεφαλίδα X-Api-Key) |
| `server.url` | Προαιρετικό. Κενό: ο server του μαθήματος |
| `timeout.seconds` | Μέγιστη αναμονή κάθε κλήσης |
| `retry.maxAttempts` | Προσπάθειες ανά κλήση, μόνο σε προσωρινά σφάλματα και σε άκυρη απάντηση |
| `weather.provider` | `meteosub` (JSON) ή `hnms` (XML) |
| `payment.card.provider` | `pelagos` (JSON) ή `ermis` (XML) για τις κάρτες. Το IRIS γίνεται πάντα μέσω ErmisGate |

### Συνέχεια ή νέα αρχή

Αν υπάρχουν αποθηκευμένα δεδομένα στο `data/db/`, η εφαρμογή ρωτά:

- **Συνέχεια:** φορτώνει τα αποθηκευμένα δεδομένα και συνεχίζει από το ρολόι, τα αιτήματα και τα
  δελτία εκεί που είχαν μείνει.
- **Νέα αρχή:** διαγράφει τα τοπικά δεδομένα και φορτώνει ξανά τα αρχεία του παλιού προγράμματος.
  Ζητά σενάριο και ημέρα D+0, και ξεκινά καθαρή εκτέλεση στον server (`setSession` ή `resetRun`).

**Προσοχή:** η «Νέα αρχή» σβήνει στον server τα αποτελέσματα, τις δηλώσεις πωλήσεων και τις
συναλλαγές των παρόχων πληρωμών **όλης της ομάδας**, γιατί το κλειδί είναι κοινό.

## Δεδομένα επίδειξης

Μια νέα αρχή δημιουργεί όλα τα δεδομένα, οπότε το project δουλεύει και από καθαρό clone:

- **Αρχεία του παλιού προγράμματος** (λιμάνια, πλοία, γραμμές, εποχές, ναύλοι, πρόγραμμα,
  πρακτορεία, πελάτες): κατεβαίνουν από τον server (`TucresDataLoader`, NFR-10).
- **`DemoData`:** οι λογαριασμοί δοκιμής, οι κωδικοί προσφοράς και οι αποθηκευμένες μέθοδοι
  πληρωμής του πελάτη δοκιμής.

Τα δεδομένα της εκτέλεσης αποθηκεύονται στο `data/db/`. Τα προσωπικά στοιχεία είναι κρυπτογραφημένα
με AES-GCM, με κλειδί το `config/db.key`, που δημιουργείται την πρώτη φορά. Οι ημερήσιες αναφορές
CSV γράφονται στο `data/out/`. Κανένα από τα τρία δεν μπαίνει στο git: είναι κατάσταση της κάθε
εκτέλεσης.

| Ρόλος | Λογαριασμός |
|---|---|
| Πελάτης | `demo@tuclines.gr` / `demo12345` |
| Υπάλληλος λιμανιού | `chania@`, `heraklion@` ή `piraeus@tuclines.gr` / `port12345` |
| Διαχειριστής | `admin@tuclines.gr` / `admin12345` |
| Κωδικοί προσφοράς | `TUC10` (−10%), `WELCOME5` (−5 €) |

Ο πελάτης δοκιμής έχει αποθηκευμένες την κάρτα `4000 0000 0000 0002` (λήξη 12/30) και το IRIS
`6912345601`. Σε πληρωμή με αποθηκευμένη κάρτα ζητείται μόνο το CVV, που δεν αποθηκεύεται ποτέ.
Οποιοδήποτε τριψήφιο CVV γίνεται δεκτό.

### Δοκιμαστικά στοιχεία πληρωμών (οδηγός §5.1)

| Κάρτα | Αποτέλεσμα |
|---|---|
| `4000 0000 0000 0002`, `5100 0000 0000 0008` | Έγκριση |
| `4000 0000 0000 9904` | Απόρριψη: ανεπαρκές υπόλοιπο |
| `4000 0000 0000 0069` | Απόρριψη: ληγμένη κάρτα |
| `4000 0000 0000 0028` | Απόρριψη: η τράπεζα αρνείται |
| `4000 0000 0000 0507` | 503 δύο φορές, μετά έγκριση: μία χρέωση |
| `4000 0000 0000 0606` | Η πρώτη απάντηση αργεί (timeout): μία χρέωση |
| `4000 0000 0000 0705` | Η πρώτη απάντηση είναι κομμένη: μία χρέωση |
| `4000 0000 0000 0804` | Η πρώτη επιστροφή χρημάτων αποτυγχάνει με 500: μία επιστροφή |

| Κινητό IRIS | Αποτέλεσμα |
|---|---|
| `69123456`**`01`** | Εγκρίνεται στον 3ο έλεγχο κατάστασης |
| `69123456`**`02`** | Ο πελάτης αρνείται |
| `69123456`**`03`** | Λήγει μετά από 3 ελέγχους |
| `69123456`**`04`** | Ανεπαρκές υπόλοιπο |
| `69123456`**`05`** | Ο 1ος έλεγχος επιστρέφει κομμένο XML, μετά έγκριση |
| άλλο, π.χ. `6912345600` | Εγκρίνεται στον 1ο έλεγχο |

### Σενάρια επίδειξης

1. Ως πελάτης: αναζήτηση Ηράκλειο → Πειραιάς, επιβάτες, «Προσθήκη στο καλάθι», πληρωμή με την
   αποθηκευμένη κάρτα. Εκδίδονται τα e-tickets.
2. Πληρωμή με IRIS `6912345601`. Η οθόνη δείχνει «Αναμονή έγκρισης…» και η αντίστροφη μέτρηση
   σταματά, γιατί οι θέσεις μένουν δεσμευμένες. Η πληρωμή εγκρίνεται μετά από 3 ελέγχους, έναν κάθε
   3 δευτερόλεπτα. Το «Εγκατάλειψη πληρωμής» αποδεσμεύει τις θέσεις· αν η πληρωμή εγκριθεί μετά,
   τα χρήματα επιστρέφονται αυτόματα.
3. Πληρωμή με την κάρτα `4000 0000 0000 9904` ή το IRIS `6912345602`. Το μήνυμα διαφέρει ανάλογα με
   τον λόγο της απόρριψης, και η κράτηση μένει δεσμευμένη για νέα προσπάθεια.
4. «Οι κρατήσεις μου» → ακύρωση. Η επιστροφή (BR-04) γίνεται στο μέσο της αρχικής πληρωμής.
5. Ως διαχειριστής: προσομοίωση με βήμα μίας ώρας. Δείχνει αιτήματα πρακτορείων, δελτία καιρού,
   καθυστερήσεις και ακυρώσεις δρομολογίων. Σε ακύρωση δρομολογίου επιστρέφεται το 100% και το
   τέλος (FR-PAY-03).

## Αρχιτεκτονική

| Πακέτο | Περιεχόμενο |
|---|---|
| `model` | «entity»: fleet, schedule, booking, users, agency, finance, notification, weather, policy. Δεν εξαρτάται από άλλο πακέτο |
| `controller` | «control»: account, booking, payment, agency (checks, priority), operations, notification, report, simulation, gui (controllers των οθονών και `ControllerFacade`) |
| `integration` | «boundary» προς τον server: `NetDataManager`, `GatewayException`, `Outbox`, adapters καιρού, πρακτορείων, πληρωμών και legacy |
| `persistence` | `DAOFactory` (Abstract Factory) με τις οικογένειες `FsDAOFactory` (αρχεία) και `InMemoryDAOFactory` |
| `view` | «boundary» Swing: `MainFrame`, customer, admin, employee |

Κανόνες εξαρτήσεων:

- **Ένα σημείο προς τον server.** Μόνο το `integration/NetDataManager` χρησιμοποιεί τον
  `MockServerClient`. Το JSON διαβάζεται και γράφεται με το `SimpleJson` της βιβλιοθήκης του μαθήματος
  (οδηγός §1, §8), στα αρχεία, στην εκκίνηση και στους adapters.
- **Μόνο μέσω διεπαφών.** Οι controllers βλέπουν τις υπηρεσίες μόνο μέσω των `WeatherService`,
  `AgencyService`, `PaymentProvider` και των DAO. Οι διεπαφές δηλώνουν `GatewayException` και όχι
  τύπους του mock.
- **Ένα όριο επαναλήψεων.** Το `NetDataManager` ξαναδοκιμάζει μόνο σε προσωρινό σφάλμα ή σε άκυρη
  απάντηση. Ο έλεγχος της απάντησης γίνεται μέσα στην επανάληψη, με τον reader του adapter.
- **Το δίκτυο εκτός Swing thread.** Οι κλήσεις γίνονται σε `SwingWorker`. Η προσομοίωση κρατά το
  κλείδωμα των δεδομένων μόνο στην τοπική επεξεργασία· η πληρωμή το κρατά μόνο πριν και μετά την
  κλήση στον πάροχο.

## Σχεδιαστικά μοτίβα (εργαστήρια)

| Εργαστήριο | Μοτίβο | Κλάσεις |
|---|---|---|
| 3–4 | MVC | Παθητικά views με `addButtonObserver`· `CustomerController`, `AdminController`, `EmployeeController` ως `ActionListener` |
| 5 | Adapter | `WeatherService` ← `MeteoSubAdapter`, `HnmsAdapter`· `PaymentProvider` ← `PelagosPayAdapter`, `ErmisGateAdapter` |
| 6 | Factory, Singleton | `TicketFactory`· `OperatingPolicy`, `SimulationClock` |
| 7 | DAO, Abstract Factory | `DAOFactory.getDAOFactory()` → `FsDAOFactory` / `InMemoryDAOFactory` και τα DAO τους |
| 8 | Strategy, Chain of Responsibility | `PriorityPolicy` (FIFO / COMMISSION / CREDIT) με `PriorityPolicyFactory`· `RefundStrategy` με `RefundStrategyFactory`· `AgencyCheck` → `SailingCheck` → `AvailabilityCheck` → `CreditCheck` |
| 9 | Prototype, Builder | `SailingTemplate.clone()`· `BookingBuilder` → `CustomerBookingBuilder`, `AgencyBookingBuilder` |
| 10 | Command, Observer, Monitor Object | `AdminCommand` (με αναίρεση), `CancellationCommand`, `NotificationCommand`· `SimulationObserver`· παύση και συνέχεια της προσομοίωσης με `wait` / `notifyAll` |

## Οδηγός mock services: πού εφαρμόζεται

- **Διαστήματα `(από, έως]`, έως 14 ημέρες.** Το τελευταίο επιτυχές σημείο προχωρά μόνο μετά από
  επιτυχία (`AgencyRequestProcessor`, `SimulationEngine`).
- **Μία επεξεργασία ανά αίτημα.** Κάθε `requestId` και `bulletin_id` επεξεργάζεται μία φορά, και το
  `supersedes` εφαρμόζεται. Άκυρο αίτημα γίνεται `REJECTED` αντί για σφάλμα.
- **Outbox για ό,τι δεν στάλθηκε.** Τα αποτελέσματα, οι δηλώσεις πωλήσεων και οι επιστροφές
  χρημάτων που δεν στάλθηκαν μένουν στο Outbox και ξαναστέλνονται στο επόμενο βήμα.
- **Πληρωμές χωρίς διπλή χρέωση.** Κάθε προσπάθεια έχει δικό της κλειδί: Idempotency-Key στο
  PelagosPay, `monadikos_kodikos` στο ErmisGate. Αν το αποτέλεσμα μείνει άγνωστο, η χρέωση
  αναζητείται (`pelagosFindCharges`, `ermisFindPayment`) πριν ενημερωθεί ο πελάτης. Το HTTP 402
  είναι απόρριψη και δεν ξαναδοκιμάζεται.
- **IRIS.** Ελέγχεται κάθε 3 δευτερόλεπτα σε `SwingWorker`, με δικό μας όριο αναμονής 2 λεπτών. Ένας
  έλεγχος που αποτυγχάνει σημαίνει άγνωστη κατάσταση, όχι απόρριψη. Όσο εκκρεμεί η πληρωμή, η
  δέσμευση δεν λήγει, και το μήνυμα προς τον πελάτη εξαρτάται από το `aitia`.
- **Επιστροφές στο αρχικό μέσο.** Γίνονται με την αναφορά του παρόχου που κρατά το καθολικό
  (`PELAGOS:ch_…`, `ERMIS:EG…`), με δικό τους κλειδί.
- **Χρόνος.** Στο καθολικό κάθε κίνηση γράφεται με την ώρα της προσομοίωσης.

## Tests

Δεν χρειάζονται δίκτυο ούτε αλλάζουν τα `data/db/`. Τρέχουν με
`java -cp "bin;lib/tucmock-client.jar" <κλάση>` και τερματίζουν με κωδικό 1 αν αποτύχει κάποιος
έλεγχος.

- `gr.tuc.tuclines.controller.gui.ControllerFacadeTest`
- `gr.tuc.tuclines.controller.operations.CheckInControllerTest`
- `gr.tuc.tuclines.controller.operations.WeatherPolicyEngineTest`
- `gr.tuc.tuclines.controller.simulation.SimulationEngineTest`
- `gr.tuc.tuclines.controller.simulation.SimulationFinalTest`
- `gr.tuc.tuclines.controller.simulation.SimulationIntegrationTest`
- `gr.tuc.tuclines.persistence.demo.Demo`
- Επιδείξεις: `gr.tuc.tuclines.controller.operations.ScheduleControllerDemo`,
  `gr.tuc.tuclines.controller.report.ReportGeneratorDemo`
