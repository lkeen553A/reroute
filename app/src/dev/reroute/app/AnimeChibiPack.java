package dev.reroute.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Built-in original 73 Anime artwork pack (48 Chibi everyday characters + 17 Mecha, Sky-Pirates & Heroes
 * + 8 corner-peeking mini chibi mascots) PLUS two offline-bundled native OriginOS/Android Icon Pack APKs:
 *   - dev.reroute.pack.chibi ("Anime Chibi")
 *   - dev.reroute.pack.heroes ("Anime Mecha & Pirates")
 */
final class AnimeChibiPack {
    static final String PACK_NAME = "Anime · 73";
    static final String PKG_CHIBI = "dev.reroute.pack.chibi";
    static final String PKG_HEROES = "dev.reroute.pack.heroes";
    static final int NATIVE_PACK_VERSION = 3;
    private static final String FILE_CHIBI = "anime_chibi.apk";
    private static final String FILE_HEROES = "anime_heroes.apk";

    static final int CAT_ALL = 0;
    static final int CAT_CHIBI = 1;
    static final int CAT_MECHA = 2;
    static final int CAT_PIRATES = 3;
    static final int CAT_MASCOTS = 4;
    static final String[] CAT_NAMES = {"All 73", "Chibi", "Mecha", "Pirates", "Mascots"};

    /** All 73 browsable original artworks: 48 everyday chibi + 6 sky-pirates + 9 mecha/pilots + 2 shinobi/spirit + 8 mascots. */
    static final int[] IDS = {
            // Wave 1: 24 core system & daily apps (indices 0..23)
            R.drawable.anime_phone,
            R.drawable.anime_camera,
            R.drawable.anime_gallery,
            R.drawable.anime_browser,
            R.drawable.anime_music,
            R.drawable.anime_messages,
            R.drawable.anime_settings,
            R.drawable.anime_calendar,
            R.drawable.anime_clock,
            R.drawable.anime_files,
            R.drawable.anime_mail,
            R.drawable.anime_store,
            R.drawable.anime_maps,
            R.drawable.anime_video,
            R.drawable.anime_contacts,
            R.drawable.anime_calculator,
            R.drawable.anime_notes,
            R.drawable.anime_weather,
            R.drawable.anime_chat,
            R.drawable.anime_ai,
            R.drawable.anime_shield,
            R.drawable.anime_game,
            R.drawable.anime_bank,
            R.drawable.anime_search,
            // Wave 2: 24 extended everyday & power-user categories (indices 24..47)
            R.drawable.anime_whatsapp,
            R.drawable.anime_social,
            R.drawable.anime_vpn,
            R.drawable.anime_translate,
            R.drawable.anime_smarthome,
            R.drawable.anime_delivery,
            R.drawable.anime_grocery,
            R.drawable.anime_parcel,
            R.drawable.anime_taxi,
            R.drawable.anime_wifi,
            R.drawable.anime_tv,
            R.drawable.anime_terminal,
            R.drawable.anime_battery,
            R.drawable.anime_watch,
            R.drawable.anime_books,
            R.drawable.anime_cloud,
            R.drawable.anime_qr,
            R.drawable.anime_invest,
            R.drawable.anime_health,
            R.drawable.anime_mobile,
            R.drawable.anime_stars,
            R.drawable.anime_mic,
            R.drawable.anime_videoedit,
            R.drawable.anime_2fa,
            // Wave 3a: 6 Sky-Pirates & Adventure Heroes (indices 48..53)
            R.drawable.anime_pirate_captain,
            R.drawable.anime_pirate_fencer,
            R.drawable.anime_pirate_sailor,
            R.drawable.anime_pirate_engineer,
            R.drawable.anime_pirate_mage,
            R.drawable.anime_pirate_otter,
            // Wave 3b: 9 SD Mecha & Space Pilots (indices 54..62)
            R.drawable.anime_mecha_cobalt,
            R.drawable.anime_mecha_emerald,
            R.drawable.anime_mecha_crimson_wing,
            R.drawable.anime_mecha_angel,
            R.drawable.anime_mecha_cyber,
            R.drawable.anime_mecha_pilot,
            R.drawable.anime_mecha_crimson,
            R.drawable.anime_mecha_pilotboy,
            R.drawable.anime_mecha_commander,
            // Wave 3c: 2 Shinobi & Guardian Spirit (indices 63..64)
            R.drawable.anime_shinobi_toad,
            R.drawable.anime_samurai_spiritdog,
            // 8 standalone chibi mascot portraits (indices 65..72)
            R.drawable.anime_peek_neko,
            R.drawable.anime_peek_fox,
            R.drawable.anime_peek_cyber,
            R.drawable.anime_peek_sakura,
            R.drawable.anime_peek_bunny,
            R.drawable.anime_peek_dragon,
            R.drawable.anime_peek_wolf,
            R.drawable.anime_peek_witch
    };

