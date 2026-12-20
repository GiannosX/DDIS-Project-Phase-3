package gr.tuc.tuclines.persistence.memory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import gr.tuc.tuclines.persistence.dao.CrudDAO;

/** Κοινή υλοποίηση στη μνήμη. Το κλειδί βγαίνει από το ίδιο το entity. */
class InMemoryDAO<T, K> implements CrudDAO<T, K> {

    private final Map<K, T> store = new LinkedHashMap<>();
    private final Function<T, K> keyOf;

    InMemoryDAO(Function<T, K> keyOf) {
        this.keyOf = keyOf;
    }

    @Override
    public synchronized void save(T entity) {
        store.put(keyOf.apply(entity), entity);
    }

    @Override
    public synchronized Optional<T> find(K key) {
        return Optional.ofNullable(store.get(key));
    }

    @Override
    public synchronized List<T> findAll() {
        return new ArrayList<>(store.values());
    }
}
