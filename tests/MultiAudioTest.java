package dev.reroute.app;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

public final class MultiAudioTest {
    private static int checks;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }

    public static void main(String[] args) {
        check(MultiAudioEngine.parseMultiAudioFocusDump("Multi Audio Focus enabled :true\n") == MultiAudioEngine.SYS_ON,
                "parse dumpsys true");
        check(MultiAudioEngine.parseMultiAudioFocusDump("  Multi Audio Focus enabled: false ") == MultiAudioEngine.SYS_OFF,
                "parse dumpsys false");
        check(MultiAudioEngine.parseMultiAudioFocusDump("") == MultiAudioEngine.SYS_UNKNOWN,
                "parse dumpsys empty");
        check(MultiAudioEngine.buildSystemMultiAudioAdbCommand(true)
                .contains("name:s:multi_audio_focus_enabled --bind value:i:1"), "adb sys enable");
        check(MultiAudioEngine.buildSystemMultiAudioAdbCommand(false)
                .contains("name:s:multi_audio_focus_enabled --bind value:i:0"), "adb sys disable");

        check(MultiAudioEngine.isValidPackage("org.telegram.messenger"), "valid pkg");
        check(MultiAudioEngine.isValidPackage("com.android.camera"), "valid camera");
        check(!MultiAudioEngine.isValidPackage("bad;rm -rf /"), "reject shell injection");
        check(!MultiAudioEngine.isValidPackage("com.test$(id)"), "reject command sub");
        check(!MultiAudioEngine.isValidPackage("nodot"), "reject single segment");
        check(!MultiAudioEngine.isValidPackage(""), "reject empty");
        check(!MultiAudioEngine.isValidPackage(null), "reject null");
        check(MultiAudioEngine.isValidUserId(0), "user 0 valid");
        check(MultiAudioEngine.isValidUserId(999), "clone 999 valid");
        check(!MultiAudioEngine.isValidUserId(-1), "reject negative user");
        check(!MultiAudioEngine.isValidUserId(100000), "reject huge user");

        check("cmd appops set --user 0 org.telegram.messenger TAKE_AUDIO_FOCUS ignore"
                .equals(MultiAudioEngine.buildSetCommand("org.telegram.messenger", 0, true)), "enable primary");
        check("cmd appops set --user 999 org.telegram.messenger TAKE_AUDIO_FOCUS default"
                .equals(MultiAudioEngine.buildSetCommand("org.telegram.messenger", 999, false)), "disable clone");
        check(MultiAudioEngine.buildSetCommand("bad pkg", 0, true).isEmpty(), "bad pkg returns empty");

        List<MultiAudioEngine.Target> targets = Arrays.asList(
                new MultiAudioEngine.Target("org.telegram.messenger", 0),
                new MultiAudioEngine.Target("org.telegram.messenger", 0),
                new MultiAudioEngine.Target("com.bad;id", 0),
                new MultiAudioEngine.Target("com.spotify.music", 999)
        );
        String batch = MultiAudioEngine.buildBatchSetScript(targets, true);
        check(batch.equals(
                "cmd appops set --user 0 org.telegram.messenger TAKE_AUDIO_FOCUS ignore && "
                        + "cmd appops set --user 999 com.spotify.music TAKE_AUDIO_FOCUS ignore && echo OK"),
                "batch deduplicated & sanitized");

        String adb = MultiAudioEngine.buildAdbCommandsText(targets, false);
        check(adb.equals(
                "adb shell cmd appops set --user 0 org.telegram.messenger TAKE_AUDIO_FOCUS default\n"
                        + "adb shell cmd appops set --user 999 com.spotify.music TAKE_AUDIO_FOCUS default"),
                "adb commands formatted");

        Set<String> parsed = MultiAudioEngine.parseQueryOpOutput(
                "org.telegram.messenger\n"
                        + "com.spotify.music: ignore\n"
                        + "No operations.\n"
                        + "Uid mode: foreground\n"
                        + "com.discord (10244)\n"
                        + "bad;line\n");
        check(parsed.size() == 3, "3 valid packages parsed");
        check(parsed.contains("org.telegram.messenger"), "telegram parsed");
        check(parsed.contains("com.spotify.music"), "spotify parsed");
        check(parsed.contains("com.discord"), "discord parsed");
        check(MultiAudioEngine.parseQueryOpOutput("No operations.\n").isEmpty(), "empty query-op");

        List<Integer> users = MultiAudioEngine.parseCloneUserIds(
                "Users:\n"
                        + "\tUserInfo{0:Owner:c13} running\n"
                        + "\tUserInfo{999:MultiApp:4001010} running\n");
        check(users.size() == 1 && users.get(0) == 999, "clone user 999 detected");
        check(MultiAudioEngine.parseCloneUserIds("UserInfo{0:Owner:c13}").isEmpty(), "only owner => no clones");

        Set<String> pmPkgs = MultiAudioEngine.parsePmPackages(
                "package:org.telegram.messenger\npackage:com.whatsapp\npackage:bad;hack\n");
        check(pmPkgs.size() == 2 && pmPkgs.contains("org.telegram.messenger") && pmPkgs.contains("com.whatsapp"),
                "pm packages parsed");

        check(MultiAudioEngine.isSuggestedAudioApp("org.telegram.messenger"), "telegram suggested");
        check(MultiAudioEngine.isSuggestedAudioApp("com.android.camera"), "camera suggested");
        check(!MultiAudioEngine.isSuggestedAudioApp("com.random.unknown"), "random not suggested");

        System.out.println("PASS " + checks + " multi-audio checks");
    }
}
