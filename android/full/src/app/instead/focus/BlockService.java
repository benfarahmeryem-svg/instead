package app.instead.focus;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;

/** Closes Shorts and Reels, locks social apps after 5 minutes until a task is solved, and enforces daily minutes. */
public class BlockService extends AccessibilityService implements Locker.Host {
    static final String YT = "com.google.android.youtube", IG = "com.instagram.android", CHROME = "com.android.chrome";
    /** Full-screen short-video players. App updates can rename these ids; this is the place to fix it. */
    static final String[] YT_IDS = {"reel_recycler", "reel_player_page_container", "reel_watch_fragment_root", "reel_watch_player", "reel_player_underlay", "reel_watch_pager_view_pager"};
    static final String[] IG_IDS = {"clips_viewer_view_pager", "clips_viewer_container", "root_clips_layout"};

    private Locker lock;
    private long lastLook;
    private final BroadcastReceiver unlocked = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { lock.h.postDelayed(BlockService.this::look, 500); }
    };

    @Override protected void onServiceConnected() {
        lock = new Locker(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, this);
        lock.store.switchedOn();
        AccessibilityServiceInfo i = getServiceInfo();
        List<String> pk = new ArrayList<>(Store.BY_PKG.keySet());
        pk.add(CHROME);
        i.packageNames = pk.toArray(new String[0]);   // no events from any other app
        setServiceInfo(i);
        registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_PRESENT));
        lock.h.postDelayed(this::look, 300);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        long now = SystemClock.uptimeMillis();
        if (now - lastLook < 250 && e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        look();
    }

    @Override public void look() {
        if (lock == null || lock.busy()) return;
        lastLook = SystemClock.uptimeMillis();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return;
        String pkg = root.getPackageName().toString();
        if (lock.check(pkg)) return;
        if ((Store.BY_PKG.containsKey(pkg) || pkg.equals(CHROME)) && lock.store.value("shorts") == 0 && isShorts(root, pkg)) closeShorts(pkg, 0);
    }

    @Override public void home() { performGlobalAction(GLOBAL_ACTION_HOME); }

    @Override public String top() {
        for (AccessibilityWindowInfo w : getWindows()) if (w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) {
            AccessibilityNodeInfo r = w.getRoot();
            if (r != null && r.getPackageName() != null && !getPackageName().contentEquals(r.getPackageName())) return r.getPackageName().toString();
        }
        return null;
    }

    // ---- Shorts and Reels ----

    private boolean isShorts(AccessibilityNodeInfo root, String pkg) {
        if (pkg.equals(YT)) return bigNode(root, YT, YT_IDS);
        if (pkg.equals(IG)) return bigNode(root, IG, IG_IDS);
        if (pkg.equals(CHROME)) {
            for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(CHROME + ":id/url_bar")) {
                if (n.isFocused() || n.getText() == null) continue;   // still typing an address
                String u = n.getText().toString().toLowerCase();
                if (u.contains("youtube.com/shorts") || u.contains("instagram.com/reel") || u.contains("facebook.com/reel") || u.contains("tiktok.com")) return true;
            }
        }
        return false;
    }

    /** The player must fill most of the screen, so a row of Shorts thumbnails in a feed doesn't count. */
    private boolean bigNode(AccessibilityNodeInfo root, String pkg, String[] ids) {
        int screen = getResources().getDisplayMetrics().heightPixels;
        Rect r = new Rect();
        for (String id : ids) for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(pkg + ":id/" + id)) {
            n.getBoundsInScreen(r);
            if (n.isVisibleToUser() && r.height() > screen * 0.6) return true;
        }
        return false;
    }

    /** Goes back up to twice, then to the home screen if the player is still open. */
    private void closeShorts(String pkg, int tries) {
        lock.closing = true;
        performGlobalAction(tries < 2 ? GLOBAL_ACTION_BACK : GLOBAL_ACTION_HOME);
        lock.h.postDelayed(() -> {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (tries < 2 && root != null && pkg.contentEquals(String.valueOf(root.getPackageName())) && isShorts(root, pkg)) { closeShorts(pkg, tries + 1); return; }
            lock.closing = false;
            lock.store.countBlock();
            lock.show(pkg.equals(IG) ? "Reels closed" : "Short videos closed", "The rest of the app still works.", null, null);
        }, 700);
    }

    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(Intent i) { lock.stop(); unregisterReceiver(unlocked); return super.onUnbind(i); }
}
