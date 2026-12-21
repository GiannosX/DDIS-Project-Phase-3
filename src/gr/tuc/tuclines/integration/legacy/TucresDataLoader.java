package gr.tuc.tuclines.integration.legacy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.fleet.Port;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.policy.BusinessRules;
import gr.tuc.tuclines.model.schedule.Fare;
import gr.tuc.tuclines.model.schedule.Route;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.schedule.SailingTemplate;
import gr.tuc.tuclines.model.schedule.Season;
import gr.tuc.tuclines.model.users.Customer;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * [Εκτός πεδίου (out of scope)] Φορτώνει τα legacy αρχεία .DAT στα DAO (NFR-10, ReadMe §2).
 * Κάθε εσφαλμένη γραμμή καταγράφεται στο log ως "FILE line N: reason" και παραλείπεται, χωρίς διακοπή (crash).
 * Στο τέλος, η getSummary() δίνει loaded / rejected ανά αρχείο.
 * <p>
<<<<<<< HEAD
 * Usage: {@code new TucresDataLoader().run(gateway);}
=======
 * Χρήση: {@code new LegacyImporter().run(gateway);}
>>>>>>> 2631b01b1771004dab1b360c729768d27dc3b75c
 */
public class TucresDataLoader {

    // [ReadMe §2] σειρά εξάρτησης: κάθε αρχείο χρησιμοποιεί κωδικούς από τα προηγούμενα αρχεία
    private static final String[] FILES = {"LIMENES.DAT", "PLOIA.DAT", "THESEIS.DAT", "GRAMMES.DAT",
            "EPOXES.DAT", "TIMES.DAT", "PROGRAMMA.DAT", "PRAKTOREIA.DAT", "PELATES.DAT"};

    private final DAOFactory dao = DAOFactory.getDAOFactory();
    private final List<String> log = new ArrayList<>();
    private final List<String> summary = new ArrayList<>();
    private final Map<String, Season> seasons = new HashMap<>();   // από το EPOXES.DAT

    /** Κατεβάζει τα αρχεία από τον mock server και τα εισάγει. */
    public void run(NetDataManager gateway) {
        Map<String, String> texts = new HashMap<>();
        for (String name : FILES) {
            try {
                texts.put(name, gateway.getLegacyExport(name));
            } catch (NetDataManager.GatewayException e) {
                log.add(name + ": could not download (" + e.getMessage() + ")");
            }
        }
        run(texts);
    }

    /** Εισάγει τα δοσμένα κείμενα αρχείων (όνομα αρχείου → κείμενο). Αρχεία που λείπουν παραλείπονται. */
    public void run(Map<String, String> texts) {
        for (String name : FILES) {
            if (!texts.containsKey(name)) {
                summary.add(name + ": not imported");
                continue;
            }
            int loaded = 0;
            int rejected = 0;
            List<Map<String, String>> rows = TucresParser.parse(name, texts.get(name), log);
            for (Map<String, String> row : rows) {
                try {
                    importRow(name, row);
                    loaded++;
                } catch (RuntimeException e) {
                    // ποτέ crash: καταγραφή στο log (file, line, reason) και συνέχεια
                    log.add(name + " line " + row.get("#LINE") + ": " + e.getMessage());
                    rejected++;
                }
            }
            summary.add(name + ": " + loaded + " loaded, " + rejected + " rejected");
        }
    }

    /** Δρομολογεί την εισαγωγή μιας γραμμής στη μέθοδο του αντίστοιχου αρχείου. */
    private void importRow(String file, Map<String, String> r) {
        switch (file) {
            case "LIMENES.DAT":    importPort(r); break;
            case "PLOIA.DAT":      importShip(r); break;
            case "THESEIS.DAT":    importSeat(r); break;
            case "GRAMMES.DAT":    importRoute(r); break;
            case "EPOXES.DAT":     importSeason(r); break;
            case "TIMES.DAT":      importFare(r); break;
            case "PROGRAMMA.DAT":  importTemplate(r); break;
            case "PRAKTOREIA.DAT": importAgency(r); break;
            case "PELATES.DAT":    importCustomer(r); break;
        }
    }