    static final String[] LABELS = {
            // Wave 1 (24)
            "Phone", "Camera", "Gallery", "Browser", "Music", "Messages",
            "Settings", "Calendar", "Clock", "Files", "Mail", "App Store",
            "Maps", "Video", "Contacts", "Calculator", "Notes", "Weather",
            "Chat", "AI Assistant", "Security", "Games", "Banking", "Search",
            // Wave 2 (24)
            "WhatsApp & Chat", "Social", "VPN & Proxy", "Translator", "Smart Home", "Food Delivery",
            "Groceries", "Parcels & Shopping", "Taxi & Rides", "Wi-Fi & Router", "TV & Cinema", "Terminal & Code",
            "Battery", "Smartwatch", "Books & PDF", "Cloud Drive", "QR Scanner", "Investments",
            "Health", "Mobile Carrier", "Space & Themes", "Voice & Mic", "Video Editor", "2FA & Keys",
            // Wave 3a: Sky-Pirates (6)
            "Pirate · Captain", "Pirate · Corsair", "Pirate · Sailor", "Pirate · Engineer", "Pirate · Ocean Mage", "Pirate · Otter",
            // Wave 3b: SD Mecha & Pilots (9)
            "Mecha · Samurai", "Mecha · Scout", "Mecha · Crimson Wing", "Mecha · Starlight Angel",
            "Mecha · Cyber Shield", "Mecha · Pilot", "Mecha · Crimson Ace", "Mecha · Space Pilot", "Mecha · Commander",
            // Wave 3c: Shinobi & Spirit (2)
            "Shinobi · Scroll", "Spirit · White Hound",
            // 8 Mascots
            "Mascot · Neko", "Mascot · Kitsune", "Mascot · Cyber", "Mascot · Sakura",
            "Mascot · Bunny", "Mascot · Dragon", "Mascot · Wolf", "Mascot · Witch"
    };

    private static final String[] KEYWORDS = {
            // Wave 1
            "phone dialer call neko",
            "camera photo gcam",
            "gallery photos album",
            "browser internet chrome firefox opera brave edge",
            "music audio player spotify sound",
            "messages sms chat",
            "settings system gear",
            "calendar date schedule",
            "clock alarm timer",
            "files manager explorer",
            "mail email gmail outlook",
            "store market play appstore",
            "maps navigation route waze",
            "video youtube player",
            "contacts people address",
            "calculator math",
            "notes keep memo",
            "weather forecast sun",
            "chat signal discord slack messenger",
            "ai assistant reroute gemini chatgpt gpt claude grok",
            "shield security imanager antivirus",
            "game games steam play",
            "bank wallet finance revolut paypal wise",
            "search google detective",
            // Wave 2
            "whatsapp viber chat messenger discord",
            "social instagram threads reddit photo hearts",
            "vpn proxy amnezia hiddify v2ray wireguard tailscale ninja",
            "translate translator language",
            "smart home iot mihome tuya home assistant",
            "food delivery bento burger ubereats",
            "grocery market shopping cart",
            "parcel amazon aliexpress delivery shopping",
            "taxi ride uber bolt grab train",
            "wifi router network speedtest",
            "tv cinema netflix plex remote movie",
            "terminal code shizuku termux adb macrodroid",
            "battery power aida64 accubattery",
            "watch smartwatch wearables galaxy wear garmin",
            "books pdf reader kindle office wps",
            "cloud drive disk immich sync",
            "qr barcode scanner nfc",
            "invest stocks crypto trading",
            "health heart fitness medical",
            "mobile carrier sim telecom",
            "stars astronomy stellarium theme wallpaper",
            "mic voice recorder audio suno",
            "video editor photo tiktok reels brush",
            "2fa otp authenticator key vault password",
            // Wave 3a: Sky-Pirates
            "pirate captain compass adventure",
            "pirate corsair fencer sword",
            "pirate sailor parrot",
            "pirate engineer steampunk wrench",
            "pirate ocean mage trident",
            "pirate otter treasure gold",
            // Wave 3b: SD Mecha
            "mecha robot samurai katana cobalt",
            "mecha robot emerald scout jetpack",
            "mecha robot crimson wing ace",
            "mecha robot angel starlight wings",
            "mecha robot cyber dark shield",
            "mecha pilot girl space helmet",
            "mecha robot crimson red space",
            "mecha pilot boy space suit",
            "mecha commander space fleet",
            // Wave 3c: Shinobi & Spirit
            "shinobi ninja toad scroll",
            "spirit dog guardian samurai fluffy",
            // 8 Mascots
            "neko cat girl mascot peek",
            "fox kitsune mascot peek",
            "cyber headphones mascot peek",
            "sakura pink girl mascot peek",
            "bunny rabbit girl mascot peek",
            "dragon girl mascot peek",
            "wolf boy mascot peek",
            "witch hat girl mascot peek"
    };

