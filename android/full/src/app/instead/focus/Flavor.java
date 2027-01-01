package app.instead.focus;

import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;

/** Full version: sees screens through Android's Accessibility service, so it can close only Shorts and Reels. */
final class Flavor {
    static final boolean LITE = false;

    static boolean on(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null) return false;
        ComponentName me = new ComponentName(c, BlockService.class);
        for (String x : s.split(":")) if (me.equals(ComponentName.unflattenFromString(x))) return true;
        return false;
    }
    static boolean usage(Context c) { return true; }
    static boolean overlay(Context c) { return true; }
    static boolean running() { return true; }
    static void watchPermissions(Context c) { }
    static void demo() { }
    static void start(Context c) { }   // Android runs the service itself
    static String accessScreen() { return Settings.ACTION_ACCESSIBILITY_SETTINGS; }
}
