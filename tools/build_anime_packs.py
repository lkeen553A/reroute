import os
import re
import shutil
import subprocess
import xml.etree.ElementTree as ET
from collections import defaultdict
from PIL import Image

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAWABLES_DIR = os.path.join(REPO, "app", "res", "drawable-nodpi")
APP_APPFILTER = os.path.join(REPO, "app", "assets", "appfilter.xml")
VIVO_ACTS_REPO = os.path.join(REPO, "tools", "vivo_activities.txt")
OUT_ASSETS_PACKS = os.path.join(REPO, "app", "assets", "packs")
BUILD_TMP = os.path.join(REPO, "build", "anime_packs_tmp")

BUILD_TOOLS = os.path.join(os.environ["LOCALAPPDATA"], "Android", "Sdk", "build-tools", "35.0.0")
ANDROID_JAR = os.path.join(os.environ["LOCALAPPDATA"], "Android", "Sdk", "platforms", "android-34", "android.jar")
JAVA_BIN = r"C:\Program Files\Android\Android Studio\jbr\bin"
OPENPACK_JAVA = os.path.join(REPO, "tools", "OpenPack.java")
SIGNING_PROPS = os.path.join(REPO, "signing.properties")


def load_signing_config():
    props = {}
    if os.path.isfile(SIGNING_PROPS):
        with open(SIGNING_PROPS, encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if not line or line.startswith("#") or "=" not in line:
                    continue
                k, v = line.split("=", 1)
                props[k.strip()] = v.strip()
    store_file = props.get("storeFile", "")
    if store_file and not os.path.isabs(store_file):
        store_file = os.path.join(REPO, store_file)
    if not store_file or not os.path.isfile(store_file):
        raise RuntimeError(f"Release keystore not found via {SIGNING_PROPS}")
    return (
        store_file,
        props.get("keyAlias", "reroute"),
        props.get("storePassword", ""),
        props.get("keyPassword", props.get("storePassword", "")),
    )


# STRICT 1-TO-1 ZERO-DUPLICATE MAPPING FOR PACK 1 ("Anime Chibi")
PKG_TO_UNIQUE_CHIBI = {
    "com.android.dialer": "anime_phone",
    "com.google.android.dialer": "anime_phone",
    "com.vivo.dialer": "anime_phone",
    "com.samsung.android.dialer": "anime_phone",
    "com.oplus.dialer": "anime_phone",
    "com.coloros.dialer": "anime_phone",

    "com.android.camera": "anime_camera",
    "com.android.camera2": "anime_camera",
    "com.vivo.camera": "anime_camera",
    "com.oplus.camera": "anime_camera",
    "com.coloros.camera": "anime_camera",
    "com.sec.android.app.camera": "anime_camera",

    "com.vivo.gallery": "anime_gallery",
    "com.coloros.gallery3d": "anime_gallery",
    "com.android.gallery3d": "anime_gallery",
    "com.sec.android.gallery3d": "anime_gallery",

    "com.android.bbkmusic": "anime_music",
    "com.heytap.music": "anime_music",
    "com.sec.android.app.music": "anime_music",

    "com.android.mms": "anime_messages",
    "com.samsung.android.messaging": "anime_messages",

    "com.android.settings": "anime_settings",

    "com.bbk.calendar": "anime_calendar",
    "com.coloros.calendar": "anime_calendar",
    "com.samsung.android.calendar": "anime_calendar",
    "com.google.android.calendar": "anime_calendar",

    "com.android.BBKClock": "anime_clock",
    "com.android.deskclock": "anime_clock",
    "com.google.android.deskclock": "anime_clock",
    "com.coloros.alarmclock": "anime_clock",
    "com.sec.android.app.clockpackage": "anime_clock",

    "com.android.filemanager": "anime_files",
    "com.coloros.filemanager": "anime_files",
    "com.sec.android.app.myfiles": "anime_files",
    "com.google.android.documentsui": "anime_files",

    "com.android.bbkcalculator": "anime_calculator",
    "com.google.android.calculator": "anime_calculator",
    "com.coloros.calculator": "anime_calculator",
    "com.sec.android.app.popupcalculator": "anime_calculator",

    "com.android.notes": "anime_notes",
    "com.vivo.notes": "anime_notes",
    "com.coloros.note": "anime_notes",
    "com.samsung.android.app.notes": "anime_notes",

    "com.vivo.weather": "anime_weather",
    "com.coloros.weather2": "anime_weather",
    "com.sec.android.daemonapp": "anime_weather",

    "com.iqoo.secure": "anime_shield",
    "com.vivo.imanager": "anime_shield",
    "com.coloros.phonemanager": "anime_shield",
    "com.miui.securitycenter": "anime_shield",

    "com.android.bbksoundrecorder": "anime_mic",
    "com.google.android.apps.recorder": "anime_mic",

    "com.vivo.health": "anime_health",
    "com.bbk.theme": "anime_stars",
    "com.vivo.game": "anime_game",
    "com.oplus.games": "anime_game",
    "com.google.android.play.games": "anime_game",

    # International flagship third-party & Google apps
    "com.android.chrome": "anime_browser",
    "org.mozilla.firefox": "anime_pirate_captain",
    "com.google.android.gm": "anime_mail",
    "com.android.vending": "anime_store",
    "com.brave.browser": "anime_samurai_spiritdog",
    "com.waze": "anime_maps",
    "com.google.android.apps.maps": "anime_pirate_fencer",
    "com.google.android.youtube": "anime_video",
    "com.netflix.mediaclient": "anime_tv",
    "tv.twitch.android.app": "anime_mecha_crimson",
    "org.thoughtcrime.securesms": "anime_chat",
    "com.whatsapp": "anime_whatsapp",
    "com.instagram.android": "anime_social",
    "dev.reroute.app": "anime_ai",
    "com.openai.chatgpt": "anime_mecha_angel",
    "com.google.android.apps.bard": "anime_mecha_cobalt",
    "ai.perplexity.app.android": "anime_mecha_commander",
    "ai.x.grok": "anime_mecha_crimson_wing",
    "com.google.android.googlequicksearchbox": "anime_search",
    "com.google.android.apps.photos": "anime_mecha_pilot",
    "com.google.android.apps.docs": "anime_mecha_pilotboy",
    "com.google.android.apps.docs.editors.docs": "anime_cloud",
    "com.spotify.music": "anime_pirate_mage",
    "com.google.android.apps.translate": "anime_translate",
    "com.deepl.mobiletranslator": "anime_shinobi_toad",
    "com.revolut.revolut": "anime_bank",
    "com.paypal.android.p2pmobile": "anime_invest",
    "org.amnezia.vpn": "anime_vpn",
    "app.hiddify.com": "anime_mecha_cyber",
    "com.wireguard.android": "anime_mecha_emerald",
    "com.xiaomi.smarthome": "anime_smarthome",
    "com.ubercab.eats": "anime_delivery",
    "com.instacart.client": "anime_grocery",
    "com.amazon.mShop.android.shopping": "anime_parcel",
    "com.alibaba.aliexpresshd": "anime_pirate_otter",
    "com.reddit.frontpage": "anime_pirate_sailor",
    "com.ubercab": "anime_taxi",
    "com.discord": "anime_wifi",
    "com.termux": "anime_terminal",
    "moe.shizuku.privileged.api": "anime_pirate_engineer",
    "com.digibites.accubattery": "anime_battery",
    "com.samsung.android.app.watchmanager": "anime_watch",
    "com.amazon.kindle": "anime_books",
    "qrcodescanner.barcodescanner.qrscanner.qrcodereader": "anime_qr",
    "com.Slack": "anime_mobile",
    "com.zhiliaoapp.musically": "anime_videoedit",
    "com.google.android.apps.authenticator2": "anime_2fa",
}

# STRICT 1-TO-1 ZERO-DUPLICATE MAPPING FOR PACK 2 ("Anime Mecha & Pirates")
PKG_TO_UNIQUE_HEROES = {
    "com.android.contacts": "anime_mecha_pilot",
    "com.google.android.dialer": "anime_mecha_pilot",
    "com.vivo.dialer": "anime_mecha_pilot",
    "com.samsung.android.dialer": "anime_mecha_pilot",
    "com.oplus.dialer": "anime_mecha_pilot",
    "com.coloros.dialer": "anime_mecha_pilot",
    "com.android.camera": "anime_mecha_cobalt",
    "com.android.camera2": "anime_mecha_cobalt",
    "com.vivo.camera": "anime_mecha_cobalt",
    "com.oplus.camera": "anime_mecha_cobalt",
    "com.coloros.camera": "anime_mecha_cobalt",
    "com.sec.android.app.camera": "anime_mecha_cobalt",
    "com.android.chrome": "anime_pirate_captain",
    "com.android.filemanager": "anime_pirate_fencer",
    "com.coloros.filemanager": "anime_pirate_fencer",
    "com.sec.android.app.myfiles": "anime_pirate_fencer",
    "com.google.android.documentsui": "anime_pirate_fencer",
    "com.android.mms": "anime_pirate_sailor",
    "com.samsung.android.messaging": "anime_pirate_sailor",
    "com.android.settings": "anime_pirate_engineer",
    "com.vivo.gallery": "anime_pirate_mage",
    "com.coloros.gallery3d": "anime_pirate_mage",
    "com.android.gallery3d": "anime_pirate_mage",
    "com.sec.android.gallery3d": "anime_pirate_mage",
    "com.android.vending": "anime_pirate_otter",
    "dev.reroute.app": "anime_mecha_angel",
    "org.thoughtcrime.securesms": "anime_mecha_emerald",
    "com.google.android.youtube": "anime_mecha_crimson_wing",
    "org.amnezia.vpn": "anime_mecha_cyber",
    "com.whatsapp": "anime_whatsapp",
    "com.netflix.mediaclient": "anime_mecha_crimson",
    "com.google.android.apps.maps": "anime_mecha_pilotboy",
    "com.google.android.googlequicksearchbox": "anime_mecha_commander",
    "com.google.android.apps.translate": "anime_shinobi_toad",
    "com.vivo.weather": "anime_samurai_spiritdog",
    "com.google.android.apps.weather": "anime_samurai_spiritdog",
    "com.coloros.weather2": "anime_samurai_spiritdog",
    "com.sec.android.daemonapp": "anime_samurai_spiritdog",

    "com.android.bbkmusic": "anime_music",
    "com.heytap.music": "anime_music",
    "com.sec.android.app.music": "anime_music",
    "com.bbk.calendar": "anime_calendar",
    "com.coloros.calendar": "anime_calendar",
    "com.samsung.android.calendar": "anime_calendar",
    "com.google.android.calendar": "anime_calendar",
    "com.android.BBKClock": "anime_clock",
    "com.android.deskclock": "anime_clock",
    "com.google.android.deskclock": "anime_clock",
    "com.coloros.alarmclock": "anime_clock",
    "com.sec.android.app.clockpackage": "anime_clock",
    "com.android.bbkcalculator": "anime_calculator",
    "com.google.android.calculator": "anime_calculator",
    "com.coloros.calculator": "anime_calculator",
    "com.sec.android.app.popupcalculator": "anime_calculator",
    "cn.wps.moffice_eng": "anime_notes",
    "com.vivo.notes": "anime_notes",
    "com.coloros.note": "anime_notes",
    "com.samsung.android.app.notes": "anime_notes",
    "com.iqoo.secure": "anime_shield",
    "com.vivo.imanager": "anime_shield",
    "com.coloros.phonemanager": "anime_shield",
    "com.miui.securitycenter": "anime_shield",
    "com.android.bbksoundrecorder": "anime_mic",
    "com.google.android.apps.recorder": "anime_mic",
    "com.vivo.health": "anime_health",
    "com.bbk.theme": "anime_stars",
    "com.google.android.play.games": "anime_game",
    "org.mozilla.firefox": "anime_browser",
    "com.google.android.gm": "anime_mail",
    "com.brave.browser": "anime_store",
    "com.waze": "anime_maps",
    "tv.twitch.android.app": "anime_tv",
    "com.zhiliaoapp.musically": "anime_video",
    "com.discord": "anime_chat",
    "com.instagram.android": "anime_social",
    "com.anthropic.claude": "anime_ai",
    "com.openai.chatgpt": "anime_search",
    "com.google.android.apps.bard": "anime_translate",
    "ai.perplexity.app.android": "anime_phone",
    "ai.x.grok": "anime_camera",
    "com.google.android.apps.photos": "anime_gallery",
    "com.google.android.apps.docs": "anime_files",
    "com.google.android.apps.docs.editors.docs": "anime_cloud",
    "com.spotify.music": "anime_videoedit",
    "com.deepl.mobiletranslator": "anime_settings",
    "com.revolut.revolut": "anime_bank",
    "com.paypal.android.p2pmobile": "anime_invest",
    "app.hiddify.com": "anime_vpn",
    "com.xiaomi.smarthome": "anime_smarthome",
    "com.ubercab.eats": "anime_delivery",
    "com.instacart.client": "anime_grocery",
    "com.amazon.mShop.android.shopping": "anime_parcel",
    "com.alibaba.aliexpresshd": "anime_weather",
    "com.reddit.frontpage": "anime_messages",
    "com.ubercab": "anime_taxi",
    "com.Slack": "anime_wifi",
    "com.termux": "anime_terminal",
    "moe.shizuku.privileged.api": "anime_contacts",
    "com.digibites.accubattery": "anime_battery",
    "com.samsung.android.app.watchmanager": "anime_watch",
    "com.amazon.kindle": "anime_books",
    "qrcodescanner.barcodescanner.qrscanner.qrcodereader": "anime_qr",
    "com.wireguard.android": "anime_mobile",
    "com.google.android.apps.authenticator2": "anime_2fa",
}

PEEK_24 = [
    "anime_peek_neko", "anime_peek_fox", "anime_peek_cyber", "anime_peek_sakura",
    "anime_peek_bunny", "anime_peek_dragon", "anime_peek_wolf", "anime_peek_witch",
    "anime_peek_otter", "anime_peek_dog", "anime_peek_captain", "anime_peek_mage",
    "anime_peek_mecha", "anime_peek_angel", "anime_peek_darkmecha", "anime_peek_pilot",
    "anime_peek_starmage", "anime_peek_fairy", "anime_peek_detective", "anime_peek_pink",
    "anime_peek_mint", "anime_peek_music", "anime_peek_catcal", "anime_peek_knight",
]


def match_component(pkg: str, cls: str, hero_mode: bool) -> str:
    low_cls = cls.lower()
    if pkg == "com.android.contacts":
        if "contactsentry" in low_cls or "people" in low_cls:
            return "" if hero_mode else "anime_contacts"
        if any(k in low_cls for k in ("twelvekey", "dialer", "phone", "call")):
            return "anime_mecha_pilot" if hero_mode else "anime_phone"
        return "" if hero_mode else "anime_contacts"
    if pkg == "dev.reroute.app":
        if "ScreenSearch" in cls:
            return ""
    table = PKG_TO_UNIQUE_HEROES if hero_mode else PKG_TO_UNIQUE_CHIBI
    return table.get(pkg, "")


def _build_squircle_alpha(size: int, inset: float = 0.0, power: float = 4.25, inside_val: int = 255, outside_val: int = 0) -> Image.Image:
    half = size / 2.0 - inset
    cx = (size - 1) / 2.0
    edge = 1.2 / max(1.0, half)
    q = size // 2
    buf = bytearray(size * size)
    ax_list = [(abs(i - cx) / max(1.0, half)) ** power for i in range(q)]
    inv_p = 1.0 / power
    for y in range(q):
        ay = ax_list[y]
        row_top = y * size
        row_bot = (size - 1 - y) * size
        for x in range(q):
            d = (ax_list[x] + ay) ** inv_p
            t = (1.0 + edge * 0.5 - d) / edge
            if t < 0.0:
                t = 0.0
            elif t > 1.0:
                t = 1.0
            val = int(round(outside_val + (inside_val - outside_val) * t))
            rx = size - 1 - x
            buf[row_top + x] = val
            buf[row_top + rx] = val
            buf[row_bot + x] = val
            buf[row_bot + rx] = val
    return Image.frombytes("L", (size, size), bytes(buf))


def generate_originos_overlays(res_drawable_dir: str):
    size = 320
    alpha_back = _build_squircle_alpha(size, inset=0.0, inside_val=240, outside_val=0)
    alpha_inner = _build_squircle_alpha(size, inset=3.0, inside_val=255, outside_val=0)
    ab_bytes = alpha_back.tobytes()
    ai_bytes = alpha_inner.tobytes()
    back_rgba = bytearray(size * size * 4)
    for y in range(size):
        t = y / max(1, size - 1)
        br = int(round(20 - 6 * t))
        bg = int(round(30 - 10 * t))
        bb = int(round(34 - 12 * t))
        row_off = y * size
        for x in range(size):
            i = row_off + x
            a = ab_bytes[i]
            rim = max(0, a - ai_bytes[i])
            o = i * 4
            back_rgba[o] = min(255, br + int(rim * 0.25))
            back_rgba[o + 1] = min(255, bg + int(rim * 0.45))
            back_rgba[o + 2] = min(255, bb + int(rim * 0.40))
            back_rgba[o + 3] = a
    back = Image.frombytes("RGBA", (size, size), bytes(back_rgba))
    back.save(os.path.join(res_drawable_dir, "anime_frame_back.png"), format="PNG", optimize=True)

    alpha_mask = _build_squircle_alpha(size, inset=0.0, inside_val=0, outside_val=255)
    mask = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    mask.putalpha(alpha_mask)
    mask.save(os.path.join(res_drawable_dir, "anime_frame_mask.png"), format="PNG", optimize=True)

    ring_outer = _build_squircle_alpha(size, inset=4.0, inside_val=255, outside_val=0).tobytes()
    ring_inner = _build_squircle_alpha(size, inset=10.0, inside_val=255, outside_val=0).tobytes()
    ring_alpha = bytes(max(0, ring_outer[i] - ring_inner[i]) for i in range(size * size))
    base_ring = Image.new("RGBA", (size, size), (16, 32, 30, 255))
    base_ring.putalpha(Image.frombytes("L", (size, size), ring_alpha))

    for idx, peek_name in enumerate(PEEK_24, start=1):
        upon = base_ring.copy()
        peek_im = Image.open(os.path.join(DRAWABLES_DIR, f"{peek_name}.webp")).convert("RGBA")
        ps = 136
        peek_sm = peek_im.resize((ps, ps), Image.Resampling.LANCZOS)
        alpha_ch = peek_sm.split()[3]
        sh_mascot = Image.new("RGBA", (ps, ps), (8, 12, 16, 90))
        sh_mascot.putalpha(alpha_ch.point(lambda a: int(a * 0.36)))
        upon.alpha_composite(sh_mascot, (size - ps - 2, size - ps + 2))
        upon.alpha_composite(peek_sm, (size - ps, size - ps))
        upon.save(os.path.join(res_drawable_dir, f"anime_upon_{idx}.png"), format="PNG", optimize=True)


def collect_all_components():
    comps = {}
    if os.path.isfile(APP_APPFILTER):
        tree = ET.parse(APP_APPFILTER)
        for item in tree.getroot().findall("item"):
            c = item.attrib.get("component", "")
            m = re.match(r"ComponentInfo\{([^/]+)/([^}]+)\}", c)
            if m:
                comps[c] = (m.group(1), m.group(2))
    if os.path.isfile(VIVO_ACTS_REPO):
        for raw in open(VIVO_ACTS_REPO, encoding="utf-8-sig"):
            line = raw.strip()
            if "/" not in line or " " in line:
                continue
            pkg, cls = line.split("/", 1)
            if cls.startswith("."):
                cls = pkg + cls
            comps[f"ComponentInfo{{{pkg}/{cls}}}"] = (pkg, cls)
    return comps


def build_pack(pkg_id: str, label: str, icon_name: str, out_apk_name: str, hero_mode: bool, version_code: int = 3):
    ks_path, ks_alias, ks_pass, key_pass = load_signing_config()
    work = os.path.join(BUILD_TMP, pkg_id.replace(".", "_"))
    if os.path.exists(work):
        shutil.rmtree(work)
    res_dir = os.path.join(work, "res")
    dr_dir = os.path.join(res_dir, "drawable-nodpi")
    xml_dir = os.path.join(res_dir, "xml")
    assets_dir = os.path.join(work, "assets")
    classes_dir = os.path.join(work, "classes")
    for d in (dr_dir, xml_dir, assets_dir, classes_dir):
        os.makedirs(d, exist_ok=True)

    generate_originos_overlays(dr_dir)

    all_comps = collect_all_components()
    used_drawables = {icon_name}
    mappings = []
    for comp_str, (pkg, cls) in sorted(all_comps.items()):
        dr = match_component(pkg, cls, hero_mode)
        if not dr:
            continue
        used_drawables.add(dr)
        mappings.append((comp_str, dr))

    for fn in sorted(os.listdir(DRAWABLES_DIR)):
        if not fn.startswith("anime_") or not fn.endswith(".webp"):
            continue
        stem = fn[:-5]
        if hero_mode:
            if stem.startswith(("anime_pirate_", "anime_mecha_", "anime_shinobi_", "anime_samurai_")) or stem in used_drawables:
                used_drawables.add(stem)
        else:
            if not stem.startswith("anime_peek_"):
                used_drawables.add(stem)

    for stem in sorted(used_drawables):
        src = os.path.join(DRAWABLES_DIR, f"{stem}.webp")
        if os.path.isfile(src):
            shutil.copy2(src, os.path.join(dr_dir, f"{stem}.webp"))

    upon_attrs = " ".join(f'img{i}="anime_upon_{i}"' for i in range(1, len(PEEK_24) + 1))
    af_lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        '    <iconback img1="anime_frame_back" />',
        '    <iconmask img1="anime_frame_mask" />',
        f"    <iconupon {upon_attrs} />",
        '    <scale factor="1.0" />',
    ]
    for comp_str, dr in mappings:
        af_lines.append(f'    <item component="{comp_str}" drawable="{dr}" />')
    af_lines.append("</resources>")
    af_xml = "\n".join(af_lines) + "\n"
    for p in (os.path.join(xml_dir, "appfilter.xml"), os.path.join(assets_dir, "appfilter.xml")):
        with open(p, "w", encoding="utf-8", newline="\n") as f:
            f.write(af_xml)

    dr_lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>", '    <category title="Anime" />']
    for stem in sorted(used_drawables):
        dr_lines.append(f'    <item drawable="{stem}" />')
    dr_lines.append("</resources>")
    with open(os.path.join(xml_dir, "drawable.xml"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(dr_lines) + "\n")

    xml_label = label.replace("&", "&amp;")
    manifest_xml = f'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="{pkg_id}" android:versionCode="{version_code}" android:versionName="1.0.0">
    <uses-sdk android:minSdkVersion="30" android:targetSdkVersion="34" />
    <application android:allowBackup="false" android:label="{xml_label}"
        android:icon="@drawable/{icon_name}" android:theme="@android:style/Theme.NoDisplay">
        <activity android:name="dev.reroute.pack.OpenPack" android:exported="true" android:excludeFromRecents="true">
            <intent-filter>
                <action android:name="com.novalauncher.THEME" />
                <action android:name="org.adw.launcher.THEMES" />
                <action android:name="com.anddoes.launcher.THEME" />
                <action android:name="com.teslacoilsw.launcher.THEME" />
                <action android:name="com.gau.go.launcherex.theme" />
                <action android:name="com.fede.launcher.THEME_ICONPACK" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </activity>
    </application>
</manifest>
'''
    manifest_path = os.path.join(work, "AndroidManifest.xml")
    with open(manifest_path, "w", encoding="utf-8", newline="\n") as f:
        f.write(manifest_xml)

    env = os.environ.copy()
    env["JAVA_HOME"] = r"C:\Program Files\Android\Android Studio\jbr"
    env["PATH"] = JAVA_BIN + ";" + env.get("PATH", "")

    def run(cmd):
        subprocess.run(cmd, check=True, env=env)

    res_zip = os.path.join(work, "res.zip")
    unsigned_apk = os.path.join(work, "unsigned.apk")
    aligned_apk = os.path.join(work, "aligned.apk")
    os.makedirs(OUT_ASSETS_PACKS, exist_ok=True)
    final_apk = os.path.join(OUT_ASSETS_PACKS, out_apk_name)

    run([os.path.join(BUILD_TOOLS, "aapt2.exe"), "compile", "--dir", res_dir, "-o", res_zip])
    run([os.path.join(BUILD_TOOLS, "aapt2.exe"), "link", "-I", ANDROID_JAR, "--manifest", manifest_path,
         "-A", assets_dir, "-o", unsigned_apk, res_zip])
    run([os.path.join(JAVA_BIN, "javac.exe"), "-encoding", "UTF-8", "-source", "11", "-target", "11",
         "-cp", ANDROID_JAR, "-d", classes_dir, OPENPACK_JAVA])
    run([os.path.join(JAVA_BIN, "java.exe"), "-cp", os.path.join(BUILD_TOOLS, "lib", "d8.jar"),
         "com.android.tools.r8.D8", "--min-api", "30", "--lib", ANDROID_JAR, "--output", work,
         os.path.join(classes_dir, "dev", "reroute", "pack", "OpenPack.class")])
    run([os.path.join(JAVA_BIN, "jar.exe"), "uf", unsigned_apk, "-C", work, "classes.dex"])
    run([os.path.join(BUILD_TOOLS, "zipalign.exe"), "-f", "-p", "4", unsigned_apk, aligned_apk])
    run([os.path.join(BUILD_TOOLS, "apksigner.bat"), "sign", "--ks", ks_path,
         "--ks-key-alias", ks_alias,
         "--ks-pass", f"pass:{ks_pass}", "--key-pass", f"pass:{key_pass}",
         "--v1-signing-enabled", "true", "--v2-signing-enabled", "true",
         "--v3-signing-enabled", "true", "--v4-signing-enabled", "false",
         "--out", final_apk, aligned_apk])
    run([os.path.join(BUILD_TOOLS, "apksigner.bat"), "verify", final_apk])
    print(f"BUILT {out_apk_name} v{version_code}: {len(mappings)} ComponentInfo mappings, {len(used_drawables)} full icons + 24 peeking mascots, {os.path.getsize(final_apk):,} bytes")


def main():
    build_pack("dev.reroute.pack.chibi", "Anime Chibi", "anime_ai", "anime_chibi.apk", hero_mode=False, version_code=3)
    build_pack("dev.reroute.pack.heroes", "Anime Mecha & Pirates", "anime_mecha_cobalt", "anime_heroes.apk", hero_mode=True, version_code=3)
    if os.path.exists(BUILD_TMP):
        shutil.rmtree(BUILD_TMP, ignore_errors=True)


if __name__ == "__main__":
    main()
