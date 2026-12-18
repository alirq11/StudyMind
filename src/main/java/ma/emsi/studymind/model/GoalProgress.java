package ma.emsi.studymind.model;

public record GoalProgress(WeeklyGoal goal, int studiedMinutes) {
    public int remainingMinutes() { return Math.max(0, goal.targetMinutes() - studiedMinutes); }
    public int percent() { return (int) Math.round(studiedMinutes * 100.0 / goal.targetMinutes()); }
    public boolean reached() { return studiedMinutes >= goal.targetMinutes(); }
}
