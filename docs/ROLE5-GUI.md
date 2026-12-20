# Ρόλος 5 — GUI & Ειδοποιήσεις

Καλύπτει: FR-OPS-06..09, FR-SIM-03, NFR-01, NFR-02, storyboards (Φάση ΙΙ, Μέρος 7).

## Εκκίνηση
Run στο `App.java`. Ανοίγει η αρχική οθόνη (επιλογή ρόλου). Λογαριασμοί δοκιμής:

| Ρόλος | Email | Κωδικός |
|---|---|---|
| Πελάτης | demo@tuclines.gr | demo12345 |
| Υπάλληλος (Χανιά) | chania@tuclines.gr | port12345 |
| Διαχειριστής | admin@tuclines.gr | admin12345 |

Κωδικοί προσφοράς: `TUC10` (−10%), `WELCOME5` (−5 €). Κάρτα δοκιμής: `4111 1111 1111 1111`.

## Δομή (MVC όπως στο εργαστήριο)
| Στρώμα | Αρχεία | Ρόλος στο MVC |
|---|---|---|
| View | `view/MainFrame`, `view/customer/*`, `view/employee/*`, `view/admin/*`, `view/Ui` | Παθητικά `JPanel`: πεδία, getters, `showXxx(...)`, `addButtonObserver(ActionListener)` / `addComboObserver(ItemListener)`. Καμία λογική. |
| Controller | `controller/gui/AppController`, `CustomerController`, `EmployeeController`, `AdminController` | `ActionListener` με `switch` στο `getActionCommand()`, όπως ο `AppController` του εργαστηρίου. |
| Facade | `controller/gui/TucLinesFacade` (+ `DemoFacade`) | Το μόνο σημείο από το οποίο οι οθόνες ζητούν δεδομένα. |
| Ειδοποιήσεις | `controller/notification/NotificationService`, `ChannelSender`, `SmsChannel`, `EmailChannel`, `InAppChannel` | Strategy ανά κανάλι. Κάθε ειδοποίηση γίνεται `Notification` (ιστορικό, FR-OPS-07). |

Το πακέτο `controller/gui` είναι νέο και ανήκει στον ρόλο 5.

## Συμβόλαιο NotificationService (για ρόλους 3, 4)
```java
notify(NotificationType type, Booking booking, String text)        // προς τον πελάτη, στο κανάλι του
notifyAgencies(NotificationType type, Sailing sailing, String text) // προς όλα τα πρακτορεία (FR-OPS-09)
// Έτοιμα μηνύματα:
notifyDisruption(DELAY | TIME_CHANGE | CANCELLATION | DISRUPTION_WARNING, sailing) // FR-OPS-06/09
notifyCheckInOpen(sailing)   // FR-OPS-08
notifyETicket(booking)       // FR-BK-09
notifyRefund(booking, amount)
addListener(Consumer<Notification>) // η SimulationView δείχνει τις ειδοποιήσεις κάθε βήματος (FR-SIM-03)
```
Κατασκευή: `new NotificationService(daoFactory.getAgencyDAO())`.

## Ψεύτικα δεδομένα → πραγματικοί controllers
Μέχρι να έρθουν οι controllers των ρόλων 3 και 4, οι οθόνες τρέχουν με το `DemoFacade`
(λιμάνια, πλοία, δρομολόγια 14 ημερών, δύο κρατήσεις του demo πελάτη, ένα δρομολόγιο σε 2 ώρες
με ανοιχτό check-in). Οι κανόνες (εκπτώσεις, τέλη, επιστροφές, μεταβάσεις) τρέχουν ήδη από τα entities.

Όταν είναι έτοιμοι οι `BookingController`, `PaymentController`, `AccountController`,
`CheckInController`, `ScheduleController`, `SimulationEngine`:
1. Νέα κλάση `ControllerFacade implements TucLinesFacade` που καλεί τις μεθόδους των συμβολαίων.
2. Στο `App.java` αλλάζει μόνο η γραμμή `TucLinesFacade facade = new DemoFacade(...)`.

Οι οθόνες και οι GUI controllers δεν αλλάζουν.

## Κανόνες του καταμερισμού
- **SwingWorker**: αναζήτηση, πληρωμή και προσομοίωση τρέχουν εκτός Swing thread. Η προσομοίωση
  δημοσιεύει κάθε βήμα με `publish` και έχει «Διακοπή».
- **NFR-01**: κράτηση σε 5 βήματα, με ένδειξη «Βήμα x από 5»: αναζήτηση/επιλογή → επιβάτες → πληρωμή → e-tickets.
- **NFR-02**: Προβολή → «Μεγάλα γράμματα» μεγαλώνει όλα τα γράμματα και τις γραμμές των πινάκων.
- **FR-BK-05**: αντίστροφη μέτρηση 15' στην πληρωμή. Στο 0 η κράτηση λήγει και οι θέσεις αποδεσμεύονται.
