package gr.tuc.tuclines.controller.report;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.TransactionType;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.persistence.dao.DAOFactory;

/**
 * «control» Daily CSV reports in data/out/ (FR-REP-01..05).
 * <p>
 * [Lab 5 — DailyReport] Like {@code lab.tuclines.reports.DailyReport}: static methods, and the
 * report finds its data source by itself (here DAOFactory.getDAOFactory(), there
 * BookingOffice.getInstance()); nobody passes the data in.
 * The simulation calls {@link #writeDailyReports(LocalDate)} once at the end of every day.
 * <p>
 * The money comes from the FinancialTransaction records (the payment ledger), reached
 * through the bookings and the agencies.
 */
public class ReportGenerator {

    // like recipsFolder in the Lab 6 FsDAOFactory: the folder of the files
    private static final String OUT_FOLDER = "data/out";

    /** Writes the 5 reports of {@code day}. Returns false if any file could not be written. */
    public static boolean writeDailyReports(LocalDate day) {
        boolean ok = true;
        ok = writeSales(day) && ok;
        ok = writeRefunds(day) && ok;
        ok = writeOccupancy(day) && ok;
        ok = writeAgencies(day) && ok;
        ok = writeLedger(day) && ok;
        return ok;
    }

    // ------------------------------------------------------------------
    // FR-REP-01: sales per sailing and channel
    // ------------------------------------------------------------------

    /** sales_DATE.csv: one line per sailing and channel, from the PAYMENT and AGENCY_CHARGE of the day. */
    public static boolean writeSales(LocalDate day) {
        // like the revenue map of DailyReport: key -> sum
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        Map<String, Double> amounts = new LinkedHashMap<String, Double>();
        for (FinancialTransaction t : transactionsOf(day)) {
            if (t.getBooking() != null
                    && (t.getType() == TransactionType.PAYMENT || t.getType() == TransactionType.AGENCY_CHARGE)) {
                Booking b = t.getBooking();
                String key = b.getSailing().getId() + "," + b.getSailing().getRoute().code() + "," + b.getSalesChannel();
                Integer count = counts.get(key);
                counts.put(key, (count == null ? 0 : count) + 1);
                Double sum = amounts.get(key);
                amounts.put(key, (sum == null ? 0.0 : sum) + t.getAmount());
            }
        }
        List<String> lines = new ArrayList<String>();
        lines.add("date,sailingId,route,channel,sales,amount");
        for (String key : counts.keySet()) {
            lines.add(day + "," + key + "," + counts.get(key) + "," + money(amounts.get(key)));
        }
        return write("sales_" + day + ".csv", lines);
    }

    // ------------------------------------------------------------------
    // FR-REP-02: refunds
    // ------------------------------------------------------------------

    /** refunds_DATE.csv: every REFUND of the day. */
    public static boolean writeRefunds(LocalDate day) {
        List<String> lines = new ArrayList<String>();
        lines.add("timestamp,bookingCode,sailingId,channel,amount,reason,providerReference");
        for (FinancialTransaction t : transactionsOf(day)) {
            if (t.getType() == TransactionType.REFUND) {
                Booking b = t.getBooking();
                lines.add(t.getTimestamp() + ","
                        + (b == null ? "" : b.getCode()) + ","
                        + (b == null ? "" : b.getSailing().getId()) + ","
                        + (b == null ? "" : b.getSalesChannel()) + ","
                        + money(t.getAmount()) + ","
                        + text(t.getReason()) + ","
                        + text(t.getProviderReference()));
            }
        }
        return write("refunds_" + day + ".csv", lines);
    }

    // ------------------------------------------------------------------
    // FR-REP-03: occupancy per sailing
    // ------------------------------------------------------------------

    /**
     * occupancy_DATE.csv: for every sailing that departs on {@code day}, one line per category
     * (booked units / capacity). Categories the ship does not have and nobody booked are skipped.
     */
    public static boolean writeOccupancy(LocalDate day) {
        List<String> lines = new ArrayList<String>();
        lines.add("sailingId,route,ship,departure,status,category,booked,capacity,percent");
        for (Sailing s : DAOFactory.getDAOFactory().getSailingDAO().loadSailings()) {
            if (s.getScheduledDeparture().toLocalDate().equals(day)) {
                String start = s.getId() + "," + s.getRoute().code() + "," + s.getShip().getCode() + ","
                        + s.getEstimatedDeparture() + "," + s.getStatus() + ",";
                for (SeatCategory c : SeatCategory.values()) {
                    addOccupancy(lines, start + c, s.bookedUnits(c), s.getShip().capacity(c));
                }
                for (VehicleType v : VehicleType.values()) {
                    addOccupancy(lines, start + v, s.bookedUnits(v), s.getShip().capacity(v));
                }
            }
        }
        return write("occupancy_" + day + ".csv", lines);
    }

