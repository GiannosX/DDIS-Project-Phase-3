package gr.tuc.tuclines.integration.legacy;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.FareCategory;

/**
 * [Εκτός πεδίου (out of scope)] Αναγιγνώσκει τα legacy αρχεία TUCRES v2.3 (ReadMe §2).
 * Κάθε εσφαλμένη γραμμή καταγράφεται στο log ως "FILE line N: reason" και παραλείπεται, χωρίς διακοπή (crash),
 * όπως η FsRecipeDao.loadRecipes στο Lab 7.
 */
public class TucresParser {

    /**
     * Επιστρέφει τις γραμμές δεδομένων ενός αρχείου, καθεμία ως Map<field, value>.
     * Κάθε map περιέχει επίσης το κλειδί "#LINE" με τον αριθμό γραμμής, για το log.
     */
    public static List<Map<String, String>> parse(String fileName, String text, List<String> log) {
        List<Map<String, String>> rows = new ArrayList<>();
        String[] lines = text.split("\r\n");

        // γραμμή 1: #TUCRES v2.3;EXPORT=...;ROWS=n;DATE=...
        if (!lines[0].startsWith("#TUCRES v2.3")) {
            log.add(fileName + " line 1: not a TUCRES file");
            return rows;
        }
        // γραμμή 2: ονόματα πεδίων
        String[] fields = lines[1].split(";", -1);

        int dataLines = 0;
        boolean eof = false;
        for (int i = 2; i < lines.length; i++) {
            if (lines[i].equals("#EOF")) {
                eof = true;
                break;
            }
            dataLines++;
            String[] values = lines[i].split(";", -1);
            if (values.length != fields.length) {
                log.add(fileName + " line " + (i + 1) + ": " + values.length + " values, expected " + fields.length);
                continue;
            }
            Map<String, String> row = new HashMap<>();
            for (int k = 0; k < fields.length; k++) {
                row.put(fields[k], values[k]);
            }
            row.put("#LINE", String.valueOf(i + 1));
            rows.add(row);
        }

        if (!eof) {
            log.add(fileName + ": no #EOF, the file may be cut");
        }
        // έλεγχος του ROWS της επικεφαλίδας
        String rowsValue = lines[0].replaceAll(".*ROWS=(\\d+).*", "$1");
        if (!rowsValue.equals(String.valueOf(dataLines))) {
            log.add(fileName + ": header ROWS=" + rowsValue + " but " + dataLines + " data lines");
        }
        return rows;
    }

    /** Μετατρέπει δεκαδικό με κόμμα σε double ("8,00" → 8.0). */
    public static double decimal(String value) {
        return Double.parseDouble(value.replace(',', '.'));
    }

    /** Ναι/όχι: τα ελληνικά κεφαλαία γράμματα Ν → true, Ο → false. */
    public static boolean yesNo(String value) {
        if (value.equals("Ν")) return true;
        if (value.equals("Ο")) return false;
        throw new IllegalArgumentException("not a yes/no value (expected Greek N or O)");
    }

    /** Αναλύει ημερομηνία ("16/07/1980" → 1980-07-16). */
    public static LocalDate date(String value) {
        return LocalDate.parse(value, DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    /** Αναλύει ώρα ("2100" → 21:00). */
    public static LocalTime time(String value) {
        return LocalTime.parse(value, DateTimeFormatter.ofPattern("HHmm"));
    }

    /**
     * Αντιστοιχίζει τα legacy ονόματα κατηγοριών σε FareCategory, σύμφωνα με τον πίνακα του ReadMe §2.
     * Τα ελληνικά strings παρακάτω είναι δεδομένα: πρέπει να ταιριάζουν επακριβώς με τα αρχεία .DAT.
     */
    public static FareCategory category(String value) {
        switch (value) {
            case "ΚΑΤΑΣΤΡΩΜΑ": return FareCategory.DECK;
            case "ΘΕΣΗ":       return FareCategory.SEAT;
            case "ΚΑΜΠΙΝΑ2":   return FareCategory.CABIN_2;
            case "ΚΑΜΠΙΝΑ4":   return FareCategory.CABIN_4;
            case "ΙΧ":         return FareCategory.CAR;
            case "ΜΟΤΟ":       return FareCategory.MOTO;
            case "ΦΟΡΤΗΓΟ":    return FareCategory.TRUCK;
            default: throw new IllegalArgumentException("unknown category");
        }
    }
}