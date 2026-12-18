package ma.emsi.studymind.dao;

import ma.emsi.studymind.db.Database;
import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.Optional;

public class JdbcUserDao implements UserDao {
    private final Database db;
    public JdbcUserDao(Database db) { this.db = db; }

    @Override public User create(String name, String email, String passwordHash) throws StudyException {
        String sql = "INSERT INTO users(name,email,password_hash,created_at) VALUES(?,?,?,?) RETURNING id";
        try (Connection con = db.connect()) {
            con.setAutoCommit(false);
            try {
                long id;
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, name); ps.setString(2, email);
                    ps.setString(3, passwordHash); ps.setString(4, LocalDateTime.now().toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new SQLException("Identifiant du compte absent");
                        id = rs.getLong(1);
                    }
                }

                // L'insertion et la récupération éventuelle des données V1 sont atomiques.
                // Une seule personne peut être le premier compte.
                try (PreparedStatement tasks = con.prepareStatement(
                            "UPDATE tasks SET user_id=? WHERE user_id IS NULL AND (SELECT COUNT(*) FROM users)=1");
                     PreparedStatement sessions = con.prepareStatement(
                            "UPDATE study_sessions SET user_id=? WHERE user_id IS NULL AND (SELECT COUNT(*) FROM users)=1")) {
                    tasks.setLong(1, id); tasks.executeUpdate();
                    sessions.setLong(1, id); sessions.executeUpdate();
                }
                con.commit();
                return new User(id, name, email);
            } catch (SQLException ex) {
                con.rollback();
                // SQLite: code 19 = violation de contrainte (ici l'e-mail unique).
                if (ex.getErrorCode() == 19 && ex.getMessage().contains("users.email"))
                    throw new ValidationException("Cet e-mail est déjà utilisé.");
                throw ex;
            }
        } catch (SQLException ex) { throw new DataAccessException("Impossible de créer le compte.", ex); }
    }

    @Override public Optional<UserAccount> findByEmail(String email) throws StudyException {
        try (Connection con = db.connect();
             PreparedStatement ps = con.prepareStatement("SELECT id,name,email,password_hash FROM users WHERE email=?")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                User user = new User(rs.getLong("id"), rs.getString("name"), rs.getString("email"));
                return Optional.of(new UserAccount(user, rs.getString("password_hash")));
            }
        } catch (SQLException ex) { throw new DataAccessException("Impossible de consulter le compte.", ex); }
    }
}