    static final int[] PEEK_IDS = {
            R.drawable.anime_peek_neko,
            R.drawable.anime_peek_fox,
            R.drawable.anime_peek_cyber,
            R.drawable.anime_peek_sakura,
            R.drawable.anime_peek_bunny,
            R.drawable.anime_peek_dragon,
            R.drawable.anime_peek_wolf,
            R.drawable.anime_peek_witch,
            R.drawable.anime_peek_otter,
            R.drawable.anime_peek_dog,
            R.drawable.anime_peek_captain,
            R.drawable.anime_peek_mage,
            R.drawable.anime_peek_mecha,
            R.drawable.anime_peek_angel,
            R.drawable.anime_peek_darkmecha,
            R.drawable.anime_peek_pilot,
            R.drawable.anime_peek_starmage,
            R.drawable.anime_peek_fairy,
            R.drawable.anime_peek_detective,
            R.drawable.anime_peek_pink,
            R.drawable.anime_peek_mint,
            R.drawable.anime_peek_music,
            R.drawable.anime_peek_catcal,
            R.drawable.anime_peek_knight
    };

    private static final Map<String, Integer> EXACT_PKG = new HashMap<>();

    static {
        // Strict 1-to-1 zero-duplicate assignment: each of our 65 unique anime characters maps
        // to ONE flagship app (or strictly mutually-exclusive OEM system counterparts).
        // All remaining apps automatically keep their unmistakable real brand icon inside an
        // anime circle + 1 of 24 unique corner-peeking chibi mascots!
        reg(R.drawable.anime_phone,
                "com.android.dialer", "com.google.android.dialer", "com.vivo.dialer",
                "com.samsung.android.dialer", "com.oplus.dialer", "com.coloros.dialer");
        reg(R.drawable.anime_camera,
                "com.android.camera", "com.android.camera2", "com.vivo.camera",
                "com.oplus.camera", "com.coloros.camera", "com.sec.android.app.camera");
        reg(R.drawable.anime_gallery,
                "com.vivo.gallery", "com.coloros.gallery3d", "com.android.gallery3d", "com.sec.android.gallery3d");
        reg(R.drawable.anime_music,
                "com.android.bbkmusic", "com.heytap.music", "com.sec.android.app.music");
        reg(R.drawable.anime_messages,
                "com.android.mms", "com.samsung.android.messaging");
        reg(R.drawable.anime_settings, "com.android.settings");
        reg(R.drawable.anime_calendar,
                "com.bbk.calendar", "com.coloros.calendar", "com.samsung.android.calendar", "com.google.android.calendar");
        reg(R.drawable.anime_clock,
                "com.android.BBKClock", "com.android.deskclock", "com.google.android.deskclock",
                "com.coloros.alarmclock", "com.sec.android.app.clockpackage");
        reg(R.drawable.anime_files,
                "com.android.filemanager", "com.coloros.filemanager", "com.sec.android.app.myfiles",
                "com.google.android.documentsui");
        reg(R.drawable.anime_calculator,
                "com.android.bbkcalculator", "com.google.android.calculator",
                "com.coloros.calculator", "com.sec.android.app.popupcalculator");
        reg(R.drawable.anime_notes,
                "com.android.notes", "com.vivo.notes", "com.coloros.note", "com.samsung.android.app.notes");
        reg(R.drawable.anime_weather,
                "com.vivo.weather", "com.coloros.weather2", "com.sec.android.daemonapp");
        reg(R.drawable.anime_shield,
                "com.iqoo.secure", "com.vivo.imanager", "com.coloros.phonemanager", "com.miui.securitycenter");
        reg(R.drawable.anime_mic, "com.android.bbksoundrecorder", "com.google.android.apps.recorder");
        reg(R.drawable.anime_health, "com.vivo.health");
        reg(R.drawable.anime_stars, "com.bbk.theme");
        reg(R.drawable.anime_game, "com.vivo.game", "com.oplus.games", "com.google.android.play.games");

        // Strictly 1-to-1 flagship third-party & Google apps (zero repeats!)
        reg(R.drawable.anime_browser, "com.android.chrome");
        reg(R.drawable.anime_pirate_captain, "org.mozilla.firefox");
        reg(R.drawable.anime_mail, "com.google.android.gm");
        reg(R.drawable.anime_store, "com.android.vending");
        reg(R.drawable.anime_samurai_spiritdog, "com.brave.browser");
        reg(R.drawable.anime_maps, "com.waze");
        reg(R.drawable.anime_pirate_fencer, "com.google.android.apps.maps");
        reg(R.drawable.anime_video, "com.google.android.youtube");
        reg(R.drawable.anime_tv, "com.netflix.mediaclient");
        reg(R.drawable.anime_mecha_crimson, "tv.twitch.android.app");
        reg(R.drawable.anime_chat, "org.thoughtcrime.securesms");
        reg(R.drawable.anime_whatsapp, "com.whatsapp");
        reg(R.drawable.anime_social, "com.instagram.android");
        reg(R.drawable.anime_ai, "dev.reroute.app");
        reg(R.drawable.anime_mecha_angel, "com.openai.chatgpt");
        reg(R.drawable.anime_mecha_cobalt, "com.google.android.apps.bard");
        reg(R.drawable.anime_mecha_commander, "ai.perplexity.app.android");
        reg(R.drawable.anime_mecha_crimson_wing, "ai.x.grok");
        reg(R.drawable.anime_search, "com.google.android.googlequicksearchbox");
        reg(R.drawable.anime_mecha_pilot, "com.google.android.apps.photos");
        reg(R.drawable.anime_mecha_pilotboy, "com.google.android.apps.docs");
        reg(R.drawable.anime_cloud, "com.google.android.apps.docs.editors.docs");
        reg(R.drawable.anime_pirate_mage, "com.spotify.music");
        reg(R.drawable.anime_translate, "com.google.android.apps.translate");
        reg(R.drawable.anime_shinobi_toad, "com.deepl.mobiletranslator");
        reg(R.drawable.anime_bank, "com.revolut.revolut");
        reg(R.drawable.anime_invest, "com.paypal.android.p2pmobile");
        reg(R.drawable.anime_vpn, "org.amnezia.vpn");
        reg(R.drawable.anime_mecha_cyber, "app.hiddify.com");
        reg(R.drawable.anime_mecha_emerald, "com.wireguard.android");
        reg(R.drawable.anime_smarthome, "com.xiaomi.smarthome");
        reg(R.drawable.anime_delivery, "com.ubercab.eats");
        reg(R.drawable.anime_grocery, "com.instacart.client");
        reg(R.drawable.anime_parcel, "com.amazon.mShop.android.shopping");
        reg(R.drawable.anime_pirate_otter, "com.alibaba.aliexpresshd");
        reg(R.drawable.anime_pirate_sailor, "com.reddit.frontpage");
        reg(R.drawable.anime_taxi, "com.ubercab");
        reg(R.drawable.anime_wifi, "com.discord");
        reg(R.drawable.anime_terminal, "com.termux");
        reg(R.drawable.anime_pirate_engineer, "moe.shizuku.privileged.api");
        reg(R.drawable.anime_battery, "com.digibites.accubattery");
        reg(R.drawable.anime_watch, "com.samsung.android.app.watchmanager");
        reg(R.drawable.anime_books, "com.amazon.kindle");
        reg(R.drawable.anime_qr, "qrcodescanner.barcodescanner.qrscanner.qrcodereader");
        reg(R.drawable.anime_mobile, "com.Slack");
        reg(R.drawable.anime_videoedit, "com.zhiliaoapp.musically");
        reg(R.drawable.anime_2fa, "com.google.android.apps.authenticator2");
    }

