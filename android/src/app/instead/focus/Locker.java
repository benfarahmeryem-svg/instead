package app.instead.focus;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Random;
import org.json.JSONArray;

/** Counts time in social apps, and shows the lock, limit and task screens. Both versions of the app use it. */
final class Locker {
    /** How a version of the app sees and leaves other apps. */
    interface Host {
        void look();      // check which app is in front, and call check() with it
        void home();
        String top();     // package in front, ignoring our own card; null if unknown
    }

    static final long TICK = 1000, SAVE = 5000;
    private final Context c;
    private final int windowType;
    private final Host host;
    final Handler h = new Handler(Looper.getMainLooper());
    final Store store;
    private Store.App current;      // social app in front
    private long last, unsaved;     // elapsedRealtime of last tick, ms not written yet
    private boolean ticking;
    boolean closing;                // an app is being closed right now
    private ScrollView card;
    private boolean covering;       // the card locks an open app, so leaving it means going to the home screen
    private String cardOver;        // app under the card; the card goes away when another app comes up
    private final Random random = new Random();
    private AudioFocusRequest quiet;

    Locker(Context c, int windowType, Host host) { this.c = c; this.windowType = windowType; this.host = host; store = new Store(c); }

    boolean busy() { return card != null || closing; }
    boolean counting() { return current != null; }

    /** Call with the app in front. Returns true if it was closed or locked. */
    boolean check(String pkg) {
        Store.App app = Store.BY_PKG.get(pkg);
        track(app);
        return app != null && (overLimit(app) || locked(app, pkg));
    }

    /** Shows the lock screen on request, so the user can see that it works on their phone. */
    void demo() { show("The lock works", "This is what covers an app after 5 minutes of scrolling.", null, null); }

    void stop() { flush(); hide(); h.removeCallbacksAndMessages(null); }

    // ---- time limits ----

    void track(Store.App app) {
        if (app != current) { flush(); current = app; last = SystemClock.elapsedRealtime(); }
        if (current != null && !ticking) { ticking = true; h.postDelayed(tick, TICK); }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            ticking = false;
            if (current == null || card != null) return;
            long now = SystemClock.elapsedRealtime();
            if (!awake()) { flush(); current = null; return; }
            unsaved += Math.min(now - last, 3 * TICK);
            last = now;
            if (unsaved >= SAVE) flush();
            host.look();   // clears current when another app is in front
            if (current != null && !ticking && card == null) { ticking = true; h.postDelayed(this, TICK); }
        }
    };

    void flush() {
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
        host.home();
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
            () -> { store.unlock(); hide(); h.postDelayed(host::look, 300); }, pkg);
        return true;
    }

    // ---- the card shown after closing something ----

    private int dp(float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private TextView text(String s, int size, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(size); t.setTextColor(0xFF2A1230); t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        t.setPadding(0, 0, 0, dp(12));
        return t;
    }

    private Button button(String s, boolean main, Runnable r) {
        Button b = new Button(c);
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

    boolean awake() { return c.getSystemService(PowerManager.class).isInteractive(); }

    private void open(Store.App a) {
        for (String p : a.pkgs) {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) { c.startActivity(i); return; }
        }
    }

    /** reward: what solving the tasks gives, or null for no offer. over: the app being covered, or null for the home screen. */
    void show(String title, String sub, Runnable reward, String over) {
        if (card != null) return;
        flush(); current = null;
        LinearLayout l = page();
        l.addView(text(title, 32, true));
        l.addView(text(sub, 17, false));
        l.addView(text(idea(), 20, false));
        l.addView(button("Do something instead", true, () -> { hide(); c.startActivity(new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }));
        l.addView(button(over == null ? "Close" : "Leave the app", false, this::leave));
        if (reward != null) l.addView(button("Solve 3 tasks for 5 more minutes", false, () -> task(0, false, reward)));
        card = new ScrollView(c);
        card.setFillViewport(true); card.setBackgroundColor(0xFFF9BF2C);
        card.addView(l);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        c.getSystemService(WindowManager.class).addView(card, p);
        // Taking audio focus pauses the video underneath.
        quiet = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).build();
        c.getSystemService(AudioManager.class).requestAudioFocus(quiet);
        cardOver = over; covering = over != null;
        h.postDelayed(watch, covering ? 1000 : 3000);   // let the switch to the home screen finish first
    }

    private LinearLayout page() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER);
        l.setPadding(dp(28), dp(48), dp(28), dp(40));
        return l;
    }

    private void leave() {
        if (!covering) { hide(); h.postDelayed(host::look, 400); return; }
        host.home();                     // the watcher takes the card away once the app is gone
        h.postDelayed(this::hide, 2500);
    }

    /** Never sits on top of a call, the lock screen or another app: it goes when the app under it does. */
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (card == null) return;
            String top = host.top();
            if (cardOver == null) cardOver = top;
            if (!awake() || (cardOver != null && !cardOver.equals(top))) { hide(); h.postDelayed(host::look, 300); return; }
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
        LinearLayout pad = new LinearLayout(c);
        pad.setOrientation(LinearLayout.VERTICAL);
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"Delete", "0", "OK"}};
        for (String[] row : keys) {
            LinearLayout r = new LinearLayout(c);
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

    void hide() {
        if (card == null) return;
        h.removeCallbacks(watch);
        c.getSystemService(WindowManager.class).removeView(card);
        c.getSystemService(AudioManager.class).abandonAudioFocusRequest(quiet);
        card = null;
    }
}
