package dev.reroute.app;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * Read-only, bounded verification of an explicit setup action. No service names,
 * device IDs or window contents retained. No permission writes or automatic retries.
 */
final class GestureSetupCheck {
    static final long STABLE_MS = 8_000L;
    private static final long OBSERVE_MS = 90_000L;
    private static final long REMEMBER_MS = 900_000L;
    private static volatile Trial recent;
    private static volatile boolean verifying;
    private static Runnable stopObserver;

    private GestureSetupCheck() {}

    static final class State {
        final boolean readable, listed, bound, other;
        final int global;

        State(boolean readable, boolean listed, boolean bound, boolean other, int global) {
            this.readable = readable;
            this.listed = listed;
            this.bound = bound;
            this.other = other;
            this.global = global;
        }

        boolean ready() { return readable && listed && bound && global != 0; }

        String status() {
            if (!readable) return "unknown";
            if (!listed) return "off";
            if (global == 0) return "global_off";
            return bound ? "connected" : "disconnected";
        }
    }

    static State parse(String list, String pkg, String cls, int global, boolean bound) {
        boolean mine = false, other = false;
        if (list != null) {
            for (String part : list.split(":")) {
                if (ShizukuHelper.containsService(part, pkg, cls)) mine = true;
                else if (part.indexOf('/') > 0) other = true;
            }
        }
        // A missing value while other accessibility services are active may be a filtered read.
        return new State(mine || other || global == 0, mine, bound, other, global);
    }

    static State read(Context context) {
        boolean bound = GeminiPowerService.instance != null;
        try {
            ContentResolver cr = context.getContentResolver();
            String list = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            int global = Settings.Secure.getInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, -1);
            return parse(list, context.getPackageName(), GeminiPowerService.class.getName(), global, bound);
        } catch (RuntimeException unavailable) {
            return new State(false, false, bound, false, -1);
        }
    }

    static final class Trial {
        final long began;
        private long since = -1;
        private boolean sawSelf, sawOther, wasReady, removed, cleared;
        Trial(long now) { began = now; }

        synchronized void observe(State s, long now) {
            if (now < began || now - began > OBSERVE_MS) return;
            if (s.readable) {
                sawSelf |= s.listed;
                sawOther |= s.other;
                if (sawSelf && !s.listed) {
                    removed = true;
                    if (sawOther && !s.other && s.global == 0) cleared = true;
                }
            }
            if (!s.ready()) since = -1;
            else {
                if (since < 0) since = now;
                wasReady = true;
            }
        }

        synchronized boolean stable(long now) {
            return since >= 0 && now - since >= STABLE_MS && now - began <= OBSERVE_MS;
        }

        synchronized String result(State now) {
            if (now.ready()) return "connected";
            if (!now.readable) return "unknown";
            if (!now.listed && cleared && !now.other && now.global == 0) return "list_cleared";
            if (!now.listed && removed) return "removed";
            if (now.listed && wasReady && now.global != 0) return "lost_binding";
            return now.status();
        }
    }

    static boolean checking() { return verifying; }

    static Trial startAuto(Context context) {
        long now = SystemClock.elapsedRealtime();
        Trial trial = new Trial(now);
        trial.observe(read(context), now);
        recent = trial;
        verifying = true;
        return trial;
    }

    static void endAuto() { verifying = false; }

    // Only while the user is visiting Accessibility from Reroute. Also read
    // on return, as the list and the Android master flag can change separately.
    static void watchSettings(Context context) {
        if (verifying) return;
        if (stopObserver != null) stopObserver.run();
        Context app = context.getApplicationContext();
        long now = SystemClock.elapsedRealtime();
        Trial trial = new Trial(now);
        trial.observe(read(app), now);
        recent = trial;
        Handler handler = new Handler(Looper.getMainLooper());
        ContentResolver cr = app.getContentResolver();
        ContentObserver observer = new ContentObserver(handler) {
            @Override public void onChange(boolean selfChange) {
                if (recent == trial) trial.observe(read(app), SystemClock.elapsedRealtime());
            }
        };
        stopObserver = new Runnable() {
            @Override public void run() {
                handler.removeCallbacks(this);
                try { cr.unregisterContentObserver(observer); } catch (RuntimeException ignored) {}
                if (stopObserver == this) stopObserver = null;
            }
        };
        try {
            cr.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, observer);
            cr.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED), false, observer);
            handler.postDelayed(stopObserver, OBSERVE_MS);
        } catch (RuntimeException denied) { stopObserver.run(); }
    }

    static String result(State s) {
        Trial trial = recent;
        long now = SystemClock.elapsedRealtime();
        if (trial == null || now - trial.began > REMEMBER_MS) return s.status();
        trial.observe(s, now);
        return trial.result(s);
    }

    static String hint(String code) {
        switch (code) {
            case "list_cleared":
                return "The enabled services list is empty. Check your other Accessibility services. Restart the phone and check Reroute manually without repeating automatic setup.";
            case "removed":
                return "Reroute disappeared from the enabled services list. Restart your phone, enable the service manually and check the switch again after 10 seconds.";
            case "lost_binding":
                return "The switch is still on, but the service disconnected. Check Gestures and stops under Background activity.";
            case "global_off":
                return "Android reports that Accessibility is off. Check the Reroute switch in system settings.";
            case "unknown":
                return "Android could not confirm the enabled services list. Check the Reroute switch in system settings.";
            case "disconnected":
                return "The switch is on but the service is disconnected. Check Accessibility.";
            case "connected":
                return "Tap Check service to verify that Reroute receives Android events. If it does, leave the switch on.";
            default:
                return "Open \"Accessibility\" and select Reroute. If the toggle is grayed out, check restricted settings in \"App info\".";
        }
    }
}
