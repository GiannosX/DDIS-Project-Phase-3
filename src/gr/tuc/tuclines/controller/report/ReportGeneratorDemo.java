package gr.tuc.tuclines.controller.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.TransactionType;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * Επίδειξη Βήματος 7: μικρά δεδομένα δοκιμής με γνωστά ποσά, έπειτα εγγραφή των 5 αναφορών
 * μίας ημέρας στον φάκελο data/out/ και επαλήθευση ανάγνωσης. Εκτελείται από τη ρίζα του project (χωρίς δίκτυο).
 * Τερματίζει με κωδικό εξόδου 1 αν αποτύχει οποιοσδήποτε έλεγχος.
 */
public class ReportGeneratorDemo {

    private static int failures = 0;

    /** Εκτελεί τα σενάρια επίδειξης για τη δημιουργία και επαλήθευση των ημερήσιων αναφορών CSV. */
    public static void main(String[] args) {
        try {
            LocalDate day = LocalDate.of(2027, 7, 6);
            DAOFactory dao = DAOFactory.getDAOFactory();

            // Ένα πλοίο χωρίς καμπίνες, δύο δρομολόγια: DS1 αναχωρεί την ίδια ημέρα, DS2 την επόμενη
            Port a = new Port("DPA", "Demo port A");
            Port b = new Port("DPB", "Demo port B");
            Ship ship = new Ship("DSH", "Demo ship", 100, 50, 20, 10, 5, 0);
            Route route = new Route(a, b, 120);
            Sailing s1 = new Sailing("DS1-20270706", route, ship, null, LocalDateTime.of(day, LocalTime.of(21, 0)));
            Sailing s2 = new Sailing("DS2-20270707", route, ship, null, LocalDateTime.of(day.plusDays(1), LocalTime.of(9, 0)));
            dao.getSailingDAO().storeSailing(s1);
            dao.getSailingDAO().storeSailing(s2);

            Customer customer = new Customer("Demo Customer", "report.customer@example.gr", "password123",
                    "6900000000", NotificationChannel.EMAIL);
            LocalDateTime before = LocalDateTime.of(day.minusDays(1), LocalTime.of(9, 0));

            // Διαδικτυακή κράτηση (web): 30 θέσεις καταστρώματος, πληρωμή 120.00, επιστροφή 40.00 (αιτία με κόμμα)
            Booking web = Booking.forCustomer("DREP01", s1, customer, SalesChannel.WEB, before);
            web.reserve(SeatCategory.DECK, 30);
            new FinancialTransaction(TransactionType.PAYMENT, 120.00, at(day, 10), null, "PAY-1", web, null);
            new FinancialTransaction(TransactionType.REFUND, 40.00, at(day, 15), "partial, test", "REF-1", web, null);

            // Κράτηση εκδοτηρίου: πληρωμή 70.00 την προηγούμενη ημέρα (εκτός αναφορών) και 50.00 την ημέρα της αναφοράς, έπειτα αντιλογισμός (reversed)
            Booking office = Booking.forCustomer("DREP02", s1, customer, SalesChannel.BOOKING_OFFICE, before);
            new FinancialTransaction(TransactionType.PAYMENT, 70.00, before, null, "PAY-0", office, null);
            FinancialTransaction pay2 = new FinancialTransaction(TransactionType.PAYMENT, 50.00, at(day, 11), null, "PAY-2", office, null);
            pay2.reverse(at(day, 13), "wrong amount");

            // Κράτηση πρακτορείου: 5 αυτοκίνητα, χρέωση 200.00, προμήθεια 16.00, έπειτα εξόφληση 100.00 χωρίς κράτηση
            Agency agency = new Agency("DAGR", "Demo agency, Chania", 0.08, 10_000, 0);
            Booking ag = Booking.forAgency("DREP03", s1, agency, "DAGR-0001", before);
            ag.reserve(VehicleType.CAR, 5);
            agency.charge(200.00);
            new FinancialTransaction(TransactionType.AGENCY_CHARGE, 200.00, at(day, 12), null, null, ag, agency);
            new FinancialTransaction(TransactionType.COMMISSION, 16.00, at(day, 12), null, null, ag, agency);
            agency.credit(100.00);
            new FinancialTransaction(TransactionType.AGENCY_SETTLEMENT, 100.00, at(day, 18), null, "SET-1", null, agency);

            dao.getBookingDAO().storeBooking(web);
            dao.getBookingDAO().storeBooking(office);
            dao.getBookingDAO().storeBooking(ag);
            dao.getAgencyDAO().storeAgency(agency);

            check("all 5 reports written", ReportGenerator.writeDailyReports(day));

            System.out.println("--- FR-REP-01 sales");
            List<String> sales = read("sales_2027-07-06.csv");
            check("3 lines (WEB, BOOKING_OFFICE, AGENCY)", sales.size() == 4);
            check("WEB 1 sale 120.00", sales.contains("2027-07-06,DS1-20270706,DPA-DPB,WEB,1,120.00"));
            check("office: only the payment of the day (50.00)",
                    sales.contains("2027-07-06,DS1-20270706,DPA-DPB,BOOKING_OFFICE,1,50.00"));
            check("AGENCY 1 sale 200.00", sales.contains("2027-07-06,DS1-20270706,DPA-DPB,AGENCY,1,200.00"));

            System.out.println("--- FR-REP-02 refunds");
            List<String> refunds = read("refunds_2027-07-06.csv");
            check("1 refund, reason in quotes",
                    refunds.size() == 2 && refunds.get(1).equals("2027-07-06T15:00,DREP01,DS1-20270706,WEB,40.00,\"partial, test\",REF-1"));

            System.out.println("--- FR-REP-03 occupancy");
            List<String> occupancy = read("occupancy_2027-07-06.csv");
            check("only DS1 (DS2 departs the next day)", !String.join("\n", occupancy).contains("DS2"));
            check("DECK 30/100 = 30%", occupancy.contains(
                    "DS1-20270706,DPA-DPB,DSH,2027-07-06T21:00,SCHEDULED,DECK,30,100,30"));
            check("CAR 5/20 = 25%", occupancy.contains(
                    "DS1-20270706,DPA-DPB,DSH,2027-07-06T21:00,SCHEDULED,CAR,5,20,25"));
            check("no cabin lines (ship has no cabins)", !String.join("\n", occupancy).contains("CABIN"));

            System.out.println("--- FR-REP-04 agencies");
            List<String> agencies = read("agencies_2027-07-06.csv");
            check("balance 100.00, limit 10000.00, available 9900.00, commissions 16.00",
                    agencies.contains("2027-07-06,DAGR,\"Demo agency, Chania\",100.00,10000.00,9900.00,0.08,16.00"));

            System.out.println("--- FR-REP-05 ledger");
            List<String> ledger = read("ledger_2027-07-06.csv");
            check("7 transactions of the day", ledger.size() == 8);
            check("first is the 10:00 payment", ledger.get(1).startsWith("2027-07-06T10:00,PAYMENT,120.00,DREP01"));
            check("reversal of -50.00 included", String.join("\n", ledger).contains("REVERSAL,-50.00,DREP02"));
            check("settlement with no booking included", ledger.get(7).equals(
                    "2027-07-06T18:00,AGENCY_SETTLEMENT,100.00,,DAGR,,SET-1"));
            check("payment of the day before not included", !String.join("\n", ledger).contains("PAY-0"));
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

    private static LocalDateTime at(LocalDate day, int hour) {
        return LocalDateTime.of(day, LocalTime.of(hour, 0));
    }

    private static List<String> read(String fileName) throws IOException {
        return Files.readAllLines(Paths.get("data", "out", fileName), StandardCharsets.UTF_8);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "OK    " : "FAIL  ") + name);
        if (!ok) {
            failures++;
        }
    }
}
