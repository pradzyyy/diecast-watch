package in.diecast.watch;
import java.util.*;

/** Decides when a check is due, and makes sure only one runs, always ends, and never blocks the next. */
final class Turn {
    static final long STUCK = 4 * 60000L, MIN = 60000L;
    private final LinkedHashSet<Integer> queue = new LinkedHashSet<Integer>();
    private int run; private boolean busy, whole; private long beat;

    /** Started is when the last check began, ended is when one last finished. Times are clock times. */
    static boolean due(boolean on, int hour, long now, long started, long ended, int minutes) {
        if (!on || hour < 7) return false;
        long since = now - started;
        if (since < 0) return true;                                   // the clock was changed
        return since >= minutes * MIN - 30000 || (ended < started && since >= 2 * MIN);   // cut short, by an update or a restart
    }
    static long wait(int hour, long now, long started, int minutes) {
        long full = minutes * MIN, w = started + full - now;
        return hour < 7 || w > full ? full : Math.max(MIN, w);
    }
    /** Asks for a check of one store, or all of them (-1). Returns a run number to start, or 0 if one is already going. */
    synchronized int ask(int only, int stores, long up) {
        if (busy && up - beat > STUCK) { busy = false; queue.clear(); }
        if (busy) { if (only >= 0) queue.add(only); return 0; }       // a check that's running is never made longer by the timer
        whole = only < 0; if (only >= 0) queue.add(only); else for (int s = 0; s < stores; s++) queue.add(s);
        busy = true; beat = up; return ++run;
    }
    synchronized int next(int r, long up) {
        if (!live(r, up)) return -1;
        Iterator<Integer> q = queue.iterator(); if (!q.hasNext()) return -1;
        int s = q.next(); q.remove(); return s;
    }
    synchronized boolean live(int r, long up) { if (!busy || r != run) return false; beat = up; return true; }
    synchronized boolean whole() { return whole; }
    synchronized boolean busy(long up) { return busy && up - beat <= STUCK; }
    synchronized boolean done(int r) { if (!busy || r != run) return false; busy = false; return true; }
    synchronized void cancel() { busy = false; queue.clear(); }
}
