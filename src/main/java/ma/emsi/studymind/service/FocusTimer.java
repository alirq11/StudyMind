package ma.emsi.studymind.service;

/** Véritable worker Runnable : le compte à rebours ne bloque jamais le thread Swing.
 *  synchronized protège l'état partagé ; nanoTime évite la dérive de Thread.sleep.
 */
public final class FocusTimer implements Runnable, AutoCloseable {
    public enum State { IDLE, RUNNING, PAUSED, FINISHED }
    public record Snapshot(long generation, int remainingSeconds, State state) {}
    @FunctionalInterface public interface Listener { void onChange(Snapshot snapshot); }

    private final Object lock = new Object();
    private final Listener listener;
    private final Thread worker;
    private State state = State.IDLE;
    private long generation;
    private long remainingNanos;
    private long endNanos;
    private boolean closed;

    public FocusTimer(Listener listener) {
        this.listener = listener;
        worker = new Thread(this, "studymind-focus");
        worker.setDaemon(true);
        worker.start();
    }
    public long start(int seconds) {
        if (seconds < 1 || seconds > 7200) throw new IllegalArgumentException("Durée invalide");
        synchronized (lock) {
            if (closed) throw new IllegalStateException("Minuteur fermé");
            if (state == State.RUNNING || state == State.PAUSED) throw new IllegalStateException("Session déjà active");
            generation++;
            remainingNanos = seconds * 1_000_000_000L;
            endNanos = System.nanoTime() + remainingNanos;
            state = State.RUNNING;
            lock.notifyAll();
            return generation;
        }
    }
    public void pause() {
        synchronized (lock) {
            if (state == State.RUNNING) {
                long left = endNanos - System.nanoTime();
                if (left <= 0) { lock.notifyAll(); return; }
                remainingNanos = left;
                state = State.PAUSED;
                lock.notifyAll();
            }
        }
    }
    public void resume() {
        synchronized (lock) {
            if (state == State.PAUSED) {
                endNanos = System.nanoTime() + remainingNanos;
                state = State.RUNNING;
                lock.notifyAll();
            }
        }
    }
    public long reset() {
        synchronized (lock) {
            generation++;
            state = State.IDLE;
            remainingNanos = 0;
            lock.notifyAll();
            return generation;
        }
    }
    public Snapshot snapshot() {
        synchronized (lock) {
            long nanos = state == State.RUNNING ? Math.max(0, endNanos - System.nanoTime()) : remainingNanos;
            return new Snapshot(generation, (int) ((nanos + 999_999_999L) / 1_000_000_000L), state);
        }
    }
    @Override public void run() {
        Snapshot previous = null;
        try {
            while (true) {
                Snapshot current;
                synchronized (lock) {
                    if (closed) return;
                    if (state == State.RUNNING && System.nanoTime() >= endNanos) {
                        state = State.FINISHED;
                        remainingNanos = 0;
                    }
                    current = snapshot();
                }
                if (!current.equals(previous)) { listener.onChange(current); previous = current; }
                synchronized (lock) {
                    if (closed) return;
                    // Si l'état a changé depuis l'émission, recommencer immédiatement.
                    if (!snapshot().equals(current)) continue;
                    lock.wait(state == State.RUNNING ? 100L : 0L);
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
    @Override public void close() {
        synchronized (lock) { closed = true; lock.notifyAll(); }
        worker.interrupt();
    }
}
