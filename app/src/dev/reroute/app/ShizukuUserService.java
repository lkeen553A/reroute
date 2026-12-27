package dev.reroute.app;

import android.content.Context;
import android.os.RemoteException;
import android.os.ParcelFileDescriptor;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Privileged Shizuku UserService running in shell (UID 2000) process space.
 * Bound cleanly via Shizuku.bindUserService() instead of deprecated IShizukuService.newProcess().
 */
public class ShizukuUserService extends IShizukuShellBridge.Stub {

    public ShizukuUserService() {
    }

    public ShizukuUserService(Context context) {
    }

    @Override
    public ShizukuHelper.ExecResult execShell(String command) throws RemoteException {
        ShizukuHelper.ExecResult res = new ShizukuHelper.ExecResult();
        if (command == null || command.trim().isEmpty()) {
            res.exitCode = -1;
            res.stderr = "Empty shell command";
            return res;
        }
        Process proc = null;
        try {
            proc = new ProcessBuilder("sh", "-c", command).start();
            final StringBuilder outSb = new StringBuilder();
            final StringBuilder errSb = new StringBuilder();
            final Process pRef = proc;

            Thread tOut = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (BufferedReader r = new BufferedReader(
                            new InputStreamReader(pRef.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            outSb.append(line).append('\n');
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
            Thread tErr = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (BufferedReader r = new BufferedReader(
                            new InputStreamReader(pRef.getErrorStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            errSb.append(line).append('\n');
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
            tOut.start();
            tErr.start();

            boolean finished = proc.waitFor(12, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                res.exitCode = -10;
                res.stderr = "Timeout executing shell command";
            } else {
                res.exitCode = proc.exitValue();
            }
            tOut.join(2500);
            tErr.join(2500);
            res.stdout = outSb.toString().trim();
            res.stderr = errSb.toString().trim();
            return res;
        } catch (Throwable t) {
            res.exitCode = -5;
            res.stderr = t.getClass().getSimpleName() + ": " + t.getMessage();
            return res;
        } finally {
            if (proc != null) {
                try {
                    proc.destroy();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** Use only private, already confirmed descriptors. No URI, filename or shell text from the sender. */
    @Override public String installApk(ParcelFileDescriptor file) {
        return installSet(new ParcelFileDescriptor[]{file});
    }

    @Override public String installSet(ParcelFileDescriptor[] files) {
        if (files == null) return "No APK files provided.";
        String session = null;
        try {
            if (files.length == 0 || files.length > InstallerArchive.MAX_PARTS) return "Invalid APK bundle.";
            long total = 0;
            for (ParcelFileDescriptor file : files) {
                if (file == null || file.getStatSize() <= 0 || file.getStatSize() > InstallerArchive.MAX_BYTES - total)
                    return "Invalid APK file size.";
                total += file.getStatSize();
            }
            if (files.length == 1) {
                installSingleWithAttribution(files[0], total);
            } else {
                String created = createSessionWithAttribution(total);
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[([0-9]+)\\]").matcher(created);
                if (!m.find()) return "Android did not return a session ID.";
                session = m.group(1);
                for (int i=0; i<files.length; i++) {
                    runInstall(files[i], "install-write", "-S", Long.toString(files[i].getStatSize()),
                            session, "part" + i + ".apk", "-");
                }
                runInstall(null, "install-commit", session);
                session = null;
            }
            return "";
        } catch (Exception e) {
            return e.getMessage() == null ? "Could not install package." : e.getMessage();
        } finally {
            if (session != null) try { runInstall(null, "install-abandon", session); } catch (Exception ignored) {}
            for (ParcelFileDescriptor fd : files) if (fd != null) try { fd.close(); } catch (Exception ignored) {}
        }
    }

    private static void installSingleWithAttribution(ParcelFileDescriptor file, long total) throws Exception {
        // Retain dev.reroute.app installer ownership on Android 14+ when ROM allows -i; fall back cleanly if rejected.
        try {
            ParcelFileDescriptor dup = file.dup();
            try {
                runInstall(dup, "install", "--user", "current", "-r", "-i", "dev.reroute.app", "-S", Long.toString(total));
                return;
            } finally {
                try { dup.close(); } catch (Exception ignored) {}
            }
        } catch (Exception first) {
            String msg = first.getMessage() == null ? "" : first.getMessage();
            if (msg.contains("INSTALL_FAILED_") || msg.contains("INSTALL_PARSE_FAILED")) throw first;
            runInstall(file, "install", "--user", "current", "-r", "-S", Long.toString(total));
        }
    }

    private static String createSessionWithAttribution(long total) throws Exception {
        try {
            return runInstall(null, "install-create", "--user", "current", "-r", "-i", "dev.reroute.app", "-S", Long.toString(total));
        } catch (Exception first) {
            return runInstall(null, "install-create", "--user", "current", "-r", "-S", Long.toString(total));
        }
    }

    private static String runInstall(ParcelFileDescriptor file, String... args) throws Exception {
        java.util.List<String> command = new java.util.ArrayList<>();
        command.add("/system/bin/cmd");
        command.add("package");
        java.util.Collections.addAll(command, args);
        Process child = new ProcessBuilder(command).redirectErrorStream(true).start();
        try {
            StringBuffer output = new StringBuffer();
            Thread drain = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8))) {
                    for (String line; (line = r.readLine()) != null;) {
                        if (output.length() < 4096) output.append(line).append('\n');
                    }
                } catch (Exception ignored) {}
            });
            drain.start();
            long expected = file == null ? 0 : file.getStatSize();
            java.util.concurrent.FutureTask<Long> sender = new java.util.concurrent.FutureTask<>(() -> {
                long written = 0;
                try (OutputStream out = child.getOutputStream()) {
                    if (file != null) try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(file)) {
                        byte[] bytes = new byte[131072];
                        for (int n; (n = in.read(bytes)) != -1;) {
                            out.write(bytes, 0, n);
                            written += n;
                        }
                    }
                }
                return written;
            });
            new Thread(sender, "Reroute InstallerStream").start();
            if (!child.waitFor(150, TimeUnit.SECONDS)) throw new java.io.IOException("Installation timed out. Check the app drawer to verify.");
            drain.join(2000L);
            String result = output.toString().trim();
            if (child.exitValue() != 0 || !result.contains("Success") || result.contains("Failure [")) {
                throw new java.io.IOException(result.isEmpty() ? "Android rejected the installation." : result);
            }
            if (sender.get(3, TimeUnit.SECONDS) != expected) throw new java.io.IOException("Incomplete package transfer.");
            return result;
        } finally {
            if (child.isAlive()) child.destroyForcibly();
        }
    }

    @Override public void destroy() {
        System.exit(0);
    }
}
