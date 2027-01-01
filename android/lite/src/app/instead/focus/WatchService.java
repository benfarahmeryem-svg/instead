package app.instead.focus;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.WindowManager;

/** Checks which app is in front every second and a half while the screen is on. */
public class WatchService extends Service implements Locker.Host {
    static final long POLL = 1500, WATCHDOG = 10 * 60_000L;
    static final String WAKE = "app.instead.focus.WAKE";
    static volatile WatchService live;
    private long beat;
    private Locker lock;
    private String top;
    private long seen;      // usage events are read up to this time

    @Override public void onCreate() {
        NotificationManager n = getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("on", "Limits are on", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, new Notification.Builder(this, "on").setSmallIcon(R.drawable.yarn).setContentTitle("Social media limits are on").setContentIntent(open).setOngoing(true).build());
        lock = new Locker(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, this);
        lock.store.switchedOn();
        lock.store.started();
        live = this;
        lock.h.post(poll);
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!Flavor.on(WatchService.this)) { stopSelf(); return; }
            long now = SystemClock.elapsedRealtime();
            if (beat == 0 || now - beat > 60_000) { beat = now; lock.store.beat(); wakeIn(WATCHDOG); }
            if (lock.awake() && !lock.counting()) look();   // while counting, Locker looks every second itself
            lock.h.postDelayed(this, POLL);
        }
    };

    /** Pushed back every minute while we run, so it only fires if the phone has closed the app. */
    private void wakeIn(long ms) {
        PendingIntent p = PendingIntent.getBroadcast(this, 1, new Intent(WAKE, null, this, BootReceiver.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, p);
    }

    /** Some phones close an app when it is swiped out of the recent apps. */
    @Override public void onTaskRemoved(Intent i) { wakeIn(3000); super.onTaskRemoved(i); }

    void demo() { lock.h.post(() -> { if (!lock.busy()) lock.demo(); }); }

    @Override public void look() {
        if (lock.busy()) return;
        String t = top();
        if (t != null) lock.check(t);
    }

    @Override public String top() {
        long now = System.currentTimeMillis();
        if (seen == 0 || seen > now) seen = now - 3 * 3600_000L;
        UsageEvents ev = getSystemService(UsageStatsManager.class).queryEvents(seen - 2000, now);   // overlap: events can arrive a little late
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev != null && ev.hasNextEvent()) {
            ev.getNextEvent(e);
            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) top = e.getPackageName();
        }
        seen = now;
        return top;
    }

    @Override public void home() { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }

    @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
    @Override public void onDestroy() { live = null; lock.stop(); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
