package dev.reroute.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.net.Uri;
import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Bundled offline icon packs (Aurora & Lumi Glass). Strictly local — zero external pack downloads. */
enum IconPack {
    AURORA("Aurora", "dev.reroute.pack.aurora", 1, 0, ""),
    LUMI("Lumi Glass", "dev.reroute.pack.lumi", 1, 0, "");

    final String name, packageId, sha, fileName, sizeLabel;
    final int version, size;

    IconPack(String name, String packageId, int version, int size, String sha) {
        this.name = name;
        this.packageId = packageId;
        this.version = version;
        this.size = size;
        this.sha = sha;
        String stem = packageId.endsWith(".lumi") ? "lumi" : "aurora";
        this.fileName = stem + ".apk";
        this.sizeLabel = "Bundled";
    }

    static IconPack byPackage(String value) {
        return LUMI.packageId.equals(value) ? LUMI : AURORA;
    }

    final class Catalog {
        final Resources res;
        final String pkg;
        final ArrayList<Integer> ids = new ArrayList<>();
        final Map<Integer, String> labels = new HashMap<>();
        final Map<Integer, String> terms = new HashMap<>();
        private final Map<String, Integer> components = new HashMap<>();
        private final Map<String, Integer> defaults = new HashMap<>();

        private Catalog(Resources resources, String packageName) throws Exception {
            res = resources;
            pkg = packageName;
            boolean preview = IconPack.this == LUMI && !full();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    res.getAssets().open("aurora_index.txt"), java.nio.charset.StandardCharsets.UTF_8))) {
                for (String line; (line = in.readLine()) != null; ) {
                    String[] parts = line.split("[|]", -1);
                    if (preview && ids.size() == 8) break;
                    int id = res.getIdentifier(preview ? parts[0].replace("aurora_", "lumi_") : parts[0], "drawable", pkg);
                    if (id == 0 || ids.contains(id)) throw new IOException("Missing icon: " + parts[0]);
                    ids.add(id);
                    labels.put(id, parts[1]);
                    terms.put(id, line.toLowerCase(Locale.ROOT).replace('_', ' '));
                    for (String alias : parts[2].split(" ")) {
                        if (!alias.isEmpty()) defaults.merge(alias, id, (first, next) -> first.equals(next) ? first : 0);
                    }
                }
            }
            try (XmlResourceParser xml = res.getXml(res.getIdentifier("appfilter", "xml", pkg))) {
                while (xml.next() != XmlResourceParser.END_DOCUMENT) {
                    if (xml.getEventType() != XmlResourceParser.START_TAG || !"item".equals(xml.getName())) continue;
                    String key = xml.getAttributeValue(null, "component");
                    String drawable = xml.getAttributeValue(null, "drawable");
                    if (preview) drawable = drawable.replace("aurora_", "lumi_");
                    int id = res.getIdentifier(drawable, "drawable", pkg);
                    if (key != null && id != 0) components.put(key, id);
                }
            }
        }

        boolean full() { return packageId.equals(pkg); }
        int match(ComponentName component) {
            Integer exact = components.get("ComponentInfo{" + component.flattenToString() + "}");
            return exact != null ? exact : defaults.getOrDefault(component.getPackageName(), 0);
        }
    }

    File local(Context context) {
        return new File(context.getFilesDir(), fileName);
    }

    Uri uri() {
        return new Uri.Builder().scheme("content").authority(UpdateFileProvider.AUTHORITY).appendPath(fileName).build();
    }

    boolean installed(Context c) {
        PackageManager pm = c.getPackageManager();
        try {
            return pm.getPackageInfo(packageId, 0).getLongVersionCode() >= version
                    && pm.checkSignatures(c.getPackageName(), packageId) == PackageManager.SIGNATURE_MATCH;
        } catch (PackageManager.NameNotFoundException | RuntimeException absent) {
            return false;
        }
    }

    Catalog open(Context c) {
        PackageManager pm = c.getPackageManager();
        try {
            if (installed(c)) return new Catalog(pm.getResourcesForApplication(packageId), packageId);
        } catch (Exception ignored) {}
        try {
            return new Catalog(c.getResources(), c.getPackageName());
        } catch (Exception failure) {
            throw new IllegalStateException("Missing bundled Aurora resources", failure);
        }
    }

    int progress() { return -1; }
    String error() { return null; }
    boolean ready(Context c) { return false; }

    Catalog openForWidget(Context c) {
        return open(c);
    }

    synchronized void start(Context context, boolean download) {
        // Offline bundled icons only — no external pack server.
    }

    synchronized boolean forget(Context context) {
        return true;
    }
}
