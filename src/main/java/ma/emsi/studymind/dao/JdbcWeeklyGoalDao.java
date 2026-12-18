package ma.emsi.studymind.dao;

import ma.emsi.studymind.db.Database;
import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.WeeklyGoal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class JdbcWeeklyGoalDao implements WeeklyGoalDao {
    private final Database db;
    private final long userId;
    public JdbcWeeklyGoalDao(Database db, long userId) {
        if (userId <= 0) throw new IllegalArgumentException("Compte invalide");
        this.db = db; this.userId = userId;
    }

    @Override public void save(WeeklyGoal goal) throws StudyException {
        String sql = "INSERT INTO weekly_goals(user_id,week_start,target_minutes) VALUES(?,?,?) "
            + "ON CONFLICT(user_id,week_start) DO UPDATE SET target_minutes=excluded.target_minutes";
        try (Connection con = db.connect(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, userId); ps.setString(2, goal.weekStart().toString()); ps.setInt(3, goal.targetMinutes());
            ps.executeUpdate();
        } catch (SQLException ex) { throw new DataAccessException("Impossible d'enregistrer l'objectif.", ex); }
    }

    @Override public List<WeeklyGoal> findAll() throws StudyException {
        List<WeeklyGoal> goals = new ArrayList<>();
        try (Connection con = db.connect();
             PreparedStatement ps = con.prepareStatement("SELECT week_start,target_minutes FROM weekly_goals WHERE user_id=? ORDER BY week_start DESC")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) goals.add(new WeeklyGoal(LocalDate.parse(rs.getString("week_start")), rs.getInt("target_minutes")));
            }
            return goals;
        } catch (SQLException ex) { throw new DataAccessException("Impossible de charger les objectifs.", ex); }
    }
}
