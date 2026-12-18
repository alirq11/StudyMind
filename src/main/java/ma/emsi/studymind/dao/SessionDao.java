package ma.emsi.studymind.dao;

import ma.emsi.studymind.exception.StudyException;
import ma.emsi.studymind.model.StudySession;
import java.util.List;

public interface SessionDao {
    StudySession create(StudySession session) throws StudyException;
    List<StudySession> findAll() throws StudyException;
}