    // KOD;ONOMA;NISI;ENERGO
    private void importPort(Map<String, String> r) {
        dao.getPortDAO().storePort(new Port(r.get("KOD"), r.get("ONOMA")));
    }

    // KOD;ONOMA;TYPOS;KATASTROMA;THESEIS;KAMP4;KAMP2;IX;MOTO;FORTIGA;SE_YPIRESIA
    private void importShip(Map<String, String> r) {
        // [BR-05] μόνο το Αραδαίνα (ARA) ακυρώνεται από 7 Bf· 0 = χωρίς όριο
        int beaufortLimit = r.get("KOD").equals("ARA") ? 7 : 0;
        dao.getShipDAO().storeShip(new Ship(r.get("KOD"), r.get("ONOMA"),
                Integer.parseInt(r.get("KATASTROMA")), Integer.parseInt(r.get("THESEIS")),
                Integer.parseInt(r.get("IX")), Integer.parseInt(r.get("MOTO")),
                Integer.parseInt(r.get("FORTIGA")), beaufortLimit));
    }

    // PLOIO;KATIGORIA;ARITHMOS;KLINES;KONTA_ANELKYSTIRA
    private void importSeat(Map<String, String> r) {
        Ship ship = findShip(r.get("PLOIO"));
        if (r.get("KATIGORIA").startsWith("ΚΑΜΠΙΝΑ")) {
            ship.addCabin(r.get("ARITHMOS"), Integer.parseInt(r.get("KLINES")));
            dao.getShipDAO().storeShip(ship);
        }
        // γραμμές θέσεων: οι θέσεις μετρώνται στο PLOIA.DAT (THESEIS), το μοντέλο δεν έχει αντικείμενα θέσεων
    }

    // KOD;LIMANI_A;LIMANI_B;DIARKEIA_LEPTA;SYNITHES_PLOIO
    private void importRoute(Map<String, String> r) {
        Port a = findPort(r.get("LIMANI_A"));
        Port b = findPort(r.get("LIMANI_B"));
        int minutes = Integer.parseInt(r.get("DIARKEIA_LEPTA"));
        // το PROGRAMMA χρησιμοποιεί και τις δύο κατευθύνσεις (AB και BA), άρα ένα Route ανά κατεύθυνση: CHQ-PIR και PIR-CHQ
        dao.getRouteDAO().storeRoute(new Route(a, b, minutes));
        dao.getRouteDAO().storeRoute(new Route(b, a, minutes));
    }

    // EPOXI;APO_HHMM;EOS_HHMM  (οι ημερομηνίες συμφωνούν με το BR-07, που ήδη χρησιμοποιεί η Season.of)
    // Τα ελληνικά strings σε αυτή την κλάση είναι δεδομένα: πρέπει να ταιριάζουν επακριβώς με τα αρχεία .DAT.
    private void importSeason(Map<String, String> r) {
        switch (r.get("EPOXI")) {
            case "ΥΨΗΛΗ":  seasons.put("ΥΨΗΛΗ", Season.HIGH); break;
            case "ΧΑΜΗΛΗ": seasons.put("ΧΑΜΗΛΗ", Season.LOW); break;
            default: throw new IllegalArgumentException("unknown season");
        }
    }

    // GRAMMI;EPOXI;KATIGORIA;TIMI_EUR
    private void importFare(Map<String, String> r) {
        if (r.get("KATIGORIA").equals("ΤΕΛΟΣ_ΥΠΗΡΕΣΙΑΣ")) {
            // [FR-BK-03] το τέλος είναι 1,50 € στο νέο σύστημα, όχι η legacy τιμή
            log.add("TIMES.DAT line " + r.get("#LINE") + ": legacy fee " + r.get("TIMI_EUR")
                    + " ignored, the fee stays " + BusinessRules.TICKET_FEE + " (FR-BK-03)");
            return;
        }
        Season season = seasons.get(r.get("EPOXI"));
        if (season == null) {
            throw new IllegalArgumentException("unknown season");
        }
        Route route = findRoute(r.get("GRAMMI"));
        Route back = findRoute(reverse(r.get("GRAMMI")));
        Fare fare = new Fare(TucresParser.category(r.get("KATIGORIA")), season, TucresParser.decimal(r.get("TIMI_EUR")));
        route.setFare(fare);
        back.setFare(new Fare(fare.getCategory(), fare.getSeason(), fare.getPrice()));
        dao.getRouteDAO().storeRoute(route);
        dao.getRouteDAO().storeRoute(back);
    }

