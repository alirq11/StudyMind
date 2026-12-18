package ma.emsi.studymind.dao;

import ma.emsi.studymind.model.WeeklyGoal;
import ma.emsi.studymind.exception.StudyException;
import java.util.List;

public interface WeeklyGoalDao {
    void save(WeeklyGoal goal) throws StudyException;
    List<WeeklyGoal> findAll() throws StudyException;
}
