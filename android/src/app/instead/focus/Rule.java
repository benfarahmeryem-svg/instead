package app.instead.focus;

/**
 * One setting where a bigger value is looser (minutes a day, or 0 blocked / 1 allowed).
 * Tightening applies at once. Loosening waits until tomorrow, except to undo a
 * tightening made in the last 10 minutes. No Android imports, so it runs on a plain JVM.
 */
final class Rule {
    static final long GRACE = 10 * 60_000L;
    int cur, pending = -1, graceVal = -1;
    long pendingDay, graceUntil;

    Rule(int v) { cur = v; }

    static Rule parse(String s, int def) {
        Rule r = new Rule(def);
        if (s == null) return r;
        String[] p = s.split(",");
        r.cur = Integer.parseInt(p[0]); r.pending = Integer.parseInt(p[1]); r.pendingDay = Long.parseLong(p[2]);
        r.graceVal = Integer.parseInt(p[3]); r.graceUntil = Long.parseLong(p[4]);
        return r;
    }

    @Override public String toString() { return cur + "," + pending + "," + pendingDay + "," + graceVal + "," + graceUntil; }

    int value(long day) {
        if (pending >= 0 && day > pendingDay) { cur = pending; pending = -1; }
        return cur;
    }

    /** Returns true if the change applies now, false if it waits until tomorrow. */
    boolean set(int v, long now, long day, boolean free) {
        value(day);
        if (v <= cur || free) {
            if (v < cur && now >= graceUntil) { graceVal = cur; graceUntil = now + GRACE; }
            cur = v; pending = -1;
            return true;
        }
        if (now < graceUntil && v <= graceVal) { cur = v; pending = -1; return true; }
        pending = v; pendingDay = day;
        return false;
    }
}
