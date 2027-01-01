package app.instead.focus;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;

/** Lite version: only knows which app is in front, through Usage access. It can't see what is on the screen. */
final class Flavor {
    static final boolean LITE = true;

    static boolean usage(Context c) {
        return c.getSystemService(AppOpsManager.class).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }
    static boolean overlay(Context c) { return Settings.canDrawOverlays(c); }
    static boolean on(Context c) { return usage(c) && overlay(c); }
    static boolean running() { return WatchService.live != null; }
    static void demo() { WatchService s = WatchService.live; if (s != null) s.demo(); }
    /** Starts the limits the moment both permissions are on, even if the user never comes back to this app. */
    static void watchPermissions(Context c) {
        Context a = c.getApplicationContext();
        Handler h = new Handler(Looper.getMainLooper());
        AppOpsManager.OnOpChangedListener l = (op, pkg) -> h.postDelayed(() -> start(a), 500);
        AppOpsManager m = a.getSystemService(AppOpsManager.class);
        m.startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, a.getPackageName(), l);
        m.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, a.getPackageName(), l);
    }
    static void start(Context c) { if (on(c)) c.startForegroundService(new Intent(c, WatchService.class)); }
    static String accessScreen() { return Settings.ACTION_USAGE_ACCESS_SETTINGS; }
}
