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
 * [Lab 7 — DAO] What all the file DAOs do in the same way: load, store and delete records, like
 * {@code lab.af.dao.dao.FsRecipeDao}. Each concrete DAO says only how its entity becomes fields
 * ({@link #marshal}) and how it is made again from them ({@link #unMarshal}), like the methods
 * with the same names of the lab's {@code Recipe}. The text of the files is JSON.
 */
abstract class FsDao<T> {

    private final FsFolder<T> folder;

    protected FsDao(FsFolder<T> folder) {
        this.folder = folder;
    }

    /** The name of the entity, for the messages. */
    protected abstract String entity();

    protected abstract String keyOf(T record);

    protected abstract Map<String, Object> marshal(T record);

    protected abstract T unMarshal(Map<String, Object> fields);

    /** The order in which the records are made again. By default the order of the file names. */
    protected void sort(List<Map<String, Object>> files) {
    }

    /** The key may have characters that are not allowed in a file name. */
    protected String fileName(String key) {
        return URLEncoder.encode(key, StandardCharsets.UTF_8) + ".json";
    }

    // ---------------- load / store / delete ----------------

    protected List<T> loadAll() {
        synchronized (folder) {
            loadFiles();
            return new LinkedList<T>(folder.records.values());
        }
    }

    protected T load(String key) {
        synchronized (folder) {
            loadFiles();
            return folder.records.get(key);
        }
    }

    protected boolean store(T record) {
        synchronized (folder) {
            loadFiles();
            String key = keyOf(record);
            folder.records.put(key, record);
            return folder.write(fileName(key), SimpleJson.write(marshal(record)));
        }
    }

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

    /** Reads the files once. As in the lab, a file that cannot be read does not stop the others. */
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

    // ---------------- reading the fields of a file ----------------

    protected static String text(Map<String, Object> fields, String name) {
        Object value = fields.get(name);
        return value == null ? null : value.toString();
    }

    protected static int integer(Map<String, Object> fields, String name) {
        return ((Number) fields.get(name)).intValue();
    }

    protected static double decimal(Map<String, Object> fields, String name) {
        return ((Number) fields.get(name)).doubleValue();
    }

    protected static boolean flag(Map<String, Object> fields, String name) {
        return Boolean.TRUE.equals(fields.get(name));
    }

    protected static LocalDateTime time(Map<String, Object> fields, String name) {
        String value = text(fields, name);
        return value == null ? null : LocalDateTime.parse(value);
    }

    /** A list of smaller records inside the file, e.g. the cabins of a ship. */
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

    /** The record of another DAO that this one refers to. It must exist. */
    protected static <R> R found(R record, String code) {
        if (record == null) {
            throw new IllegalArgumentException("it refers to " + code + ", which is not stored");
        }
        return record;
    }
}
