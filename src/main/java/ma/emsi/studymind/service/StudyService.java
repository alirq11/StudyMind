package ma.emsi.studymind.service;

import ma.emsi.studymind.dao.*;
import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.*;
import java.time.*;
import java.util.*;

public class StudyService {
    private final TaskDao tasks;
    private final SessionDao sessions;
    public StudyService(TaskDao tasks, SessionDao sessions) { this.tasks = tasks; this.sessions = sessions; }

    private Task validate(Task t) throws ValidationException {
        if (t == null || t.title() == null || t.title().isBlank() || t.title().trim().length() > 120)
            throw new ValidationException("Le titre doit contenir entre 1 et 120 caractères.");
        if (t.subject() == null || t.subject().isBlank() || t.subject().trim().length() > 60)
            throw new ValidationException("La matière doit contenir entre 1 et 60 caractères.");
        if (t.dueDate() == null) throw new ValidationException("L'échéance est obligatoire.");
        if (t.estimatedMinutes() < 1 || t.estimatedMinutes() > 600)
            throw new ValidationException("La durée doit être entre 1 et 600 minutes.");
        if (t.priority() == null || t.status() == null)
            throw new ValidationException("Choisis la priorité et le statut.");
        String notes = t.notes() == null ? "" : t.notes().trim();
        if (notes.length() > 3000) throw new ValidationException("Les notes sont limitées à 3000 caractères.");
        return new Task(t.id(), t.title().trim(), t.subject().trim(), t.dueDate(), t.estimatedMinutes(), t.priority(), t.status(), notes);
    }
    public Task add(Task task) throws StudyException { return tasks.create(validate(task)); }
    public void update(Task task) throws StudyException { tasks.update(validate(task)); }
    public void delete(long id) throws StudyException { tasks.delete(id); }
    public List<Task> allTasks() throws StudyException { return tasks.findAll(); }
    public Task get(long id) throws StudyException {
        return tasks.findById(id).orElseThrow(() -> new NotFoundException("Tâche introuvable."));
    }
    public void markDone(long id) throws StudyException { update(get(id).withStatus(TaskStatus.DONE)); }
    public List<StudySession> allSessions() throws StudyException { return sessions.findAll(); }
    public StudySession saveSession(Long taskId, String title, int minutes) throws StudyException {
        if (minutes < 1 || minutes > 120) throw new ValidationException("La session doit durer de 1 à 120 minutes.");
        if (title == null || title.isBlank()) throw new ValidationException("Le titre de la session est obligatoire.");
        return sessions.create(new StudySession(0, taskId, title, minutes, LocalDateTime.now()));
    }
}