    // KOD;GRAMMI;KATEYTHYNSI;PLOIO;ANAXORISI;IMERES_DTTPPSK;APO;EOS
    private void importTemplate(Map<String, String> r) {
        String routeCode = r.get("KATEYTHYNSI").equals("BA") ? reverse(r.get("GRAMMI")) : r.get("GRAMMI");
        SailingTemplate template = new SailingTemplate(r.get("KOD"), findRoute(routeCode),
                findShip(r.get("PLOIO")), TucresParser.time(r.get("ANAXORISI")), r.get("IMERES_DTTPPSK"),
                TucresParser.date(r.get("APO")), TucresParser.date(r.get("EOS")));
        dao.getSailingTemplateDAO().storeSailingTemplate(template);

        // τα δρομολόγια (sailings) του προτύπου, με sailingId <code>-<YYYYMMDD> (ReadMe §3.1)
        for (Sailing sailing : template.generateSailings(template.getValidFrom(), template.getValidTo())) {
            dao.getSailingDAO().storeSailing(sailing);
        }
    }

    // KOD;EPONYMIA;AFM;EMAIL;TILEFONO;PROMITHEIA_POSOSTO;ORIO_PISTOSIS
    private void importAgency(Map<String, String> r) {
        double commission = TucresParser.decimal(r.get("PROMITHEIA_POSOSTO")) / 100;   // 8,00 → 0.08
        double limit = TucresParser.decimal(r.get("ORIO_PISTOSIS"));
        if (limit < BusinessRules.MIN_AGENCY_CREDIT_LIMIT) {
            // [BR-06] το όριο είναι 5.000–20.000 €· διατήρηση του πρακτορείου (NFR-10) και αύξηση του ορίου
            log.add("PRAKTOREIA.DAT line " + r.get("#LINE") + ": credit limit " + limit
                    + " raised to " + BusinessRules.MIN_AGENCY_CREDIT_LIMIT + " (BR-06)");
            limit = BusinessRules.MIN_AGENCY_CREDIT_LIMIT;
        }
        dao.getAgencyDAO().storeAgency(new Agency(r.get("KOD"), r.get("EPONYMIA"), commission, limit, 0));
    }

    // KOD;EPONYMO;ONOMA;EMAIL;KINITO;IMNIA_GENNISIS;MONIMOS_KATOIKOS
    private void importCustomer(Map<String, String> r) {
        if (dao.getCustomerDAO().loadCustomer(r.get("EMAIL")) != null) {
            throw new IllegalArgumentException("email already used: " + r.get("EMAIL"));
        }
        // οι legacy πελάτες δεν έχουν κωδικό πρόσβασης: τυχαίος κωδικός που δεν γνωρίζει κανείς
        String password = UUID.randomUUID().toString();
        dao.getCustomerDAO().storeCustomer(new Customer(r.get("ONOMA") + " " + r.get("EPONYMO"),
                r.get("EMAIL"), password, r.get("KINITO"), NotificationChannel.EMAIL));
    }

    // ---------------- βοηθητικές μέθοδοι ----------------

    private Port findPort(String code) {
        Port port = dao.getPortDAO().loadPort(code);
        if (port == null) throw new IllegalArgumentException("unknown port " + code);
        return port;
    }

    private Ship findShip(String code) {
        Ship ship = dao.getShipDAO().loadShip(code);
        if (ship == null) throw new IllegalArgumentException("unknown ship " + code);
        return ship;
    }

    private Route findRoute(String code) {
        Route route = dao.getRouteDAO().loadRoute(code);
        if (route == null) throw new IllegalArgumentException("unknown route " + code);
        return route;
    }

    /** Αντιστρέφει τον κωδικό γραμμής: "CHQ-PIR" → "PIR-CHQ". */
    private static String reverse(String routeCode) {
        String[] ports = routeCode.split("-");
        return ports[1] + "-" + ports[0];
    }

    // ---- Getters ----

    public List<String> getLog() { return log; }
    public List<String> getSummary() { return summary; }
}