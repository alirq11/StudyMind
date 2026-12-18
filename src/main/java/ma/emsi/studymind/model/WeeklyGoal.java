package ma.emsi.studymind.model;

import java.time.LocalDate;

public record WeeklyGoal(LocalDate weekStart, int targetMinutes) {}
