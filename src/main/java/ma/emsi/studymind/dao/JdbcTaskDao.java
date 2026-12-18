package ma.emsi.studymind.dao;

import ma.emsi.studymind.db.Database;
import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class JdbcTaskDao implements TaskDao {
    private final Database db;
    private final long userId;
    public JdbcTaskDao(Database db, long userId) {
        if (userId <= 0) throw new IllegalArgumentException("Compte invalide");
        this.db = db; this.userId = userId;
    }

    private static Task read(ResultSet rs) throws SQLException {
        return new Task(rs.getLong("id"), rs.getString("title"), rs.getString("subject"),
                LocalDate.parse(rs.getString("due_date")), rs.getInt("estimated_minutes"),
                Priority.valueOf(rs.getString("priority")), TaskStatus.valueOf(rs.getString("status")),
                rs.getString("notes"));
    }
    private static void bind(PreparedStatement ps, Task task) throws SQLException {
        ps.setString(1, task.title());
        ps.setString(2, task.subject());
        ps.setString(3, task.dueDate().toString());
        ps.setInt(4, task.estimatedMinutes());
        ps.setString(5, task.priority().name());
        ps.setString(6, task.status().name());
        ps.setString(7, task.notes());
    }
    @Override public Task create(Task task) throws StudyException {
        String sql = "INSERT INTO tasks(title,subject,due_date,estimated_minutes,priority,status,notes,user_id) VALUES(?,?,?,?,?,?,?,?)";
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, task);
            ps.setLong(8, userId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return new Task(keys.getLong(1), task.title(), task.subject(), task.dueDate(),
                        task.estimatedMinutes(), task.priority(), task.status(), task.notes());
                throw new SQLException("Identifiant généré absent");
            }
        } catch (SQLException ex) { throw new DataAccessException("Impossible d'ajouter la tâche.", ex); }
    }
    @Override public Optional<Task> findById(long id) throws StudyException {
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement("SELECT * FROM tasks WHERE id=? AND user_id=?")) {
            ps.setLong(1, id);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(read(rs)) : Optional.empty(); }
        } catch (SQLException ex) { throw new DataAccessException("Impossible de lire la tâche.", ex); }
    }
    @Override public List<Task> findAll() throws StudyException {
        List<Task> tasks = new ArrayList<>();
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement("SELECT * FROM tasks WHERE user_id=? ORDER BY due_date, id")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) tasks.add(read(rs));
            }
            return tasks;
        } catch (SQLException ex) { throw new DataAccessException("Impossible de charger les tâches.", ex); }
    }
    @Override public void update(Task task) throws StudyException {
        String sql = "UPDATE tasks SET title=?,subject=?,due_date=?,estimated_minutes=?,priority=?,status=?,notes=? WHERE id=? AND user_id=?";
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement(sql)) {
            bind(ps, task);
            ps.setLong(8, task.id());
            ps.setLong(9, userId);
            if (ps.executeUpdate() == 0) throw new NotFoundException("Tâche introuvable.");
        } catch (SQLException ex) { throw new DataAccessException("Impossible de modifier la tâche.", ex); }
    }
    @Override public void delete(long id) throws StudyException {
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement("DELETE FROM tasks WHERE id=? AND user_id=?")) {
            ps.setLong(1, id);
            ps.setLong(2, userId);
            if (ps.executeUpdate() == 0) throw new NotFoundException("Tâche introuvable.");
        } catch (SQLException ex) { throw new DataAccessException("Impossible de supprimer la tâche.", ex); }
    }
}
