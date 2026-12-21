package gr.tuc.tuclines.controller.gui;

import java.time.LocalDate;
import java.time.YearMonth;

import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.finance.PromoType;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.users.Administrator;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.model.users.PortEmployee;

/**
 * Λογαριασμοί δοκιμής και κωδικοί προσφοράς. Το παλιό πρόγραμμα δεν έχει διαχειριστές, υπαλλήλους
 * ή προσφορές, και οι πελάτες του PELATES.DAT δεν έχουν κωδικό που να γνωρίζει κάποιος.
 */
public final class DemoData {

    /** Εμφανίζεται στην αρχική οθόνη, για να ξέρει ο χρήστης με τι να συνδεθεί. */
    public static final String ACCOUNTS =
            "Πελάτης: demo@tuclines.gr / demo12345"
            + "   ·   Υπάλληλος: chania@, heraklion@ ή piraeus@tuclines.gr / port12345"
            + "   ·   Διαχειριστής: admin@tuclines.gr / admin12345"
            + "   ·   Κωδικοί προσφοράς: TUC10, WELCOME5";

    /** Βοηθητική κλάση — δεν αρχικοποιείται. */
    private DemoData() {
    }

    /** Καλείται μετά τη φόρτωση των λιμανιών. */
    public static void load(ControllerFacade facade) {
        facade.addAdministrator(new Administrator("Διαχειριστής TUC Lines", "admin@tuclines.gr", "admin12345",
                "Επιχειρήσεις"));
        for (Port port : facade.getPorts()) {
            switch (port.getCode()) {
                case "CHQ":
                    facade.addEmployee(new PortEmployee("Μαρία Παπαδάκη", "chania@tuclines.gr", "port12345", "E-001", port));
                    break;
                case "HER":
                    facade.addEmployee(new PortEmployee("Νίκος Σταυρακάκης", "heraklion@tuclines.gr", "port12345", "E-002", port));
                    break;
                case "PIR":
                    facade.addEmployee(new PortEmployee("Άννα Γεωργίου", "piraeus@tuclines.gr", "port12345", "E-003", port));
                    break;
                default:
                    break;
            }
        }

        LocalDate validUntil = facade.currentTime().toLocalDate().plusYears(1);
        facade.addPromoCode(new PromoCode("TUC10", PromoType.PERCENTAGE, 10, validUntil));
        facade.addPromoCode(new PromoCode("WELCOME5", PromoType.FIXED_AMOUNT, 5, validUntil));

        if (facade.hasCustomer("demo@tuclines.gr")) {
            return; // συνέχεια από τα αρχεία: ο πελάτης δοκιμής υπάρχει ήδη
        }
        facade.register("Γιώργος Δημητρίου", "demo@tuclines.gr", "demo12345", "6912345678",
                NotificationChannel.IN_APP);
        Customer demo = facade.loginCustomer("demo@tuclines.gr", "demo12345");
        // Δοκιμαστικά στοιχεία του οδηγού §5.1: η κάρτα εγκρίνεται αμέσως, το κινητό IRIS στον 3ο έλεγχο.
        facade.addPaymentMethod(demo, new PaymentMethod(PaymentType.CARD, "4000 0000 0000 0002",
                "GIORGOS DIMITRIOU", YearMonth.of(2030, 12)));
        facade.addPaymentMethod(demo, new PaymentMethod(PaymentType.IRIS, "6912345601"));
        facade.logout();
    }
}
