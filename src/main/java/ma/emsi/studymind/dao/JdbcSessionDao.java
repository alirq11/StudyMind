package ma.emsi.studymind.dao;

import ma.emsi.studymind.db.Database;
import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.StudySession;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

public class JdbcSessionDao implements SessionDao {
    private final Database db;
    private final long userId;
    public JdbcSessionDao(Database db, long userId) {
        if (userId <= 0) throw new IllegalArgumentException("Compte invalide");
        this.db = db; this.userId = userId;
    }

    @Override public StudySession create(StudySession session) throws StudyException {
        // Si la tâche a été supprimée pendant le minuteur, l'historique est conservé.
        String sql = "INSERT INTO study_sessions(task_id,title,minutes,ended_at,user_id) VALUES((SELECT id FROM tasks WHERE id=? AND user_id=?),?,?,?,?) RETURNING id, task_id";
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement(sql)) {
            if (session.taskId() == null) ps.setNull(1, Types.INTEGER); else ps.setLong(1, session.taskId());
            ps.setLong(2, userId);
            ps.setString(3, session.title());
            ps.setInt(4, session.minutes());
            ps.setString(5, session.endedAt().toString());
            ps.setLong(6, userId);
            try (ResultSet keys = ps.executeQuery()) {
                if (keys.next()) {
                    long actualTaskId = keys.getLong("task_id");
                    Long linkedTask = keys.wasNull() ? null : actualTaskId;
                    return new StudySession(keys.getLong("id"), linkedTask, session.title(), session.minutes(), session.endedAt());
                }
                throw new SQLException("Identifiant généré absent");
            }
        } catch (SQLException ex) { throw new DataAccessException("Impossible d'enregistrer la session.", ex); }
    }

    @Override public List<StudySession> findAll() throws StudyException {
        List<StudySession> result = new ArrayList<>();
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement("SELECT * FROM study_sessions WHERE user_id=? ORDER BY ended_at DESC,id DESC")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong("task_id");
                Long taskId = rs.wasNull() ? null : id;
                result.add(new StudySession(rs.getLong("id"), taskId, rs.getString("title"),
                        rs.getInt("minutes"), LocalDateTime.parse(rs.getString("ended_at"))));
            }
            }
            return result;
        } catch (SQLException ex) { throw new DataAccessException("Impossible de charger les sessions.", ex); }
    }
}
