package dev.reroute.app;

import java.nio.file.Files;
import java.nio.file.Path;
import org.json.JSONObject;
import org.json.JSONArray;

public final class StudioNewsTest {
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    public static void main(String[] args) throws Exception {
        String raw = Files.readString(Path.of("app/assets/studio-news.json"));
        StudioNews current = StudioNews.parse(raw, true);
        StudioNews same = StudioNews.parse(raw, false);
        check(current != null && same != null && current.stories.size() == same.stories.size(), "bundled issue");
        check(current.revision == same.revision, "shared read state");
        JSONObject obj = new JSONObject(raw);
        JSONObject story = obj.getJSONArray("items").getJSONObject(0);
        check(StudioNews.newer(current, null) == current, "offline");
        check(StudioNews.newer(current, StudioNews.parse(obj.toString(), true)) == current, "same revision");
        obj.put("revision", current.revision + 1);
        StudioNews next = StudioNews.parse(obj.toString(), true);
        check(next != null && StudioNews.newer(current, next) == next, "new bulletin");
        check(StudioNews.newer(next, current) == next, "stale OTA");
        check(StudioNews.newer(null, current) == current, "missing asset");
        story.put("action", "https://example.com");
        check(StudioNews.parse(obj.toString(), true) == null, "reject external commands");
        story.put("action", "none");
        story.getJSONArray("en").put(1, "x".repeat(601));
        check(StudioNews.parse(obj.toString(), true) == null, "oversize body");
        story.remove("en");
        check(StudioNews.parse(obj.toString(), true) == null, "missing English text");
        for (String invalid : new String[]{null, "", "{", "{}", "x".repeat(16385),
                obj.put("items", new JSONArray()).toString(), raw.replaceFirst("[0-9]{4}-[0-9]{2}-[0-9]{2}", "2026-02-31")}) {
            check(StudioNews.parse(invalid, true) == null, "invalid feed");
        }
        System.out.println("PASS English content, revisions, validation and malformed news");
    }
}
