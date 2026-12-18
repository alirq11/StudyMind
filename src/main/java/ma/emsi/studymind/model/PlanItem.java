package ma.emsi.studymind.model;

public record PlanItem(Task task, int minutes, int score) {
    public boolean isPartial() { return minutes < task.estimatedMinutes(); }
}
