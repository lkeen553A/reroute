package dev.reroute.app;

public class InstallerPolicyTest {
    private static void test(boolean expected, int sdk, int target, long old, long next,
                             String name, String previousInstaller, String owner) {
        if (expected != InstallerPolicy.supportsDirectUpdate(sdk, target, old, next, "reroute",
                name, previousInstaller, owner)) throw new AssertionError(sdk + " " + name + " " + target);
    }

    private static void require(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        int[] minimum = {29,29,30,31,33,34,35};
        for (int i=0; i<minimum.length; i++) {
            test(true, 31+i, minimum[i], 2, 3, "demo", "reroute", null);
            test(false, 31+i, minimum[i]-1, 2, 3, "demo", "reroute", null);
        }
        test(false,30,35,1,2,"demo","reroute",null);
        test(false,38,38,1,2,"demo","reroute",null);
        test(false,36,35,-1,2,"demo","reroute",null);
        test(false,36,35,2,2,"demo","reroute",null);
        test(false,36,35,4,2,"demo","reroute",null);
        test(false,36,35,1,2,"demo",null,null);
        test(false,36,35,1,2,"demo","other",null);
        test(false,36,35,1,2,"demo","reroute","other");
        test(true,36,35,1,2,"demo",null,"reroute");
        test(true,36,34,1,2,"reroute",null,null);
        test(false,37,34,1,2,"reroute",null,null);
        test(false,36,34,1,2,"reroute","reroute","other");

        // Default APK handler classification
        require(InstallerPolicy.classifyDefaultHandler("dev.reroute.app", "dev.reroute.app",
                "dev.reroute.app.ApkInstallActivity") == InstallerPolicy.DefaultState.IS_DEFAULT, "own default");
        require(InstallerPolicy.classifyDefaultHandler("dev.reroute.app", "android",
                "com.android.internal.app.ResolverActivity") == InstallerPolicy.DefaultState.CHOOSER, "android resolver");
        require(InstallerPolicy.classifyDefaultHandler("dev.reroute.app", null, null)
                == InstallerPolicy.DefaultState.CHOOSER, "null resolver");
        require(InstallerPolicy.classifyDefaultHandler("dev.reroute.app", "com.vivo.resolver",
                "com.vivo.resolver.ChooserActivity") == InstallerPolicy.DefaultState.CHOOSER, "oem chooser");
        require(InstallerPolicy.classifyDefaultHandler("dev.reroute.app", "com.google.android.packageinstaller",
                "com.android.packageinstaller.InstallStart") == InstallerPolicy.DefaultState.OTHER_DEFAULT, "google default");
        require(InstallerPolicy.classifyDefaultHandler("dev.reroute.app", "com.vivo.packageinstaller",
                "com.vivo.packageinstaller.InstallStart") == InstallerPolicy.DefaultState.OTHER_DEFAULT, "vivo default");

        // Install kind classification (prevents bogus REINSTALL wording)
        require(InstallerPolicy.classifyInstallKind(true, false, 0, 10) == InstallerPolicy.InstallKind.BLOCKED, "blocked");
        require(InstallerPolicy.classifyInstallKind(false, false, 0, 10) == InstallerPolicy.InstallKind.NEW_INSTALL, "new");
        require(InstallerPolicy.classifyInstallKind(false, true, 10, 10) == InstallerPolicy.InstallKind.ALREADY_INSTALLED, "already");
        require(InstallerPolicy.classifyInstallKind(false, true, 10, 11) == InstallerPolicy.InstallKind.UPDATE, "update");

        // Launch-from-history guard (prevents Recents relaunch into reinstall loop)
        require(InstallerPolicy.shouldIgnoreLaunchIntent(InstallerPolicy.FLAG_LAUNCHED_FROM_HISTORY, "android.intent.action.VIEW"), "from history");
        require(InstallerPolicy.shouldIgnoreLaunchIntent(0, "android.intent.action.MAIN"), "main launcher");
        require(!InstallerPolicy.shouldIgnoreLaunchIntent(0, "android.intent.action.VIEW"), "fresh view intent");

        System.out.println("39 installer policy checks passed");
    }
}
