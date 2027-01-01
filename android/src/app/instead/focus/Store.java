package app.instead.focus;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Settings and today's minutes. Everything stays in this app's private storage. */
final class Store {
    static final int NONE = 9999;
    static final long SETUP = 30 * 60_000L;

    static final class App {
        final String key, name; final int def; final String[] pkgs;
        App(String key, String name, int def, String... pkgs) { this.key = key; this.name = name; this.def = def; this.pkgs = pkgs; }
    }
    static final App[] APPS = {
        new App("yt", "YouTube", NONE, "com.google.android.youtube"),
        new App("ig", "Instagram", 30, "com.instagram.android", "com.instagram.lite"),
        new App("tt", "TikTok", 15, "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go", "com.ss.android.ugc.trill.go", "com.tiktok.lite.go"),
        new App("fb", "Facebook", 30, "com.facebook.katana", "com.facebook.lite"),
        new App("sc", "Snapchat", 30, "com.snapchat.android"),
        new App("tw", "X", 30, "com.twitter.android", "com.twitter.android.lite"),
        new App("rd", "Reddit", 30, "com.reddit.frontpage"),
        new App("th", "Threads", 30, "com.instagram.barcelona"),
        new App("pi", "Pinterest", 30, "com.pinterest"),
    };
    static final Map<String, App> BY_PKG = new LinkedHashMap<>();
    static { for (App a : APPS) for (String p : a.pkgs) BY_PKG.put(p, a); }

    final SharedPreferences p;
    Store(Context c) { p = c.getSharedPreferences("blocker", Context.MODE_PRIVATE); }

    static long day() { return LocalDate.now().toEpochDay(); }
    static int def(String key) {
        if (key.equals("pause")) return Flavor.LITE ? 0 : 1; // 0 = every app, 1 = every app but YouTube, 2 = off
        for (App a : APPS) if (a.key.equals(key)) return a.def;
        return 0; // "shorts": 0 = blocked
    }
    static boolean known(String key) {
        if (key.equals("shorts") || key.equals("pause")) return true;
        for (App a : APPS) if (a.key.equals(key)) return true;
        return false;
    }

    Rule rule(String key) { return Rule.parse(p.getString("r_" + key, null), def(key)); }
    int value(String key) { return rule(key).value(day()); }

    /** Until blocking is first switched on, and for 30 minutes after, every change applies at once. */
    boolean free() { long t = p.getLong("firstOn", 0); return t == 0 || System.currentTimeMillis() < t + SETUP; }
    void switchedOn() { if (p.getLong("firstOn", 0) == 0) p.edit().putLong("firstOn", System.currentTimeMillis()).apply(); }

    boolean set(String key, int v) {
        Rule r = rule(key);
        boolean now = r.set(v, System.currentTimeMillis(), day(), free());
        p.edit().putString("r_" + key, r.toString()).apply();
        return now;
    }

    long used(String key) { return p.getLong("ud_" + key, -1) == day() ? p.getLong("u_" + key, 0) : 0; }
    void addUsed(String key, long ms) { p.edit().putLong("u_" + key, used(key) + ms).putLong("ud_" + key, day()).apply(); }

    boolean extraTaken(String key) { return p.getLong("x_" + key, -1) == day(); }
    void takeExtra(String key) { p.edit().putLong("x_" + key, day()).apply(); }

    long limitMs(String key) {
        int v = value(key);
        return v == NONE ? Long.MAX_VALUE : (v + (v > 0 && extraTaken(key) ? 5 : 0)) * 60_000L;
    }

    // ---- the 5-minute lock: one stretch shared by all social apps, so switching apps doesn't reset it ----
    static final long STRETCH = 5 * 60_000L, BREAK = 10 * 60_000L;

    boolean pauses(String key) { int v = value("pause"); return v == 0 || (v == 1 && !key.equals("yt")); }

    /** Time in the current stretch. A 10-minute break clears it, but once it is full only a task (or a new day) does. */
    long stretch() {
        if (p.getLong("sd", -1) != day()) return 0;
        long s = p.getLong("s", 0);
        return s < STRETCH && System.currentTimeMillis() - p.getLong("sAt", 0) > BREAK ? 0 : s;
    }
    void addStretch(long ms) { p.edit().putLong("s", stretch() + ms).putLong("sd", day()).putLong("sAt", System.currentTimeMillis()).apply(); }
    int unlocksToday() { return p.getLong("nd", -1) == day() ? p.getInt("n", 0) : 0; }
    void unlock() { p.edit().putInt("n", unlocksToday() + 1).putLong("nd", day()).putLong("s", 0).apply(); }

    // ---- did the phone close the app? ----
    void beat() { p.edit().putLong("beat", System.currentTimeMillis()).apply(); }
    /** Call when the watcher starts. A long silence while the phone was on means something closed it. */
    void started() {
        long b = p.getLong("beat", 0), now = System.currentTimeMillis(), boot = now - android.os.SystemClock.elapsedRealtime();
        if (b > boot && now - b > 5 * 60_000L) p.edit().putLong("gapFrom", b).putLong("gapTo", now).apply();
        beat();
    }

    int blockedToday() { return p.getLong("bd", -1) == day() ? p.getInt("b", 0) : 0; }
    void countBlock() { p.edit().putInt("b", blockedToday() + 1).putLong("bd", day()).apply(); }
}