    private static void reg(int resId, String... pkgs) {
        for (String p : pkgs) EXACT_PKG.put(p, resId);
    }

    static int match(ComponentName cmp) {
        if (cmp == null) return 0;
        String pkg = cmp.getPackageName();
        String cls = cmp.getClassName() != null ? cmp.getClassName().toLowerCase(Locale.ROOT) : "";
        if ("com.android.contacts".equals(pkg)) {
            if (cls.contains("contactsentry") || cls.contains("people")) {
                return R.drawable.anime_contacts;
            }
            if (cls.contains("twelvekey") || cls.contains("dialer") || cls.contains("phone") || cls.contains("call")) {
                return R.drawable.anime_phone;
            }
            return R.drawable.anime_contacts;
        }
        if ("dev.reroute.app".equals(pkg) && cls.contains("screensearch")) {
            return 0;
        }
        Integer exact = EXACT_PKG.get(pkg);
        return exact != null ? exact : 0;
    }

    static int peekDrawableId(String pkg, boolean sakuraMode) {
        int hash = pkg != null ? (pkg.hashCode() & 0x7fffffff) : 0;
        int idx = (hash + (sakuraMode ? 3 : 0)) % PEEK_IDS.length;
        return PEEK_IDS[idx];
    }

    static List<Integer> idList() {
        return filterIds(CAT_ALL);
    }

