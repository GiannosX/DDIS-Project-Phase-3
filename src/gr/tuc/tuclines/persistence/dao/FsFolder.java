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
 * [Lab 7 — DAO] DataSource of the file family, like the {@code recipes} folder of the lab: one
 * text file per record, named by its key.
 * <p>
 * It also keeps the records that were loaded or stored, because in the whole program the same
 * code must give the same object (the controllers compare sailings and bookings with ==).
 */
class FsFolder<T> {

    private final File folder;

    /** The records, by key. Filled from the files the first time a DAO needs them. */
    final Map<String, T> records = new LinkedHashMap<String, T>();
    boolean loaded = false;

    /** What each file has now. The simulation stores every sailing on every step, but few change. */
    private final Map<String, String> texts = new HashMap<String, String>();

    FsFolder(String path) {
        this.folder = new File(path);
    }

    /** The text of every file of the folder, by file name. */
    Map<String, String> readAll() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".json"));
        if (files == null) {
            return result;   // the folder does not exist yet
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

    boolean write(String fileName, String text) {
        if (text.equals(texts.get(fileName))) {
            return true;   // nothing changed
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

    void delete(String fileName) {
        texts.remove(fileName);
        new File(folder, fileName).delete();
    }

    /** Deletes the files of the folder and forgets the records. */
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
