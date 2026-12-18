package ma.emsi.studymind.model;

import java.time.LocalDateTime;

/** taskId peut être null pour une session libre ou une tâche supprimée. */
public record StudySession(long id, Long taskId, String title, int minutes, LocalDateTime endedAt) {}
