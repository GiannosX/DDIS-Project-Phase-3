package gr.tuc.tuclines.controller.operations;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import gr.tuc.tuclines.controller.notification.NotificationService;
import gr.tuc.tuclines.controller.payment.PaymentController;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.schedule.FareCategory;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingStatus;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * Επίδειξη Βήματος 6: εκτελεί κάθε μέθοδο του {@link ScheduleController} σε μικρά δεδομένα δοκιμής (χωρίς δίκτυο).
 * Τα NotificationService και PaymentController χρησιμοποιούνται ως stubs, οπότε οι κλήσεις τους εκτυπώνουν μόνο μία γραμμή.
 * Τερματίζει με κωδικό εξόδου 1 αν αποτύχει οποιοσδήποτε έλεγχος.
 */
public class ScheduleControllerDemo {

    private static int failures = 0;

    /** Εκτελεί τα σενάρια επίδειξης για τις λειτουργίες διαχείρισης προγράμματος. */
    public static void main(String[] args) {
        try {
            // Δεδομένα δοκιμής, αποθηκευμένα μέσω των DAOs (κωδικοί που δεν χρησιμοποιούνται από τα legacy αρχεία)
            DAOFactory dao = DAOFactory.getDAOFactory();
            Port a = new Port("DPA", "Demo port A");
            Port b = new Port("DPB", "Demo port B");
            Ship big = new Ship("BIG", "Big ship", 100, 50, 20, 10, 5, 0);
            Ship other = new Ship("BG2", "Second big ship", 100, 50, 20, 10, 5, 0);
            Ship small = new Ship("SML", "Small ship", 10, 10, 2, 2, 0, 0);
            Route route = new Route(a, b, 120);
            SailingTemplate t1 = new SailingTemplate("DT1", route, big, LocalTime.of(21, 0), "1010101",
                    LocalDate.of(2027, 6, 1), LocalDate.of(2027, 9, 30));
            dao.getPortDAO().storePort(a);
            dao.getPortDAO().storePort(b);
            dao.getShipDAO().storeShip(big);
            dao.getShipDAO().storeShip(other);
            dao.getShipDAO().storeShip(small);
            dao.getRouteDAO().storeRoute(route);
            dao.getSailingTemplateDAO().storeSailingTemplate(t1);

            ScheduleController controller = new ScheduleController(new NotificationService(), new PaymentController());

            System.out.println("--- FR-ADM-01: bulk creation from a template (Prototype)");
            LocalDate from = LocalDate.of(2027, 7, 5);   // Δευτέρα
            LocalDate to = LocalDate.of(2027, 7, 11);    // η επόμενη Κυριακή
            List<Sailing> created = controller.createSailings("DT1", "DT9", LocalTime.of(10, 0), from, to);
            check("4 sailings (Mon, Wed, Fri, Sun)", created.size() == 4);
            Sailing s = dao.getSailingDAO().loadSailing("DT9-20270705");
            check("DT9-20270705 stored, departs 10:00",
                    s != null && s.getScheduledDeparture().equals(LocalDateTime.of(2027, 7, 5, 10, 0)));
            check("new template DT9 stored", dao.getSailingTemplateDAO().loadSailingTemplate("DT9") != null);
            check("prototype DT1 unchanged (code, time, period)",
                    t1.getCode().equals("DT1") && t1.getDepartureTime().equals(LocalTime.of(21, 0))
                    && t1.getValidFrom().equals(LocalDate.of(2027, 6, 1)));
            check("same code twice is rejected",
                    controller.createSailings("DT1", "DT9", LocalTime.of(9, 0), from, to).isEmpty());
            check("unknown template is rejected",
                    controller.createSailings("NONE", "DT8", LocalTime.of(9, 0), from, to).isEmpty());
            check("period with end before start is rejected",
                    controller.createSailings("DT1", "DT7", LocalTime.of(9, 0), to, from).isEmpty());

            // Κρατήσεις στο DT9-20270705: 30 θέσεις καταστρώματος (πελάτης) και 5 αυτοκίνητα (πρακτορείο)
            LocalDateTime now = LocalDateTime.of(2027, 7, 1, 12, 0);
            Customer customer = new Customer("Demo Customer", "demo.customer@example.gr", "password123",
                    "6900000000", NotificationChannel.EMAIL);
            Booking b1 = Booking.forCustomer("DEMO01", s, customer, SalesChannel.WEB, now);
            b1.reserve(SeatCategory.DECK, 30);
            Agency agency = new Agency("DAGN", "Demo agency", 0.08, 10_000, 0);
            Booking b2 = Booking.forAgency("DEMO02", s, agency, "DAGN-0001", now);
            b2.reserve(VehicleType.CAR, 5);

            System.out.println("--- FR-ADM-02: ship change");
            check("SML rejected (30 deck seats do not fit in 10)", !controller.changeShip("DT9-20270705", "SML"));
            check("ship is still BIG", s.getShip() == big);
            check("BG2 accepted", controller.changeShip("DT9-20270705", "BG2"));
            check("ship is now BG2", s.getShip() == other);

            System.out.println("--- FR-ADM-05: capacities");
            check("deck 10 on BG2 rejected (bookings of DT9-20270705)",
                    !controller.setShipCapacity("BG2", 10, 50, 20, 10, 5));
            check("BG2 capacity restored to deck 100", other.getDeckSeats() == 100);
            check("deck 200 on BG2 accepted", controller.setShipCapacity("BG2", 200, 50, 20, 10, 5));
            check("negative capacity rejected", !controller.setShipCapacity("BG2", -1, 50, 20, 10, 5));
            check("cabin C1 added", controller.addCabin("BG2", "C1", 4));
            check("same cabin twice rejected", !controller.addCabin("BG2", "C1", 4));

            System.out.println("--- FR-ADM-06: fares");
            check("fare accepted", controller.setFare("DPA-DPB", FareCategory.DECK, Season.HIGH, 25.5));
            check("route has the new fare", route.findFare(FareCategory.DECK, Season.HIGH).getPrice() == 25.5);
            check("negative fare rejected", !controller.setFare("DPA-DPB", FareCategory.DECK, Season.HIGH, -1));
            check("unknown route rejected", !controller.setFare("XXX-YYY", FareCategory.DECK, Season.HIGH, 10));

            System.out.println("--- FR-ADM-07: time change (expect 1 customer and 1 agency notification)");
            LocalDateTime newTime = LocalDateTime.of(2027, 7, 5, 11, 30);
            check("time change accepted", controller.changeDepartureTime("DT9-20270705", newTime));
            check("estimated departure is 11:30", s.getEstimatedDeparture().equals(newTime));

            System.out.println("--- FR-ADM-08: cancellation (expect refundAll and 2 notifications)");
            check("cancellation accepted", controller.cancelSailing("DT9-20270705"));
            check("status is CANCELLED", s.getStatus() == SailingStatus.CANCELLED);
            check("second cancellation rejected", !controller.cancelSailing("DT9-20270705"));
            check("time change after cancellation rejected",
                    !controller.changeDepartureTime("DT9-20270705", newTime));
            check("unknown sailing rejected", !controller.cancelSailing("NONE-20270705"));
        } catch (Exception e) {
            e.printStackTrace();
            failures++;
        }

        System.out.println();
        if (failures == 0) {
            System.out.println("All checks passed.");
        } else {
            System.out.println(failures + " check(s) failed.");
            System.exit(1);
        }
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "OK    " : "FAIL  ") + name);
        if (!ok) {
            failures++;
        }
    }
}
