package app.instead.focus;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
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
    static void start(Context c) { if (on(c)) c.startForegroundService(new Intent(c, WatchService.class)); }
    static String accessScreen() { return Settings.ACTION_USAGE_ACCESS_SETTINGS; }
}
