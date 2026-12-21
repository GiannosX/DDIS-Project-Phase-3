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
 * [Out of scope] Loads the legacy .DAT files into the DAOs (NFR-10, ReadMe §2).
 * A bad row is written to the log as "FILE line N: reason" and skipped, never a crash.
 * At the end, getSummary() gives loaded / rejected per file.
 * <p>
 * Usage: {@code new TucresDataLoader().run(gateway);}
 */
public class TucresDataLoader {

    // [ReadMe §2] dependency order: each file uses codes of the files before it
    private static final String[] FILES = {"LIMENES.DAT", "PLOIA.DAT", "THESEIS.DAT", "GRAMMES.DAT",
            "EPOXES.DAT", "TIMES.DAT", "PROGRAMMA.DAT", "PRAKTOREIA.DAT", "PELATES.DAT"};

    private final DAOFactory dao = DAOFactory.getDAOFactory();
    private final List<String> log = new ArrayList<>();
    private final List<String> summary = new ArrayList<>();
    private final Map<String, Season> seasons = new HashMap<>();   // from EPOXES.DAT

    /** Downloads the files from the mock server and imports them. */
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

    /** Imports the given file texts (file name → text). Missing files are skipped. */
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
                    // never crash: log (file, line, reason) and go on
                    log.add(name + " line " + row.get("#LINE") + ": " + e.getMessage());
                    rejected++;
                }
            }
            summary.add(name + ": " + loaded + " loaded, " + rejected + " rejected");
        }
    }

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
        // [BR-05] only Aradaina (ARA) is cancelled from 7 Bf; 0 = no limit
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
        // seat rows: seats are counted in PLOIA.DAT (THESEIS), the model has no seat objects
    }

    // KOD;LIMANI_A;LIMANI_B;DIARKEIA_LEPTA;SYNITHES_PLOIO
    private void importRoute(Map<String, String> r) {
        Port a = findPort(r.get("LIMANI_A"));
        Port b = findPort(r.get("LIMANI_B"));
        int minutes = Integer.parseInt(r.get("DIARKEIA_LEPTA"));
        // PROGRAMMA uses both directions (AB and BA), so one Route per direction: CHQ-PIR and PIR-CHQ
        dao.getRouteDAO().storeRoute(new Route(a, b, minutes));
        dao.getRouteDAO().storeRoute(new Route(b, a, minutes));
    }

    // EPOXI;APO_HHMM;EOS_HHMM  (the dates match BR-07, which Season.of already uses)
    // The Greek strings in this class are data: they must match the .DAT files exactly.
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
            // [FR-BK-03] the fee is 1,50 € in the new system, not the legacy value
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

        // the sailings of the template, with sailingId <code>-<YYYYMMDD> (ReadMe §3.1)
        for (Sailing sailing : template.generateSailings(template.getValidFrom(), template.getValidTo())) {
            dao.getSailingDAO().storeSailing(sailing);
        }
    }

    // KOD;EPONYMIA;AFM;EMAIL;TILEFONO;PROMITHEIA_POSOSTO;ORIO_PISTOSIS
    private void importAgency(Map<String, String> r) {
        double commission = TucresParser.decimal(r.get("PROMITHEIA_POSOSTO")) / 100;   // 8,00 → 0.08
        double limit = TucresParser.decimal(r.get("ORIO_PISTOSIS"));
        if (limit < BusinessRules.MIN_AGENCY_CREDIT_LIMIT) {
            // [BR-06] the limit is 5.000–20.000 €; keep the agency (NFR-10) and raise the limit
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
        // legacy customers have no password: a random one that nobody knows
        String password = UUID.randomUUID().toString();
        dao.getCustomerDAO().storeCustomer(new Customer(r.get("ONOMA") + " " + r.get("EPONYMO"),
                r.get("EMAIL"), password, r.get("KINITO"), NotificationChannel.EMAIL));
    }

    // ---------------- helpers ----------------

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

    /** "CHQ-PIR" → "PIR-CHQ" */
    private static String reverse(String routeCode) {
        String[] ports = routeCode.split("-");
        return ports[1] + "-" + ports[0];
    }

    public List<String> getLog() { return log; }
    public List<String> getSummary() { return summary; }
}