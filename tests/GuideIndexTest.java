package dev.reroute.app;

import java.nio.file.*;
import java.util.*;

public final class GuideIndexTest {
    public static void main(String[] args) throws Exception {
        Path doc = Path.of("docs/GUIDE.md");
        Path asset = Path.of("app/assets/docs/GUIDE.md");
        if (!Files.readString(asset).equals(Files.readString(doc))) throw new AssertionError("Asset out of sync");
        Map<String, GuideIndex.Article> byId = new LinkedHashMap<>();
        try (java.io.Reader reader = Files.newBufferedReader(doc)) {
            for (GuideIndex.Article a : GuideIndex.read(reader)) {
                if (a.id.isEmpty() || byId.put(a.id, a) != null) throw new AssertionError("Bad id " + a.id);
                if (a.lines.isEmpty()) throw new AssertionError(a.title);
            }
        }
        check(byId.get("first"), 0, "gemini");
        check(byId.get("badges"), 1, "numeric unread counters");
        check(byId.get("home-gestures"), 1, "infinite home loop");
        check(byId.get("home-gestures"), 1, "edge volume");
        check(byId.get("home-gestures"), 1, "side button");
        check(byId.get("home-gestures"), 1, "hide navigation pill");
        check(byId.get("home-gestures"), 1, "launcher animation");
        check(byId.get("home-gestures"), 1, "home long-press");
        check(byId.get("home-gestures"), 1, "cloned app label");
        check(byId.get("missing-badges"), 2, "Notification access");
        check(byId.get("wallet"), 2, "ColorOS Wallet");
        check(byId.get("power-window"), 2, "white frame");
        check(byId.get("jovi"), 2, "pop-up windows Jovi");
        check(byId.get("voice"), 0, "ONNX   Runtime");
        if (byId.get("first").match(GuideIndex.terms("xyzzy")) >= 0) throw new AssertionError("False match");
        if (GuideIndex.terms("...").length != 0) throw new AssertionError("Punctuation");
        System.out.println("Guide articles passed: " + byId.size());
    }

    private static void check(GuideIndex.Article a, int tab, String query) {
        String[] terms = GuideIndex.terms(query);
        int hit = a.match(terms);
        if (a.tab != tab || hit < 0 || a.snippet(hit, terms).isEmpty()) throw new AssertionError(query);
    }
}
