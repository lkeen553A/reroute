package dev.reroute.app;

/** Foreground, user-selected updates & default installer policy. Android remains the final authority. */
final class InstallerPolicy {
    static final int FLAG_LAUNCHED_FROM_HISTORY = 0x00100000;

    enum DefaultState { IS_DEFAULT, CHOOSER, OTHER_DEFAULT }

    enum InstallKind { BLOCKED, NEW_INSTALL, UPDATE, ALREADY_INSTALLED }

    private InstallerPolicy() {}

    // https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams#setRequireUserAction(int)
    static boolean supportsDirectUpdate(int sdk, int target, long oldCode, long newCode,
                                        String installer, String targetPackage, String previousInstaller,
                                        String updateOwner) {
        if (installer == null || targetPackage == null || oldCode < 0 || newCode <= oldCode) return false;
        int minimum;
        switch (sdk) {
            case 31: case 32: minimum = 29; break;
            case 33: minimum = 30; break;
            case 34: minimum = 31; break;
            case 35: minimum = 33; break;
            case 36: minimum = 34; break;
            case 37: minimum = 35; break;
            default: return false;
        }
        if (target < minimum) return false;
        if (updateOwner != null && !installer.equals(updateOwner)) return false;
        return installer.equals(targetPackage) || installer.equals(previousInstaller) || installer.equals(updateOwner);
    }

    static DefaultState classifyDefaultHandler(String ownPackage, String resolvedPackage, String resolvedActivity) {
        if (ownPackage != null && ownPackage.equals(resolvedPackage)) return DefaultState.IS_DEFAULT;
        if (resolvedPackage == null || resolvedPackage.isEmpty() || "android".equals(resolvedPackage)) {
            return DefaultState.CHOOSER;
        }
        if (resolvedActivity != null) {
            String lower = resolvedActivity.toLowerCase(java.util.Locale.US);
            if (lower.contains("resolveractivity") || lower.contains("chooseractivity")) {
                return DefaultState.CHOOSER;
            }
        }
        return DefaultState.OTHER_DEFAULT;
    }

    static InstallKind classifyInstallKind(boolean blocked, boolean hasInstalled, long installedCode, long incomingCode) {
        if (blocked) return InstallKind.BLOCKED;
        if (!hasInstalled) return InstallKind.NEW_INSTALL;
        if (incomingCode == installedCode) return InstallKind.ALREADY_INSTALLED;
        return InstallKind.UPDATE;
    }

    static boolean shouldIgnoreLaunchIntent(int flags, String action) {
        if ((flags & FLAG_LAUNCHED_FROM_HISTORY) != 0) return true;
        return "android.intent.action.MAIN".equals(action);
    }
}