    private static void addOccupancy(List<String> lines, String start, int booked, int capacity) {
        if (booked == 0 && capacity == 0) {
            return;
        }
        int percent = capacity == 0 ? 0 : (int) Math.round(100.0 * booked / capacity);
        lines.add(start + "," + booked + "," + capacity + "," + percent);
    }

    // ------------------------------------------------------------------
    // FR-REP-04: agencies
    // ------------------------------------------------------------------

    /** agencies_DATE.csv: balance, credit limit and commissions of every agency at the end of the day. */
    public static boolean writeAgencies(LocalDate day) {
        List<String> lines = new ArrayList<String>();
        lines.add("date,agencyCode,name,balance,creditLimit,availableCredit,commissionRate,commissionsOfDay");
        for (Agency a : DAOFactory.getDAOFactory().getAgencyDAO().loadAgencies()) {
            double commissions = 0;
            for (FinancialTransaction t : a.getTransactions()) {
                if (t.getType() == TransactionType.COMMISSION && t.getTimestamp().toLocalDate().equals(day)) {
                    commissions += t.getAmount();
                }
            }
            lines.add(day + "," + a.getCode() + "," + text(a.getName()) + ","
                    + money(a.getBalance()) + "," + money(a.getCreditLimit()) + ","
                    + money(a.availableCredit()) + "," + a.getCommissionRate() + ","
                    + money(commissions));
        }
        return write("agencies_" + day + ".csv", lines);
    }

    // ------------------------------------------------------------------
    // FR-REP-05: payment ledger
    // ------------------------------------------------------------------

    /** ledger_DATE.csv: every financial transaction of the day, in time order. Reversals included. */
    public static boolean writeLedger(LocalDate day) {
        List<String> lines = new ArrayList<String>();
        lines.add("timestamp,type,amount,bookingCode,agencyCode,reason,providerReference");
        for (FinancialTransaction t : transactionsOf(day)) {
            lines.add(t.getTimestamp() + "," + t.getType() + "," + money(t.getAmount()) + ","
                    + (t.getBooking() == null ? "" : t.getBooking().getCode()) + ","
                    + (t.getAgency() == null ? "" : t.getAgency().getCode()) + ","
                    + text(t.getReason()) + ","
                    + text(t.getProviderReference()));
        }
        return write("ledger_" + day + ".csv", lines);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    /**
     * All transactions of {@code day}, in time order: those of the bookings, plus those of the
     * agencies that have no booking (e.g. a settlement), so that no transaction is counted twice.
     */
    private static List<FinancialTransaction> transactionsOf(LocalDate day) {
        DAOFactory daoFactory = DAOFactory.getDAOFactory();
        List<FinancialTransaction> result = new ArrayList<FinancialTransaction>();
        for (Booking b : daoFactory.getBookingDAO().loadBookings()) {
            for (FinancialTransaction t : b.getTransactions()) {
                if (t.getTimestamp().toLocalDate().equals(day)) {
                    result.add(t);
                }
            }
        }
        for (Agency a : daoFactory.getAgencyDAO().loadAgencies()) {
            for (FinancialTransaction t : a.getTransactions()) {
                if (t.getBooking() == null && t.getTimestamp().toLocalDate().equals(day)) {
                    result.add(t);
                }
            }
        }
        result.sort(Comparator.comparing(FinancialTransaction::getTimestamp));
        return result;
    }

    /** Writes the lines to data/out/fileName, like storeRecipe() of the Lab 6 FsRecipeDao. */
    private static boolean write(String fileName, List<String> lines) {
        File folder = new File(OUT_FOLDER);
        folder.mkdirs();
        File file = new File(OUT_FOLDER + File.separator + fileName);
        BufferedWriter writer = null;
        try {
            // UTF-8, so that Greek names stay correct on every computer
            writer = new BufferedWriter(new FileWriter(file, StandardCharsets.UTF_8));
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        } catch (IOException e) {
            System.out.println("Could not write report " + fileName);
            return false;
        } finally {
            try {
                writer.close();
            } catch (Exception e) {

            }
        }
        int rows = lines.size() - 1;
        System.out.println("Report " + fileName + " written (" + rows + (rows == 1 ? " row)." : " rows)."));
        return true;
    }

    /** Amount with 2 decimals and a decimal point, e.g. 12.50. */
    private static String money(double amount) {
        return String.format(Locale.US, "%.2f", amount);
    }

    /** A text field: empty if null, in quotes if it has a comma or a quote. */
    private static String text(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
