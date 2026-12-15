package gr.tuc.tuclines.integration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Ό,τι δεν στάλθηκε επιτυχώς (αποτελέσματα, δηλώσεις πωλήσεων) μένει εδώ και
 * ξαναστέλνεται στο επόμενο βήμα, με την αρχική σειρά.
 */
public class Outbox<T> {

    private final List<T> pending = new ArrayList<>();

    public synchronized void add(T item) {
        pending.add(item);
    }

    public synchronized void addAll(Collection<T> items) {
        if (items != null) {
            pending.addAll(items);
        }
    }

    public synchronized int size() {
        return pending.size();
    }

    /** Αντίγραφο των εκκρεμών, στη σειρά που μπήκαν. */
    public synchronized List<T> pending() {
        return new ArrayList<>(pending);
    }

    /** Αφαιρεί όσα στάλθηκαν επιτυχώς. */
    public synchronized void markSent(Collection<T> sent) {
        pending.removeAll(sent);
    }

    public synchronized boolean isEmpty() {
        return pending.isEmpty();
    }
}
