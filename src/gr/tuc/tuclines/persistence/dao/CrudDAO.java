package gr.tuc.tuclines.persistence.dao;

import java.util.List;
import java.util.Optional;

/** Κοινές λειτουργίες DAO (εργ. 6). */
public interface CrudDAO<T, K> {

    void save(T entity);

    Optional<T> find(K key);

    List<T> findAll();
}
