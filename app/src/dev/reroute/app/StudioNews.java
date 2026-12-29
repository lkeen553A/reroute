package dev.reroute.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bundled local release notes & tips feed. Strictly allowlisted in-app actions only. */
final class StudioNews {
    enum Action { accessibility, badges, gestures, guide, github, telegram, support, none }

    static final class Story {
        final LocalDate date;
        final Action action;
        final String title, body;

        Story(JSONObject item, boolean ignoredEnglish) throws JSONException {
            date = LocalDate.parse(item.getString("date"));
            String target = item.getString("action");
            action = Action.valueOf(target);
            JSONArray en = item.getJSONArray("en");
            title = text(en, 0, 68);
            body = text(en, 1, 600);
        }

        private static String text(JSONArray pair, int index, int limit) throws JSONException {
            if (pair.length() != 2 || !(pair.get(index) instanceof String)) throw new IllegalArgumentException();
            String value = pair.getString(index).trim();
            if (value.isEmpty() || value.length() > limit) throw new IllegalArgumentException();
            return value;
        }
    }

    private static final String CACHE = "issue", READ = "read_revision";
    private static final int LIMIT = 16384;
    private static volatile String bundled;
    final long revision;
    final List<Story> stories;

    private StudioNews(JSONObject obj, boolean english) throws JSONException {
        Object version = obj.get("revision");
        if (!(version instanceof Integer || version instanceof Long)) throw new IllegalArgumentException();
        revision = obj.getLong("revision");
        JSONArray items = obj.getJSONArray("items");
        if (revision < 1 || revision > 9999999999L || items.length() < 1 || items.length() > 8) {
            throw new IllegalArgumentException();
        }
        List<Story> parsed = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) parsed.add(new Story(items.getJSONObject(i), english));
        stories = Collections.unmodifiableList(parsed);
    }

    static StudioNews parse(String raw, boolean english) {
        if (raw == null || raw.length() > LIMIT) return null;
        try {
            return new StudioNews(new JSONObject(raw), english);
        } catch (JSONException | RuntimeException invalid) {
            return null;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("reroute_news", Context.MODE_PRIVATE);
    }

    static StudioNews newer(StudioNews base, StudioNews candidate) {
        return candidate != null && (base == null || candidate.revision > base.revision) ? candidate : base;
    }

    static StudioNews load(Context context, boolean english) {
        if (bundled == null) {
            try (InputStream in = context.getAssets().open("studio-news.json")) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[2048];
                int n;
                while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
                bundled = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
            } catch (IOException ignored) {}
        }
        return newer(parse(bundled, true), parse(prefs(context).getString(CACHE, null), true));
    }

    static void accept(Context context, JSONObject payload) {
        if (payload == null) return;
        try {
            String raw = payload.toString();
            StudioNews incoming = parse(raw, true);
            if (incoming != null && newer(load(context, true), incoming) == incoming) {
                prefs(context).edit().putString(CACHE, raw).apply();
            }
        } catch (RuntimeException ignored) {}
    }

    boolean unread(Context context) { return revision > prefs(context).getLong(READ, 0); }

    void markRead(Context context) {
        if (unread(context)) prefs(context).edit().putLong(READ, revision).apply();
    }
}
