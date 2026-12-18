package ma.emsi.studymind.model;

public enum Priority {
    LOW("Basse", 10), MEDIUM("Normale", 25), HIGH("Haute", 40);
    private final String label;
    private final int weight;
    Priority(String label, int weight) { this.label = label; this.weight = weight; }
    public int weight() { return weight; }
    @Override public String toString() { return label; }
}
