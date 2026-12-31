package app.instead.focus;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;

/** Closes Shorts and Reels, locks social apps after 5 minutes until a task is solved, and enforces daily minutes. */
public class BlockService extends AccessibilityService {
    static final String YT = "com.google.android.youtube", IG = "com.instagram.android", CHROME = "com.android.chrome";
    /** Full-screen short-video players. App updates can rename these ids; this is the place to fix it. */
    static final String[] YT_IDS = {"reel_recycler", "reel_player_page_container", "reel_watch_fragment_root", "reel_watch_player", "reel_player_underlay", "reel_watch_pager_view_pager"};
    static final String[] IG_IDS = {"clips_viewer_view_pager", "clips_viewer_container", "root_clips_layout"};

    static final long TICK = 1000, SAVE = 5000;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Store store;
    private Store.App current;      // social app in front
    private long last, unsaved;     // elapsedRealtime of last tick, ms not written yet
    private boolean ticking, closing;
    private long lastLook;
    private ScrollView card;
    private boolean covering;       // the card locks an open app, so leaving it means going to the home screen
    private String cardOver;        // app under the card; the card goes away when another app comes up
    private final Random random = new Random();
    private AudioFocusRequest quiet;
    private final BroadcastReceiver unlocked = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { h.postDelayed(BlockService.this::look, 500); }
    };

    @Override protected void onServiceConnected() {
        store = new Store(this);
        store.switchedOn();
        AccessibilityServiceInfo i = getServiceInfo();
        List<String> pk = new ArrayList<>(Store.BY_PKG.keySet());
        pk.add(CHROME);
        i.packageNames = pk.toArray(new String[0]);   // no events from any other app
        setServiceInfo(i);
        registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_PRESENT));
        h.postDelayed(this::look, 300);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        long now = SystemClock.uptimeMillis();
        if (now - lastLook < 250 && e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        look();
    }

    private void look() {
        if (store == null || card != null || closing) return;
        lastLook = SystemClock.uptimeMillis();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return;
        String pkg = root.getPackageName().toString();
        Store.App app = Store.BY_PKG.get(pkg);
        track(app);
        if (app != null && (overLimit(app) || locked(app, pkg))) return;
        if ((app != null || pkg.equals(CHROME)) && store.value("shorts") == 0 && isShorts(root, pkg)) closeShorts(pkg, 0);
    }

    // ---- time limits ----

    private void track(Store.App app) {
        if (app != current) { flush(); current = app; last = SystemClock.elapsedRealtime(); }
        if (current != null && !ticking) { ticking = true; h.postDelayed(tick, TICK); }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            ticking = false;
            if (current == null || card != null) return;
            long now = SystemClock.elapsedRealtime();
            if (!getSystemService(PowerManager.class).isInteractive()) { flush(); current = null; return; }
            unsaved += Math.min(now - last, 3 * TICK);
            last = now;
            if (unsaved >= SAVE) flush();
            look();   // clears current when another app is in front
            if (current != null && !ticking && card == null) { ticking = true; h.postDelayed(this, TICK); }
        }
    };

    private void flush() {
        if (current != null && unsaved > 0) {
            store.addUsed(current.key, unsaved);
            if (store.pauses(current.key)) store.addStretch(unsaved);
        }
        unsaved = 0;
    }

    private boolean overLimit(Store.App a) {
        if (store.used(a.key) + unsaved < store.limitMs(a.key)) return false;
        flush();
        current = null;
        closing = true;
        performGlobalAction(GLOBAL_ACTION_HOME);
        int v = store.value(a.key);
        boolean extra = v > 0 && !store.extraTaken(a.key);
        h.postDelayed(() -> {
            closing = false;
            store.countBlock();
            show(v == 0 ? a.name + " is blocked" : "That’s your " + a.name + " time for today",
                 v == 0 ? "You chose to keep it closed." : "It opens again tomorrow.", extra ? () -> {
                     store.takeExtra(a.key); store.unlock(); hide(); open(a);
                 } : null, null);
        }, 500);
        return true;
    }

    /** Covers the app after 5 minutes. Only a finished task opens it again today. */
    private boolean locked(Store.App a, String pkg) {
        if (!store.pauses(a.key) || store.stretch() + unsaved < Store.STRETCH) return false;
        flush();
        store.countBlock();
        show("5 minutes of scrolling", "Time for something better. To get 5 more minutes, you’ll need to think for them.",
            () -> { store.unlock(); hide(); h.postDelayed(this::look, 300); }, pkg);
        return true;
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
        closing = true;
        performGlobalAction(tries < 2 ? GLOBAL_ACTION_BACK : GLOBAL_ACTION_HOME);
        h.postDelayed(() -> {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (tries < 2 && root != null && pkg.contentEquals(String.valueOf(root.getPackageName())) && isShorts(root, pkg)) { closeShorts(pkg, tries + 1); return; }
            closing = false;
            store.countBlock();
            show(pkg.equals(IG) ? "Reels closed" : "Short videos closed", "The rest of the app still works.", null, null);
        }, 700);
    }

    // ---- the card shown after closing something ----

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(0xFF2A1230); t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        t.setPadding(0, 0, 0, dp(12));
        return t;
    }

    private Button button(String s, boolean main, Runnable r) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextSize(17); b.setStateListAnimator(null);
        b.setTextColor(main ? 0xFFFFF7E2 : 0xFF2A1230);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(26)); g.setColor(main ? 0xFF2A1230 : Color.TRANSPARENT); g.setStroke(dp(2), 0xFF2A1230);
        b.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
        lp.topMargin = dp(12); b.setLayoutParams(lp);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private String idea() {
        try {
            JSONArray a = new JSONArray(store.p.getString("ideas", "[]"));
            if (a.length() > 0) return a.getString((int) (Math.random() * a.length()));
        } catch (Exception ignored) { }
        return "Read: open your book and read two pages.";
    }

    private void open(Store.App a) {
        for (String p : a.pkgs) {
            Intent i = getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) { startActivity(i); return; }
        }
    }

    /** reward: what solving the tasks gives, or null for no offer. over: the app being covered, or null for the home screen. */
    private void show(String title, String sub, Runnable reward, String over) {
        if (card != null) return;
        flush(); current = null;
        LinearLayout l = page();
        l.addView(text(title, 32, true));
        l.addView(text(sub, 17, false));
        l.addView(text(idea(), 20, false));
        l.addView(button("Do something instead", true, () -> { hide(); startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }));
        l.addView(button(over == null ? "Close" : "Leave the app", false, this::leave));
        if (reward != null) l.addView(button("Solve 3 tasks for 5 more minutes", false, () -> task(0, false, reward)));
        card = new ScrollView(this);
        card.setFillViewport(true); card.setBackgroundColor(0xFFF9BF2C);
        card.addView(l);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        getSystemService(WindowManager.class).addView(card, p);
        // Taking audio focus pauses the video underneath.
        quiet = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).build();
        getSystemService(AudioManager.class).requestAudioFocus(quiet);
        cardOver = over; covering = over != null;
        h.postDelayed(watch, covering ? 1000 : 3000);   // let the switch to the home screen finish first
    }

    private LinearLayout page() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER);
        l.setPadding(dp(28), dp(48), dp(28), dp(40));
        return l;
    }

    private void leave() {
        if (!covering) { hide(); h.postDelayed(this::look, 400); return; }
        performGlobalAction(GLOBAL_ACTION_HOME);
        h.postDelayed(this::hide, 400);
    }

    /** Never sits on top of a call, the lock screen or another app: it goes when the app under it does. */
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (card == null) return;
            String top = null;
            for (AccessibilityWindowInfo w : getWindows()) if (w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) {
                AccessibilityNodeInfo r = w.getRoot();
                if (r != null && r.getPackageName() != null && !getPackageName().contentEquals(r.getPackageName())) { top = r.getPackageName().toString(); break; }
            }
            if (cardOver == null) cardOver = top;
            if (!getSystemService(PowerManager.class).isInteractive() || (cardOver != null && !cardOver.equals(top))) { hide(); h.postDelayed(BlockService.this::look, 300); return; }
            h.postDelayed(this, 500);
        }
    };

    // ---- thinking tasks: three in a row, one of each kind; a wrong answer brings a new question ----

    private void task(int step, boolean wrong, Runnable reward) {
        if (card == null) return;
        if (step == Puzzle.KINDS) { reward.run(); return; }
        Puzzle z = Puzzle.make(step, store.unlocksToday(), random);
        LinearLayout l = page();
        l.addView(text("Task " + (step + 1) + " of " + Puzzle.KINDS + (wrong ? ". Not quite, here’s a new one." : ""), 16, false));
        l.addView(text(z.title, 22, true));
        TextView q = text(z.question, 32, true), a = text("", 32, true);
        l.addView(q);
        StringBuilder typed = new StringBuilder();
        a.setText("–"); l.addView(a);
        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"Delete", "0", "OK"}};
        for (String[] row : keys) {
            LinearLayout r = new LinearLayout(this);
            for (String k : row) {
                Button b = button(k, k.equals("OK"), () -> {
                    if (k.equals("OK")) {
                        if (typed.length() > 0) { boolean ok = typed.toString().equals(z.answer); task(ok ? step + 1 : step, !ok, reward); }
                        return;
                    }
                    if (k.equals("Delete")) { if (typed.length() > 0) typed.setLength(typed.length() - 1); }
                    else if (typed.length() < 10) typed.append(k);
                    a.setText(typed.length() == 0 ? "–" : typed);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4)); b.setLayoutParams(lp);
                r.addView(b);
            }
            pad.addView(r);
        }
        l.addView(pad);
        l.addView(button("Give up and leave", false, this::leave));
        if (z.showSeconds > 0) {
            pad.setVisibility(View.INVISIBLE);
            h.postDelayed(() -> { q.setText("Now backwards"); pad.setVisibility(View.VISIBLE); }, z.showSeconds * 1000L);
        }
        card.removeAllViews();
        card.addView(l);
        card.scrollTo(0, 0);
    }

    private void hide() {
        if (card == null) return;
        h.removeCallbacks(watch);
        getSystemService(WindowManager.class).removeView(card);
        getSystemService(AudioManager.class).abandonAudioFocusRequest(quiet);
        card = null;
    }

    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(Intent i) { flush(); hide(); unregisterReceiver(unlocked); h.removeCallbacksAndMessages(null); return super.onUnbind(i); }
}
