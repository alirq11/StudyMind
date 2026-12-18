package ma.emsi.studymind.service;

import ma.emsi.studymind.exception.ValidationException;
import ma.emsi.studymind.model.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Heuristique déterministe : score de priorité + urgence, puis allocation du budget. */
public class PlannerService {
    public int score(Task task, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, task.dueDate());
        int urgency = days < 0 ? 100 : days == 0 ? 70 : days == 1 ? 50 : days <= 3 ? 30 : days <= 7 ? 15 : 0;
        return task.priority().weight() + urgency;
    }

    public List<PlanItem> generate(List<Task> tasks, int availableMinutes, LocalDate today) throws ValidationException {
        if (availableMinutes < 1 || availableMinutes > 720)
            throw new ValidationException("Le temps disponible doit être entre 1 et 720 minutes.");
        List<Task> pending = tasks.stream().filter(Task::isPending)
                .sorted(Comparator.<Task>comparingInt(t -> score(t, today)).reversed()
                        .thenComparing(Task::dueDate).thenComparingLong(Task::id)).toList();
        List<PlanItem> plan = new ArrayList<>();
        int remaining = availableMinutes;
        for (Task task : pending) {
            if (remaining == 0) break;
            int minutes = Math.min(remaining, task.estimatedMinutes());
            plan.add(new PlanItem(task, minutes, score(task, today)));
            remaining -= minutes;
        }
        return List.copyOf(plan);
    }
}
