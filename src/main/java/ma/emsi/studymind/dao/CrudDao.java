package ma.emsi.studymind.dao;

import ma.emsi.studymind.exception.StudyException;
import java.util.List;
import java.util.Optional;

/** Contrat générique : le service ne dépend pas d'une implémentation SQLite précise. */
public interface CrudDao<T> {
    T create(T item) throws StudyException;
    Optional<T> findById(long id) throws StudyException;
    List<T> findAll() throws StudyException;
    void update(T item) throws StudyException;
    void delete(long id) throws StudyException;
}
