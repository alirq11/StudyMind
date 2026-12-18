package ma.emsi.studymind.dao;

import ma.emsi.studymind.exception.StudyException;
import ma.emsi.studymind.model.*;
import java.util.Optional;

public interface UserDao {
    User create(String name, String email, String passwordHash) throws StudyException;
    Optional<UserAccount> findByEmail(String email) throws StudyException;
}