    static List<Integer> filterIds(int category) {
        List<Integer> out = new ArrayList<>();
        int start = 0, end = IDS.length;
        if (category == CAT_CHIBI) { start = 0; end = 48; }
        else if (category == CAT_PIRATES) { start = 48; end = 54; }
        else if (category == CAT_MECHA) { start = 54; end = 65; }
        else if (category == CAT_MASCOTS) { start = 65; end = IDS.length; }
        for (int i = start; i < end && i < IDS.length; i++) out.add(IDS[i]);
        return out;
    }

    static Map<Integer, String> labelMap() {
        Map<Integer, String> map = new HashMap<>(IDS.length);
        for (int i = 0; i < IDS.length; i++) map.put(IDS[i], LABELS[i]);
        return map;
    }

    static Map<Integer, String> termMap() {
        Map<Integer, String> map = new HashMap<>(IDS.length);
        for (int i = 0; i < IDS.length; i++) map.put(IDS[i], KEYWORDS[i]);
        return map;
    }

    static String labelOf(int resId) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i] == resId) return LABELS[i];
        }
        return "";
    }

    /** Checks whether the latest version of our companion native OriginOS/Android Icon Pack APK is installed. */
    static boolean isNativePackInstalled(Context c, String pkg) {
        try {
            return c.getPackageManager().getPackageInfo(pkg, 0).getLongVersionCode() >= NATIVE_PACK_VERSION;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return false;
        }
    }

    static Uri installUri(boolean heroes) {
        return new Uri.Builder()
                .scheme("content")
                .authority(UpdateFileProvider.AUTHORITY)
                .appendPath(heroes ? FILE_HEROES : FILE_CHIBI)
                .build();
    }

    static File resolveInstallUri(Context c, Uri uri) {
        if (uri == null) return null;
        if (installUri(false).equals(uri)) return new File(c.getFilesDir(), FILE_CHIBI);
        if (installUri(true).equals(uri)) return new File(c.getFilesDir(), FILE_HEROES);
        return null;
    }

    /** Extracts the bundled native Icon Pack APK from assets/packs/ to filesDir for 1-tap Android install. */
    static Uri prepareInstallApk(Context c, boolean heroes) {
        String name = heroes ? FILE_HEROES : FILE_CHIBI;
        File out = new File(c.getFilesDir(), name);
        File tmp = new File(c.getFilesDir(), name + ".tmp");
        try (InputStream in = c.getAssets().open("packs/" + name);
             FileOutputStream fos = new FileOutputStream(tmp)) {
            byte[] buf = new byte[32768];
            for (int n; (n = in.read(buf)) != -1; ) fos.write(buf, 0, n);
            fos.getFD().sync();
            if (out.exists()) out.delete();
            if (!tmp.renameTo(out)) return null;
            return installUri(heroes);
        } catch (Throwable ignored) {
            tmp.delete();
            return null;
        }
    }
}
