package gr.tuc.tuclines.persistence.dao;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * [Lab 7 — DAO] DataSource της οικογένειας αρχείων, όπως ο φάκελος {@code recipes} του εργαστηρίου:
 * ένα αρχείο κειμένου ανά εγγραφή, ονοματισμένο από το κλειδί της.
 * <p>
 * Διατηρεί επίσης στη μνήμη τις εγγραφές που φορτώθηκαν ή αποθηκεύτηκαν, επειδή σε όλο το πρόγραμμα
 * ο ίδιος κωδικός πρέπει να επιστρέφει το ίδιο αντικείμενο (οι controllers συγκρίνουν sailings και bookings με ==).
 */
class FsFolder<T> {

    /** Ο φυσικός φάκελος στο σύστημα αρχείων. */
    private final File folder;

    /** Οι εγγραφές ανά κλειδί. Γεμίζουν από τα αρχεία την πρώτη φορά που τις χρειάζεται κάποιο DAO. */
    final Map<String, T> records = new LinkedHashMap<String, T>();
    boolean loaded = false;

    /** Το τρέχον κείμενο κάθε αρχείου. Η προσομοίωση αποθηκεύει κάθε sailing σε κάθε βήμα, αλλά λίγα αλλάζουν. */
    private final Map<String, String> texts = new HashMap<String, String>();

    /** Δημιουργεί έναν διαχειριστή φακέλου για τη δοθείσα διαδρομή. */
    FsFolder(String path) {
        this.folder = new File(path);
    }

    /** Επιστρέφει το κείμενο κάθε αρχείου του φακέλου, ανά όνομα αρχείου. */
    Map<String, String> readAll() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".json"));
        if (files == null) {
            return result;   // Ο φάκελος δεν υπάρχει ακόμα
        }
        Arrays.sort(files);
        for (File file : files) {
            try {
                String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                texts.put(file.getName(), text);
                result.put(file.getName(), text);
            } catch (IOException e) {
                System.out.println("Could not read " + file);
            }
        }
        return result;
    }

    /** Γράφει το κείμενο στο αρχείο μόνο εάν έχει αλλάξει σε σχέση με τη cache. */
    boolean write(String fileName, String text) {
        if (text.equals(texts.get(fileName))) {
            return true;   // Δεν άλλαξε τίποτα
        }
        try {
            Files.createDirectories(folder.toPath());
            Files.writeString(new File(folder, fileName).toPath(), text, StandardCharsets.UTF_8);
            texts.put(fileName, text);
            return true;
        } catch (IOException e) {
            System.out.println("Could not store " + new File(folder, fileName));
            return false;
        }
    }

    /** Διαγράφει το αρχείο με το δοθέν όνομα από τον φάκελο και τη cache. */
    void delete(String fileName) {
        texts.remove(fileName);
        new File(folder, fileName).delete();
    }

    /** Διαγράφει όλα τα αρχεία JSON του φακέλου και καθαρίζει τις εγγραφές από τη μνήμη. */
    void clear() {
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".json"));
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
        records.clear();
        texts.clear();
        loaded = true;
    }
}
