package dev.reroute.app;

/** The preview and execution share this exact allow-list. No implicit prerequisites. */
final class SetupPlan {
    enum Step {
        SECURE(1, "Secure settings", "Grants WRITE_SECURE_SETTINGS to Reroute for changing protected Android settings.",
                "Secure settings", "Grants WRITE_SECURE_SETTINGS to Reroute for changing protected Android settings."),
        GESTURES(2, "Gesture service", "Enables Reroute accessibility and checks the connection. Needs secure settings. Manual setup is also available in Android.",
                "Gesture service", "Enables Reroute accessibility and checks the connection. Needs secure settings. Manual setup is also available in Android."),
        OVERLAY(4, "Floating windows", "Lets Reroute display over other apps. Some devices require this for lock screen launches.",
                "Floating windows", "Lets Reroute display over other apps. Some devices require this for lock screen launches."),
        NOTIFY(8, "Reroute notifications", "Allows Reroute to post notifications. This does not grant access to incoming notifications.",
                "Reroute notifications", "Allows Reroute to post notifications. This does not grant access to incoming notifications."),
        WRITE(16, "Modify system settings", "Lets Reroute change system settings such as brightness.",
                "Modify system settings", "Lets Reroute change system settings such as brightness."),
        BATTERY(32, "Reroute background activity", "Exempts only Reroute from Android battery optimisation. Power use may increase.",
                "Reroute background activity", "Exempts only Reroute from Android battery optimisation. Power use may increase."),
        POWER(64, "Power button", "Configures long press and wake settings for this device. May change the power menu.",
                "Power button", "Configures long press and wake settings for this device. May change the power menu."),
        GOOGLE(128, "Set Google as assistant", "Sets Google as assistant and speech recogniser. Leaves an active ChatGPT service unchanged.",
                "Set Google as assistant", "Sets Google as assistant and speech recogniser. Leaves an active ChatGPT service unchanged.");

        final int bit;
        final String ru, details, en, description;
        Step(int bit, String ru, String details, String en, String description) {
            this.bit = bit; this.ru = ru; this.details = details; this.en = en; this.description = description;
        }
    }

    final int mask;
    SetupPlan(int mask) {
        int known = 0;
        for (Step step : Step.values()) if ((mask & step.bit) != 0) {
            known |= step.bit;
        }
        if (known != mask) throw new IllegalArgumentException("Invalid selection");
        this.mask = known;
    }

    boolean has(Step step) { return (mask & step.bit) != 0; }
    int size() { return Integer.bitCount(mask); }
    boolean needsSecure(boolean granted) { return has(Step.GESTURES) && !granted && !has(Step.SECURE); }

    // Only reconfigure system repair when the user explicitly sets up the related functions.
    // Granting secure access must never silently opt in to restoring either role or button.
    int restoreMask(int previous) {
        int choices = mask & (Step.POWER.bit | Step.GOOGLE.bit);
        return (has(Step.SECURE) || choices != 0) ? choices : previous;
    }

    interface Runner { void accept(Step step); }
    void run(Runner runner) {
        if (mask == 0) throw new IllegalStateException("Select at least one action");
        for (Step step : Step.values()) if (has(step)) runner.accept(step);
    }
}
