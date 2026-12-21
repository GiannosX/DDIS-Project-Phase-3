package gr.tuc.tuclines.persistence.dao;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.plh302.mock.SimpleJson;

/**
 * [Lab 7 — DAO] Κοινή υλοποίηση για όλα τα file DAO: φόρτωση, αποθήκευση και διαγραφή εγγραφών,
 * όπως η {@code lab.af.dao.dao.FsRecipeDao}. Κάθε συγκεκριμένο DAO ορίζει μόνο πώς η οντότητά του
 * μετατρέπεται σε πεδία ({@link #marshal}) και πώς ανακατασκευάζεται από αυτά ({@link #unMarshal}),
 * όπως οι ομώνυμες μέθοδοι της κλάσης {@code Recipe} του εργαστηρίου. Το κείμενο των αρχείων είναι JSON.
 */
abstract class FsDao<T> {

    /** Ο φάκελος αποθήκευσης και cache των εγγραφών στη μνήμη. */
    private final FsFolder<T> folder;

    /** Δημιουργεί το DAO πάνω στον δοθέντα φάκελο. */
    protected FsDao(FsFolder<T> folder) {
        this.folder = folder;
    }

    /** Το όνομα της οντότητας, για τα μηνύματα καταγραφής. */
    protected abstract String entity();

    /** Επιστρέφει το μοναδικό κλειδί της δοθείσας εγγραφής. */
    protected abstract String keyOf(T record);

    /** Μετατρέπει την εγγραφή σε χάρτη πεδίων JSON. */
    protected abstract Map<String, Object> marshal(T record);

    /** Ανακατασκευάζει την εγγραφή από τον χάρτη πεδίων JSON. */
    protected abstract T unMarshal(Map<String, Object> fields);

    /** Η σειρά με την οποία ανακατασκευάζονται οι εγγραφές. Από προεπιλογή η σειρά των ονομάτων αρχείων. */
    protected void sort(List<Map<String, Object>> files) {
    }

    /** Κωδικοποιεί το κλειδί, επειδή μπορεί να περιέχει χαρακτήρες που δεν επιτρέπονται σε όνομα αρχείου. */
    protected String fileName(String key) {
        return URLEncoder.encode(key, StandardCharsets.UTF_8) + ".json";
    }

    // ---------------- Φόρτωση / Αποθήκευση / Διαγραφή ----------------

    /** Φορτώνει και επιστρέφει όλες τις εγγραφές του φακέλου. */
    protected List<T> loadAll() {
        synchronized (folder) {
            loadFiles();
            return new LinkedList<T>(folder.records.values());
        }
    }

    /** Φορτώνει και επιστρέφει την εγγραφή με το δοθέν κλειδί, ή null αν δεν υπάρχει. */
    protected T load(String key) {
        synchronized (folder) {
            loadFiles();
            return folder.records.get(key);
        }
    }

    /** Αποθηκεύει ή ενημερώνει την εγγραφή στον φάκελο και στο αντίστοιχο αρχείο JSON. */
    protected boolean store(T record) {
        synchronized (folder) {
            loadFiles();
            String key = keyOf(record);
            folder.records.put(key, record);
            return folder.write(fileName(key), SimpleJson.write(marshal(record)));
        }
    }

    /** Διαγράφει την εγγραφή με το δοθέν κλειδί από τη cache και από το σύστημα αρχείων. */
    protected boolean delete(String key) {
        synchronized (folder) {
            loadFiles();
            if (folder.records.remove(key) == null) {
                System.out.println("Could not find " + entity() + " " + key + " to delete.");
                return false;
            }
            folder.delete(fileName(key));
            System.out.println(entity() + " " + key + " deleted.");
            return true;
        }
    }

    /** Διαβάζει τα αρχεία μία φορά. Όπως στο εργαστήριο, ένα αρχείο που δεν μπορεί να διαβαστεί δεν εμποδίζει τα υπόλοιπα. */
    private void loadFiles() {
        if (folder.loaded) {
            return;
        }
        folder.loaded = true;
        List<Map<String, Object>> files = new ArrayList<Map<String, Object>>();
        for (Map.Entry<String, String> file : folder.readAll().entrySet()) {
            try {
                files.add(SimpleJson.parseObject(file.getValue()));
            } catch (RuntimeException e) {
                System.out.println("Could not load " + entity() + " " + file.getKey() + ": " + e.getMessage());
            }
        }
        sort(files);
        for (Map<String, Object> fields : files) {
            try {
                T record = unMarshal(fields);
                folder.records.put(keyOf(record), record);
            } catch (RuntimeException e) {
                System.out.println("Could not load " + entity() + " " + fields.get("code") + ": " + e.getMessage());
            }
        }
    }

    // ---------------- Ανάγνωση των πεδίων ενός αρχείου ----------------

    /** Επιστρέφει το πεδίο ως κείμενο (ή null). */
    protected static String text(Map<String, Object> fields, String name) {
        Object value = fields.get(name);
        return value == null ? null : value.toString();
    }

    /** Επιστρέφει το πεδίο ως ακέραιο (int). */
    protected static int integer(Map<String, Object> fields, String name) {
        return ((Number) fields.get(name)).intValue();
    }

    /** Επιστρέφει το πεδίο ως δεκαδικό (double). */
    protected static double decimal(Map<String, Object> fields, String name) {
        return ((Number) fields.get(name)).doubleValue();
    }

    /** Επιστρέφει το πεδίο ως boolean flag. */
    protected static boolean flag(Map<String, Object> fields, String name) {
        return Boolean.TRUE.equals(fields.get(name));
    }

    /** Αναλύει το πεδίο ημερομηνίας/ώρας σε {@link LocalDateTime} (ή null). */
    protected static LocalDateTime time(Map<String, Object> fields, String name) {
        String value = text(fields, name);
        return value == null ? null : LocalDateTime.parse(value);
    }

    /** Μία λίστα μικρότερων εγγραφών μέσα στο αρχείο, π.χ. οι καμπίνες ενός πλοίου. */
    protected static List<Map<String, Object>> list(Map<String, Object> fields, String name) {
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (Object item : (Collection<?>) fields.get(name)) {
            Map<String, Object> copy = new LinkedHashMap<String, Object>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) item).entrySet()) {
                copy.put((String) e.getKey(), e.getValue());
            }
            result.add(copy);
        }
        return result;
    }

    /** Η εγγραφή ενός άλλου DAO στην οποία αναφέρεται η παρούσα. Πρέπει να υπάρχει. */
    protected static <R> R found(R record, String code) {
        if (record == null) {
            throw new IllegalArgumentException("it refers to " + code + ", which is not stored");
        }
        return record;
    }
}
