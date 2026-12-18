package ma.emsi.studymind.service;

import ma.emsi.studymind.dao.WeeklyGoalDao;
import ma.emsi.studymind.model.*;
import ma.emsi.studymind.exception.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

public class GoalService {
    private final WeeklyGoalDao goals;
    public GoalService(WeeklyGoalDao goals) { this.goals = goals; }

    public static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
    public void saveForWeek(LocalDate date, int targetMinutes) throws StudyException {
        if (targetMinutes < 1 || targetMinutes > 10_080)
            throw new ValidationException("L'objectif doit être compris entre 1 et 10 080 minutes par semaine.");
        goals.save(new WeeklyGoal(weekStart(date), targetMinutes));
    }
    public List<GoalProgress> progress(List<StudySession> sessions) throws StudyException {
        Map<LocalDate,Integer> minutesByWeek = new HashMap<>();
        for (StudySession session : sessions) {
            minutesByWeek.merge(weekStart(session.endedAt().toLocalDate()), session.minutes(), Integer::sum);
        }
        return goals.findAll().stream()
            .map(goal -> new GoalProgress(goal, minutesByWeek.getOrDefault(goal.weekStart(), 0))).toList();
    }
    public int minutesForWeek(List<StudySession> sessions, LocalDate date) {
        LocalDate start = weekStart(date);
        return sessions.stream().filter(s -> weekStart(s.endedAt().toLocalDate()).equals(start))
            .mapToInt(StudySession::minutes).sum();
    }
}
