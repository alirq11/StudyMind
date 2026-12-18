package ma.emsi.studymind.model;

import java.time.LocalDate;

/** Un objet métier immuable représentant une tâche de révision. */
public record Task(long id, String title, String subject, LocalDate dueDate,
                   int estimatedMinutes, Priority priority, TaskStatus status, String notes) {
    public Task withStatus(TaskStatus newStatus) {
        return new Task(id, title, subject, dueDate, estimatedMinutes, priority, newStatus, notes);
    }
    public boolean isPending() { return status != TaskStatus.DONE; }
    @Override public String toString() { return subject + " · " + title; }
}
