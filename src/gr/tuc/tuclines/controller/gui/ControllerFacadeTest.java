package gr.tuc.tuclines.controller.gui;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.controller.payment.PaymentAttempt;
import gr.tuc.tuclines.integration.agency.AgencyService;
import gr.tuc.tuclines.integration.payment.FakePaymentProvider;
import gr.tuc.tuclines.integration.weather.WeatherService;
import gr.tuc.tuclines.model.agency.AgencyRequest;
import gr.tuc.tuclines.model.agency.AgencyResult;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.PassengerCategory;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.model.users.PortEmployee;
import gr.tuc.tuclines.model.weather.WeatherReport;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * Όσα κάνουν οι οθόνες, μέσα από το {@link ControllerFacade} και τους πραγματικούς controllers.
 * Χωρίς δίκτυο και χωρίς παράθυρα. Τερματίζει με κωδικό 1 αν αποτύχει κάποιος έλεγχος.
 */
public class ControllerFacadeTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final List<VehicleData> NO_VEHICLES = Collections.emptyList();
    private static int failures = 0;

    /** Κρατά τις δηλώσεις πωλήσεων αντί να τις στέλνει. */
    private static class FakeAgencyService implements AgencyService {
        final List<String> sales = new ArrayList<>();

        @Override
        public List<AgencyRequest> fetchRequests(LocalDateTime from, LocalDateTime to) {
            return Collections.emptyList();
        }

        @Override
        public void submitResults(List<AgencyResult> results) {
        }

        @Override
        public void declareSale(Booking booking, LocalDateTime occurredAt) {
            sales.add(booking.getCode() + " " + booking.getStatus());
        }
    }

    /** Εκτελεί σενάριο ολοκληρωμένου ελέγχου όλων των ροών μέσω του {@link ControllerFacade}. */
    public static void main(String[] args) {
        // ---- Δεδομένα ----
        DAOFactory dao = DAOFactory.getDAOFactory();
        Port her = new Port("HER", "Ηράκλειο");
        Port pir = new Port("PIR", "Πειραιάς");
        dao.getPortDAO().storePort(her);
        dao.getPortDAO().storePort(pir);
        Ship ely = new Ship("ELY", "Έλυρος", 100, 50, 10, 5, 2, 0);
        ely.addCabin("101", 2);
        Ship small = new Ship("SML", "Μικρό", 0, 1, 0, 0, 0, 0);
        dao.getShipDAO().storeShip(ely);
        dao.getShipDAO().storeShip(small);
        Route route = new Route(her, pir, 540);
        route.setFare(new Fare(FareCategory.DECK, Season.LOW, 34));
        route.setFare(new Fare(FareCategory.SEAT, Season.LOW, 44));
        route.setFare(new Fare(FareCategory.CABIN_2, Season.LOW, 145));
        route.setFare(new Fare(FareCategory.CAR, Season.LOW, 85));
        dao.getRouteDAO().storeRoute(route);
        SailingTemplate template = new SailingTemplate("T203", route, ely, LocalTime.of(21, 0), "1111111",
                LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 20));
        dao.getSailingTemplateDAO().storeSailingTemplate(template);
        for (Sailing s : template.generateSailings(template.getValidFrom(), template.getValidTo())) {
            dao.getSailingDAO().storeSailing(s);
        }

        FakeAgencyService agencyService = new FakeAgencyService();
        boolean[] weatherDown = {false};
        List<LocalDateTime> weatherFrom = new ArrayList<>();
        // Ένα απαγορευτικό στο Ηράκλειο στις 3/12, 20:00 – 23:00.
        WeatherService weather = (from, to) -> {
            LocalDateTime issued = LocalDateTime.of(2026, 12, 3, 10, 0);
            List<WeatherReport> reports = new ArrayList<>();
            weatherFrom.add(from);
            if (weatherDown[0]) {
                throw new IllegalStateException("connection refused");
            }
            if (issued.isAfter(from) && !issued.isAfter(to)) {
                reports.add(new WeatherReport("W1", her, issued, LocalDateTime.of(2026, 12, 3, 20, 0),
                        LocalDateTime.of(2026, 12, 3, 23, 0), -1, true));
            }
            return reports;
        };
        NotificationService notifications = new NotificationService();
        List<Notification> sent = new ArrayList<>();
        notifications.addListener(sent::add);
        ControllerFacade facade = new ControllerFacade(notifications, new FakePaymentProvider(), agencyService, weather);
        facade.setSimulationPeriod(START, START.plusDays(3));
        DemoData.load(facade);
        check("past sailings are completed from the start",
                dao.getSailingDAO().loadSailing("T203-20261125").getStatus() == SailingStatus.COMPLETED);

        // ---- Λογαριασμοί ----
        fails("wrong password", "Λάθος email ή κωδικός.", () -> facade.loginCustomer("demo@tuclines.gr", "wrongpass"));
        fails("short password in Greek", "Ο κωδικός πρέπει να έχει τουλάχιστον 8 χαρακτήρες.",
                () -> facade.register("Νέος Πελάτης", "new@example.gr", "123", "6900000000", NotificationChannel.SMS));
        Customer demo = facade.loginCustomer("demo@tuclines.gr", "demo12345");
        PaymentMethod card = demo.getPaymentMethods().get(0);

        // ---- Αναζήτηση, κράτηση, πληρωμή ----
        Sailing dec1 = only(facade.search(her, pir, LocalDate.of(2026, 12, 1)));
        Sailing dec3 = only(facade.search(her, pir, LocalDate.of(2026, 12, 3)));
        Sailing dec10 = only(facade.search(her, pir, LocalDate.of(2026, 12, 10)));
        check("search finds the sailing of the day", dec1.getId().equals("T203-20261201"));
        fails("same port", "Το λιμάνι αναχώρησης και άφιξης είναι το ίδιο.",
                () -> facade.search(her, her, LocalDate.of(2026, 12, 1)));

        List<PassengerData> two = List.of(
                new PassengerData("Γιώργος Δημητρίου", "AK123456", PassengerCategory.NONE, SeatCategory.SEAT, null, false, null),
                new PassengerData("Ελένη Δημητρίου", "AM654321", PassengerCategory.NONE, SeatCategory.SEAT, null, false, null));
        List<VehicleData> car = List.of(new VehicleData(VehicleType.CAR, "ΗΡΚ-4521", 0, "Γιώργος Δημητρίου"));
        Booking b1 = facade.hold(demo, dec1, two, car);
        check("hold takes the seats", b1.getStatus() == BookingStatus.HELD && dec1.availableSeats(SeatCategory.SEAT) == 48);
        check("cost = 2 x 44 + 85 + 3 x 1.50", facade.cost(b1).total == 177.5 && facade.cost(b1).tickets == 3);
        check("unknown promo code", !facade.applyPromo(b1, "NOPE"));
        check("TUC10 lowers the total", facade.applyPromo(b1, "tuc10") && facade.cost(b1).total < 177.5);
        pay(facade, b1, card);
        check("paid with 3 tickets", b1.getStatus() == BookingStatus.PAID && b1.getTickets().size() == 3);
        check("one e-ticket notification", count(sent, NotificationType.E_TICKET) == 1);
        check("sale declared once", agencyService.sales.size() == 1);

        List<PassengerData> cabin = List.of(new PassengerData("Άννα Νέα", "AA1", PassengerCategory.NONE,
                SeatCategory.CABIN_2, null, false, ely.getCabins().get(0)));
        Booking b2 = facade.hold(demo, dec10, cabin, NO_VEHICLES);
        check("the cabin is no longer offered", facade.availableCabins(dec10, SeatCategory.CABIN_2).isEmpty());
        fails("the same cabin twice", null, () -> facade.hold(demo, dec10, cabin, NO_VEHICLES));
        facade.expireHold(b2);
        check("released hold gives the cabin back", facade.availableCabins(dec10, SeatCategory.CABIN_2).size() == 1);

        // ---- Ακύρωση από τον πελάτη (BR-04: > 7 ημέρες → 90% του ναύλου) ----
        Booking b3 = facade.hold(demo, dec10, two.subList(0, 1), NO_VEHICLES);
        pay(facade, b3, card);
        double preview = facade.refundPreview(b3);
        check("refund preview is 90% of 44", preview == 39.6);
        check("refund equals the preview", facade.cancelBooking(b3) == preview && b3.getStatus() == BookingStatus.CANCELLED);
        check("one refund notification", count(sent, NotificationType.REFUND) == 1);
        fails("cancel twice", null, () -> facade.cancelBooking(b3));

        // ---- Διαχειριστής: αλλαγές και αναίρεση ----
        LocalDateTime oldTime = dec3.getEstimatedDeparture();
        check("small ship rejected for booked sailing", !facade.changeSailingShip(dec1, small));
        check("ship changed", facade.changeSailingShip(dec3, small) && dec3.getShip() == small);
        facade.changeSailingTime(dec3, oldTime.plusMinutes(30));
        check("the initial state and two changes in the history", facade.changeHistory().size() == 3);
        facade.undoChanges(1);
        check("undo after the first change: the time is back, the ship stays",
                dec3.getEstimatedDeparture().equals(oldTime) && dec3.getShip() == small
                && facade.changeHistory().size() == 2);
        fails("nothing after the last change", null, () -> facade.undoChanges(1));
        facade.undoChanges(0);
        check("undo after position 0: only the initial state is left", dec3.getShip() == ely
                && facade.changeHistory().equals(List.of("Αρχική κατάσταση")));

        // ---- Διαχειριστής: χωρητικότητα, ναύλοι, νέα δρομολόγια ----
        facade.changeCapacity(ely, 100, 60, 10, 5, 2);
        facade.changeFare(route, FareCategory.SEAT, Season.LOW, 50);
        check("new capacity and fare", dec3.availableSeats(SeatCategory.SEAT) == 60
                && route.findFare(FareCategory.SEAT, Season.LOW).getPrice() == 50);
        check("an issued ticket keeps its price", b1.getTickets().get(0).getFare() == 44);
        fails("capacity below the bookings", null, () -> facade.changeCapacity(ely, 100, 1, 10, 5, 2));
        fails("negative fare", null, () -> facade.changeFare(route, FareCategory.SEAT, Season.LOW, -1));
        facade.undoChanges(0);
        check("undo restores capacity and fare", ely.getNumberedSeats() == 50
                && route.findFare(FareCategory.SEAT, Season.LOW).getPrice() == 44);
        check("sailings from a copy of the template", facade.createSailings(template, "t205", LocalTime.of(9, 30),
                LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 23)) == 3);
        check("the new sailing can be found", only(facade.search(her, pir, LocalDate.of(2026, 12, 22))).getId()
                .equals("T205-20261222"));
        check("the prototype did not change", template.getCode().equals("T203")
                && template.getDepartureTime().equals(LocalTime.of(21, 0)));
        fails("the same code twice", "Υπάρχει ήδη πρότυπο με κωδικό T205.", () -> facade.createSailings(template,
                "T205", LocalTime.of(9, 30), LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 23)));
        fails("sailings in the past", null, () -> facade.createSailings(template, "T206", LocalTime.of(9, 30),
                LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 23)));
        fails("limits in Greek", "Το όριο δωρεάν ακύρωσης δεν μπορεί να ξεπερνά το όριο ακύρωσης του δρομολογίου.",
                () -> facade.updatePolicy(60, 90, 8, 15, "FIFO"));

        Booking b4 = facade.hold(demo, dec10, two.subList(0, 1), NO_VEHICLES);
        pay(facade, b4, card);
        facade.delaySailing(dec10, dec10.getScheduledDeparture().plusMinutes(100));
        check("delay of 100' gives a full refund", dec10.getStatus() == SailingStatus.DELAYED
                && facade.refundPreview(b4) == 45.5);
        check("cancelled sailing refunds one booking", facade.cancelSailing(dec10) == 1
                && dec10.getStatus() == SailingStatus.CANCELLED && b4.getStatus() == BookingStatus.CANCELLED);
        check("customer notified of the cancellation", count(sent, NotificationType.CANCELLATION) == 1);

        // ---- Προσομοίωση και check-in ----
        PortEmployee employee = facade.loginEmployee("heraklion@tuclines.gr", "port12345");
        PortEmployee piraeus = facade.loginEmployee("piraeus@tuclines.gr", "port12345");
        fails("check-in before it opens", "Το check-in δεν είναι ανοιχτό αυτή την ώρα.",
                () -> facade.checkInPassenger(employee, b1.getPassengers().get(0)));

        Booking held = facade.hold(demo, dec3, two.subList(0, 1), NO_VEHICLES);
        facade.startSimulation(START, START.plusDays(3));
        List<String> first = facade.step();
        check("the first step expires the old hold", held.getStatus() == BookingStatus.EXPIRED
                && first.contains("  Λήξη δέσμευσης κράτησης " + held.getCode()));
        check("the first step does not list past sailings", first.size() == 2);

        // Workflow §5: χωρίς καιρό το βήμα συνεχίζει με τα τελευταία γνωστά δελτία,
        // και το επόμενο βήμα ζητά ξανά το διάστημα από την τελευταία επιτυχία.
        weatherDown[0] = true;
        List<String> down = facade.step();
        check("weather service down: the step goes on", facade.currentTime().equals(START.plusHours(2))
                && down.stream().anyMatch(line -> line.contains("Η υπηρεσία καιρού δεν απάντησε")));
        weatherDown[0] = false;
        facade.step();
        check("the next step asks the weather again from the last success",
                weatherFrom.get(weatherFrom.size() - 1).equals(START.plusHours(1)));

        stepUntil(facade, START.plusHours(18));
        check("check-in opened 3 hours before", dec1.getStatus() == SailingStatus.CHECK_IN_OPEN);
        check("check-in reminder sent", count(sent, NotificationType.CHECK_IN_REMINDER) == 1);
        check("the reminder has the time of its step", sent.stream().anyMatch(
                n -> n.getType() == NotificationType.CHECK_IN_REMINDER && START.plusHours(18).equals(n.getSentAt())));
        check("the employee sees the sailing", facade.sailingsFor(employee).contains(dec1));
        check("the employee sees 2 passengers and 1 vehicle", facade.passengersOf(employee, dec1).size() == 2
                && facade.vehiclesOf(employee, dec1).size() == 1);
        fails("another port sees nothing (NFR-08)", null, () -> facade.passengersOf(piraeus, dec1));
        facade.checkInPassenger(employee, b1.getPassengers().get(0));
        facade.checkInVehicle(employee, b1.getVehicles().get(0));
        check("passenger and vehicle boarded", b1.getPassengers().get(0).isBoarded() && b1.getVehicles().get(0).isBoarded());
        fails("no second check-in", null, () -> facade.checkInPassenger(employee, b1.getPassengers().get(0)));

        stepUntil(facade, START.plusHours(21));
        check("booking completed at departure", dec1.getStatus() == SailingStatus.DEPARTED
                && b1.getStatus() == BookingStatus.COMPLETED);

        // ---- Παύση: ένα νήμα περιμένει στην awaitTurn μέχρι τη «Συνέχεια» (Monitor Object) ----
        facade.pauseSimulation();
        Thread runner = new Thread(() -> {
            facade.awaitTurn();
            facade.step();
        });
        runner.start();
        waitFor(() -> runner.getState() == Thread.State.WAITING);
        check("the paused simulation waits", runner.getState() == Thread.State.WAITING
                && facade.currentTime().equals(START.plusHours(21)));
        Booking paused = facade.hold(demo, dec3, two.subList(0, 1), NO_VEHICLES);
        check("the other screens work while it is paused", paused.getStatus() == BookingStatus.HELD);
        facade.resumeSimulation();
        waitFor(() -> !runner.isAlive());
        check("it goes on after resume", facade.currentTime().equals(START.plusHours(22)));

        Booking b5 = facade.hold(demo, dec3, two.subList(0, 1), NO_VEHICLES);
        pay(facade, b5, card);
        List<String> log = stepUntil(facade, LocalDateTime.of(2026, 12, 3, 10, 0));
        check("daily reports are written at the end of each day",
                log.contains("  Ημερήσιες αναφορές 01/12 στον φάκελο data/out")
                && new File("data/out/sales_2026-12-01.csv").isFile()
                && new File("data/out/ledger_2026-12-02.csv").isFile());
        check("the ban delays the sailing to 23:00", dec3.getStatus() == SailingStatus.DELAYED
                && dec3.getEstimatedDeparture().getHour() == 23);
        check("the delay is in the log",
                log.contains("  T203-20261203: SCHEDULED → DELAYED νέα αναχώρηση 03/12 23:00 (δωρεάν ακύρωση)"));
        check("delay notification with the new time and the rights", sent.stream().anyMatch(
                n -> n.getType() == NotificationType.DELAY && n.getText().contains("03/12/2026 23:00")
                        && n.getText().contains("100%")));
        fails("the simulation does not go back", null, () -> facade.startSimulation(START, START.plusDays(1)));

        // ---- Αποσύνδεση ----
        check("my bookings", facade.myBookings(demo).contains(b1));
        facade.logout();
        fails("no access after logout (NFR-08)", null, () -> facade.myBookings(demo));

        System.out.println();
        System.out.println(failures == 0 ? "All checks passed." : failures + " check(s) failed.");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** Προχωρά την προσομοίωση ωριαία μέχρι τη δοθείσα ώρα, συλλέγοντας τις γραμμές log. */
    private static List<String> stepUntil(ControllerFacade facade, LocalDateTime time) {
        List<String> lines = new ArrayList<>();
        while (facade.currentTime().isBefore(time)) {
            lines.addAll(facade.step());
        }
        return lines;
    }

    /** Περιμένει το άλλο νήμα, το πολύ 5 δευτερόλεπτα. */
    private static void waitFor(BooleanSupplier condition) {
        for (int i = 0; i < 500 && !condition.getAsBoolean(); i++) {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /** Πληρωμή με την αποθηκευμένη κάρτα: ο FakePaymentProvider την εγκρίνει αμέσως. */
    private static void pay(ControllerFacade facade, Booking booking, PaymentMethod card) {
        PaymentAttempt attempt = facade.startPayment(booking, card, "123");
        if (attempt.getState() != PaymentAttempt.State.PAID) {
            throw new IllegalStateException("Payment of " + booking.getCode() + ": " + attempt.getMessage());
        }
    }

    /** Επιστρέφει το μοναδικό δρομολόγιο της λίστας, ή πετά εξαίρεση αν δεν είναι ακριβώς ένα. */
    private static Sailing only(List<Sailing> sailings) {
        if (sailings.size() != 1) {
            throw new IllegalStateException("Expected one sailing, found " + sailings.size());
        }
        return sailings.get(0);
    }

    /** Μετρά πόσες ειδοποιήσεις συγκεκριμένου τύπου έχουν σταλεί. */
    private static int count(List<Notification> sent, NotificationType type) {
        return (int) sent.stream().filter(n -> n.getType() == type).count();
    }

    /** Η ενέργεια πρέπει να αποτύχει, με αυτό το μήνυμα προς τον χρήστη (null = οποιοδήποτε). */
    private static void fails(String name, String message, Runnable action) {
        try {
            action.run();
            check(name + " (no exception)", false);
        } catch (RuntimeException e) {
            String shown = UserMessages.of(e);
            check(name + " -> " + shown, message == null || message.equals(shown));
        }
    }

    /** Καταγράφει το αποτέλεσμα (PASS/FAIL) ενός ελέγχου και αυξάνει τον μετρητή αποτυχιών. */
    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS: " : "FAIL: ") + name);
        if (!ok) {
            failures++;
        }
    }
}
