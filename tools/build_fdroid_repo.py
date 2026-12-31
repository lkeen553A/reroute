#!/usr/bin/env python3
"""
Builds and signs Reroute's self-hosted F-Droid repository (Index v1 + Index v2)
plus the Obsidian Graphite & Signal Emerald GitHub Pages landing site.

Outputs:
  <out_dir>/
    .nojekyll
    index.html
    assets/icon.png
    assets/fdroid_qr.png
    fdroid/repo/
      entry.jar          (jarsigner-signed entry.json for F-Droid Index v2)
      entry.json
      index-v2.json
      index-v1.jar       (jarsigner-signed index-v1.json for F-Droid Index v1)
      index.html
      qr.png
      icons/icon.png
      dev.reroute.app/en-US/...
      Reroute_v1.0.0_release.apk
      Reroute_Lite_v1.0.0_release.apk
"""

import argparse
import hashlib
import json
import os
import re
import secrets
import shutil
import subprocess
import sys
import time
import urllib.parse
import zipfile
from pathlib import Path

import qrcode

REPO_URL = "https://lkeen553A.github.io/reroute/fdroid/repo"
SITE_URL = "https://lkeen553A.github.io/reroute/"
GITHUB_URL = "https://github.com/lkeen553A/reroute"
RELEASES_URL = "https://github.com/lkeen553A/reroute/releases"
ISSUES_URL = "https://github.com/lkeen553A/reroute/issues"
DONATE_URL = "https://www.donationalerts.com/r/reroute_app"
BTC_ADDRESS = "bc1qeqyw29ljvvkc7cucydxglwdcn27v6rhks3pznh"
TRON_ADDRESS = "TM7vZ856JMaCBxnAKo95BtXf5tDnVVapeF"
TON_ADDRESS = "UQAwqdt5W8oy3FT-A-domLM_t9jLWZ8bL4k-goU96YN9jkjw"
EVM_ADDRESS = "0x9460531c2f00EDFc2B2E7efe623c418a981799Cc"
SOL_ADDRESS = "FZixYHQiufosx13FZCY2tSxuLZhUYByXBEkRL2j4bAfb"
TELEGRAM_URL = "https://t.me/reroute_app"
YOUTUBE_URL = "https://www.youtube.com/@reroute_android"
YT_GUIDE_URL = "https://youtu.be/WvKw7zb1R9I"
YT_SHORT_1 = "https://youtube.com/shorts/6UlZGGrBtgg"
YT_SHORT_2 = "https://youtube.com/shorts/NRVV_QhZZv8"
YT_SHORT_3 = "https://youtube.com/shorts/tLrDKexFx5k"
YT_SHORT_4 = "https://youtube.com/shorts/cxkwH4roEmM"
VT_LITE_URL = "https://www.virustotal.com/gui/file/2fb20abe88624f9692d366e401e770f8aa2d8443099465574f073ba68c4c9b7f/detection"
VT_FULL_URL = "https://www.virustotal.com/gui/file/2b6c5869bff5377509b5df8ae2ac4759a6966466ef278b2a3521c1f981958577"


def find_jdk_bin() -> Path:
    candidates = []
    if os.environ.get("JAVA_HOME"):
        candidates.append(Path(os.environ["JAVA_HOME"]) / "bin")
    candidates.append(Path(r"C:\Program Files\Android\Android Studio\jbr\bin"))
    for c in candidates:
        if (c / "keytool.exe").exists() and (c / "jarsigner.exe").exists():
            return c
        if (c / "keytool").exists() and (c / "jarsigner").exists():
            return c
    raise FileNotFoundError("Could not find keytool and jarsigner. Set JAVA_HOME.")


def find_aapt2() -> Path:
    sdk = (
        os.environ.get("ANDROID_HOME")
        or os.environ.get("ANDROID_SDK_ROOT")
        or str(Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk")
    )
    bt = Path(sdk) / "build-tools"
    if bt.exists():
        for ver in sorted(bt.iterdir(), reverse=True):
            for name in ("aapt2.exe", "aapt2"):
                p = ver / name
                if p.exists():
                    return p
    raise FileNotFoundError("Could not locate aapt2 in Android SDK build-tools.")


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def run_cmd(cmd, **kwargs) -> subprocess.CompletedProcess:
    res = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace", **kwargs)
    if res.returncode != 0:
        raise RuntimeError(
            f"Command failed ({res.returncode}): {' '.join(str(x) for x in cmd)}\n"
            f"STDOUT:\n{res.stdout}\nSTDERR:\n{res.stderr}"
        )
    return res


def ensure_repo_keystore(jdk_bin: Path, ks_dir: Path) -> dict:
    ks_dir.mkdir(parents=True, exist_ok=True)
    ks_path = ks_dir / "fdroid_repo.jks"
    props_path = ks_dir / "fdroid_repo.properties"
    keytool = str(jdk_bin / ("keytool.exe" if os.name == "nt" else "keytool"))

    if ks_path.exists() and props_path.exists():
        cfg = {}
        for line in props_path.read_text(encoding="utf-8").splitlines():
            if "=" in line and not line.strip().startswith("#"):
                k, v = line.split("=", 1)
                cfg[k.strip()] = v.strip()
        alias = cfg["keyAlias"]
        password = cfg["storePassword"]
    else:
        alias = "reroute-fdroid"
        password = secrets.token_urlsafe(24)
        run_cmd([
            keytool, "-genkeypair", "-v",
            "-keystore", str(ks_path),
            "-storetype", "JKS",
            "-storepass", password,
            "-keypass", password,
            "-alias", alias,
            "-keyalg", "RSA",
            "-keysize", "4096",
            "-sigalg", "SHA256withRSA",
            "-validity", "10000",
            "-dname", "CN=Reroute F-Droid Repo, O=Reroute Project",
        ])

    cert_der = subprocess.check_output([
        keytool, "-exportcert",
        "-keystore", str(ks_path),
        "-storepass", password,
        "-alias", alias,
    ])
    fp_upper = hashlib.sha256(cert_der).hexdigest().upper()
    fp_colon = ":".join(fp_upper[i:i + 2] for i in range(0, len(fp_upper), 2))

    props_path.write_text(
        f"storeFile=keystore/fdroid_repo.jks\n"
        f"keyAlias={alias}\n"
        f"storePassword={password}\n"
        f"keyPassword={password}\n"
        f"fingerprint={fp_upper}\n"
        f"fingerprintColon={fp_colon}\n",
        encoding="utf-8",
    )
    return {
        "keystore": ks_path,
        "alias": alias,
        "password": password,
        "fingerprint": fp_upper,
        "fingerprint_colon": fp_colon,
    }


def extract_apk_cert_hashes(jdk_bin: Path, apk_path: Path) -> tuple[str, str]:
    """Return (sha256_lower, fdroid_v1_md5_sig) for the APK's signing certificate."""
    keytool = str(jdk_bin / ("keytool.exe" if os.name == "nt" else "keytool"))
    with zipfile.ZipFile(apk_path, "r") as z:
        cert_entries = [
            n for n in z.namelist()
            if n.startswith("META-INF/") and n.upper().endswith((".RSA", ".DSA", ".EC"))
        ]
        if not cert_entries:
            raise RuntimeError(f"No v1 signing certificate in {apk_path}")
        pkcs7 = z.read(cert_entries[0])

    # Use keytool -printcert -rfc on the APK jar to extract exact PEM X.509 cert
    out = run_cmd([keytool, "-printcert", "-rfc", "-jarfile", str(apk_path)]).stdout
    m = re.search(
        r"-----BEGIN CERTIFICATE-----\s*(.*?)\s*-----END CERTIFICATE-----",
        out,
        re.DOTALL,
    )
    if not m:
        raise RuntimeError(f"Could not extract X.509 cert from {apk_path}")
    import base64
    der = base64.b64decode(re.sub(r"\s+", "", m.group(1)))
    sha256_lower = hashlib.sha256(der).hexdigest().lower()
    # F-Droid v1 legacy 'sig' is MD5 of the lowercase hex string of the DER cert
    v1_sig = hashlib.md5(der.hex().encode("ascii")).hexdigest().lower()
    return sha256_lower, v1_sig


def inspect_apk(aapt2: Path, jdk_bin: Path, apk_path: Path) -> dict:
    badging = run_cmd([str(aapt2), "dump", "badging", str(apk_path)]).stdout
    perms_out = run_cmd([str(aapt2), "dump", "permissions", str(apk_path)]).stdout

    pkg_m = re.search(r"package:\s+name='([^']+)'\s+versionCode='(\d+)'\s+versionName='([^']+)'", badging)
    if not pkg_m:
        raise RuntimeError(f"Failed to parse package info from {apk_path}")
    pkg_name = pkg_m.group(1)
    ver_code = int(pkg_m.group(2))
    ver_name = pkg_m.group(3)

    min_sdk_m = re.search(r"sdkVersion:'(\d+)'", badging)
    tgt_sdk_m = re.search(r"targetSdkVersion:'(\d+)'", badging)
    min_sdk = int(min_sdk_m.group(1)) if min_sdk_m else 30
    tgt_sdk = int(tgt_sdk_m.group(1)) if tgt_sdk_m else 34

    native_codes = []
    nc_m = re.search(r"native-code:\s+(.+)", badging)
    if nc_m:
        native_codes = re.findall(r"'([^']+)'", nc_m.group(1))

    perms = []
    for line in perms_out.splitlines():
        pm = re.search(r"uses-permission:\s+name='([^']+)'", line)
        if pm:
            max_m = re.search(r"maxSdkVersion='(\d+)'", line)
            perms.append((pm.group(1), int(max_m.group(1)) if max_m else None))

    signer_sha256, v1_sig = extract_apk_cert_hashes(jdk_bin, apk_path)
    return {
        "file_name": apk_path.name,
        "path": apk_path,
        "size": apk_path.stat().st_size,
        "sha256": sha256_file(apk_path),
        "packageName": pkg_name,
        "versionCode": ver_code,
        "versionName": ver_name,
        "minSdkVersion": min_sdk,
        "targetSdkVersion": tgt_sdk,
        "nativecode": native_codes,
        "permissions": perms,
        "signer": signer_sha256,
        "sig": v1_sig,
    }


def build_signed_jar(jdk_bin: Path, ks_info: dict, inner_name: str, payload_bytes: bytes, out_jar: Path) -> None:
    jarsigner = str(jdk_bin / ("jarsigner.exe" if os.name == "nt" else "jarsigner"))
    if out_jar.exists():
        out_jar.unlink()
    with zipfile.ZipFile(out_jar, "w", compression=zipfile.ZIP_DEFLATED) as z:
        z.writestr(inner_name, payload_bytes)
    run_cmd([
        jarsigner,
        "-keystore", str(ks_info["keystore"]),
        "-storepass", ks_info["password"],
        "-keypass", ks_info["password"],
        "-sigalg", "SHA256withRSA",
        "-digestalg", "SHA-256",
        "-sigfile", "CERT",
        str(out_jar),
        ks_info["alias"],
    ])
    # Verify JAR signature integrity (self-signed F-Droid repo cert pinned by SHA-256 fingerprint)
    ver = run_cmd([jarsigner, "-verify", "-certs", str(out_jar)])
    if "jar verified." not in ver.stdout:
        raise RuntimeError(f"JAR verification failed for {out_jar}:\n{ver.stdout}")


def make_qr(data: str, out_png: Path) -> None:
    qr = qrcode.QRCode(
        version=None,
        error_correction=qrcode.constants.ERROR_CORRECT_M,
        box_size=10,
        border=3,
    )
    qr.add_data(data)
    qr.make(fit=True)
    img = qr.make_image(fill_color="#0A1014", back_color="#FFFFFF")
    img.save(out_png)


def obtainium_redirect_url() -> str:
    payload = json.dumps(
        {
            "id": "dev.reroute.app",
            "url": GITHUB_URL,
            "author": "lkeen553A",
            "name": "Reroute",
        },
        separators=(",", ":"),
    )
    return "https://apps.obtainium.imranr.dev/redirect?r=" + urllib.parse.quote(
        f"obtainium://app/{payload}", safe=""
    )


def render_landing_html(fp_upper: str, fp_colon: str, apks: list[dict]) -> str:
    fdroid_https = f"{REPO_URL}?fingerprint={fp_upper}"
    fdroid_deep = f"fdroidrepos://lkeen553A.github.io/reroute/fdroid/repo?fingerprint={fp_upper}"
    obt_url = obtainium_redirect_url()
    full_apk = next((a for a in apks if "Lite" not in a["file_name"]), apks[0])
    lite_apk = next((a for a in apks if "Lite" in a["file_name"]), None)
    ver = full_apk["versionName"]

    lite_card = ""
    if lite_apk:
        lite_kb = round(lite_apk["size"] / 1024)
        lite_card = f"""
        <div class="card">
          <div class="card-head">
            <span class="badge">Universal · {lite_kb} KB</span>
            <span class="badge badge-vt">VirusTotal 0/65 Clean</span>
          </div>
          <h3>Reroute Lite v{ver}</h3>
          <p>Zero ONNX/AI native libraries. Full power-button remapping (Gemini / ChatGPT / Circle to Search), Push &amp; Background Unlocker, Live Icon Badges, Private DNS, A-GPS, Safe Debloater, Charging Wattmeter &amp; CN-to-EN Glossary.</p>
          <div class="actions">
            <a class="btn btn-primary" href="fdroid/repo/{lite_apk['file_name']}">Download Lite APK ({lite_kb} KB)</a>
            <a class="btn btn-ghost" href="{VT_LITE_URL}" target="_blank" rel="noopener">VirusTotal 0/65</a>
          </div>
          <code class="hash">SHA-256: {lite_apk['sha256']}</code>
        </div>"""

    full_mb = f"{full_apk['size'] / (1024 * 1024):.1f}"
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Reroute — OriginOS &amp; ColorOS Power Button Remapper, Push Fix &amp; F-Droid Repo</title>
  <meta name="description" content="Free, MIT open-source, zero-telemetry Android 11+ utility for Vivo OriginOS and OPPO/OnePlus ColorOS. Remap the power button to Gemini/ChatGPT, trigger Circle to Search, fix delayed notifications via Shizuku, add live icon badges, and install APK/XAPK bundles without root." />
  <meta name="keywords" content="Reroute, OriginOS power button Gemini, Vivo OriginOS delayed notifications fix, ColorOS remap power button, Circle to Search Chinese ROM, Shizuku push unlocker, XAPK APKS installer Android, F-Droid repo, no root" />
  <link rel="canonical" href="https://lkeen553a.github.io/reroute/" />
  <meta property="og:type" content="website" />
  <meta property="og:url" content="https://lkeen553a.github.io/reroute/" />
  <meta property="og:title" content="Reroute — No-Root OriginOS &amp; ColorOS Toolkit (MIT Open Source)" />
  <meta property="og:description" content="Remap power button to Gemini/ChatGPT, trigger Circle to Search, fix killed background notifications, add icon badges, and install APK/XAPK bundles without root." />
  <meta property="og:image" content="https://lkeen553a.github.io/reroute/fdroid/repo/dev.reroute.app/en-US/featureGraphic.png" />
  <meta name="twitter:card" content="summary_large_image" />
  <meta name="twitter:title" content="Reroute — OriginOS &amp; ColorOS No-Root Toolkit" />
  <meta name="twitter:description" content="Power button -> Gemini/ChatGPT, Circle to Search, Push Unlocker, Live Icon Badges &amp; APK/XAPK Installer. Free, MIT, zero telemetry." />
  <meta name="twitter:image" content="https://lkeen553a.github.io/reroute/fdroid/repo/dev.reroute.app/en-US/featureGraphic.png" />
  <link rel="icon" type="image/png" href="assets/icon.png" />
  <script type="application/ld+json">
  {{
    "@context": "https://schema.org",
    "@type": "SoftwareApplication",
    "name": "Reroute",
    "alternateName": "Reroute Lite",
    "applicationCategory": "UtilitiesApplication",
    "operatingSystem": "Android 11+",
    "softwareVersion": "{ver}",
    "license": "https://opensource.org/licenses/MIT",
    "url": "https://lkeen553a.github.io/reroute/",
    "downloadUrl": "{RELEASES_URL}",
    "codeRepository": "{GITHUB_URL}",
    "sameAs": ["{GITHUB_URL}", "{YOUTUBE_URL}", "{TELEGRAM_URL}"],
    "offers": {{ "@type": "Offer", "price": "0", "priceCurrency": "USD" }},
    "description": "Free, MIT open-source, zero-telemetry no-root Android utility for Chinese ROMs (Vivo/iQOO OriginOS, OPPO/OnePlus/Realme ColorOS) and standard Android devices."
  }}
  </script>
  <style>
    :root {{
      --bg: #080d10;
      --surface: #0f161b;
      --surface-2: #141e24;
      --border: rgba(52, 211, 153, 0.22);
      --ink: #eef4f2;
      --muted: #93a6a0;
      --accent: #10b981;
      --accent-bright: #34d399;
    }}
    * {{ box-sizing: border-box; }}
    body {{
      margin: 0;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
      background: radial-gradient(circle at 18% 0%, rgba(16, 185, 129, 0.16), transparent 46%), var(--bg);
      color: var(--ink);
      line-height: 1.55;
    }}
    .wrap {{ max-width: 960px; margin: 0 auto; padding: 40px 20px 72px; }}
    header {{ display: flex; align-items: center; gap: 18px; flex-wrap: wrap; margin-bottom: 28px; }}
    header img {{ width: 68px; height: 68px; border-radius: 18px; border: 1px solid var(--border); }}
    h1 {{ margin: 0; font-size: 32px; letter-spacing: -0.02em; }}
    .sub {{ margin: 4px 0 0; color: var(--muted); font-size: 15px; }}
    .pills {{ display: flex; gap: 8px; flex-wrap: wrap; margin-top: 12px; }}
    .pill {{
      font-size: 12px; font-weight: 600; padding: 4px 10px; border-radius: 999px;
      background: rgba(16, 185, 129, 0.12); color: var(--accent-bright);
      border: 1px solid var(--border);
    }}
    .grid {{ display: grid; grid-template-columns: 1.25fr 0.75fr; gap: 20px; margin-bottom: 22px; }}
    @media (max-width: 780px) {{ .grid {{ grid-template-columns: 1fr; }} }}
    .card {{
      background: linear-gradient(180deg, var(--surface), var(--surface-2));
      border: 1px solid var(--border);
      border-radius: 18px;
      padding: 22px;
    }}
    .card h2, .card h3 {{ margin: 0 0 10px; letter-spacing: -0.01em; }}
    .card p {{ margin: 0 0 14px; color: var(--muted); font-size: 14.5px; }}
    .qr-box {{ display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; }}
    .qr-box img {{ width: 210px; height: 210px; border-radius: 14px; background: #fff; padding: 8px; }}
    .actions {{ display: flex; gap: 10px; flex-wrap: wrap; margin: 14px 0; }}
    .btn {{
      display: inline-flex; align-items: center; justify-content: center; gap: 8px;
      padding: 11px 16px; border-radius: 12px; font-weight: 600; font-size: 14px;
      text-decoration: none; cursor: pointer; border: 1px solid transparent; transition: 0.15s ease;
    }}
    .btn-primary {{ background: var(--accent); color: #04130d; }}
    .btn-primary:hover {{ background: var(--accent-bright); }}
    .btn-ghost {{ background: rgba(255,255,255,0.04); color: var(--ink); border-color: var(--border); }}
    .btn-ghost:hover {{ background: rgba(52, 211, 153, 0.12); }}
    .field-label {{ font-size: 12px; text-transform: uppercase; letter-spacing: 0.06em; color: var(--muted); margin-top: 12px; }}
    .copy-row {{
      display: flex; align-items: center; gap: 8px; margin-top: 5px;
      background: rgba(0,0,0,0.34); border: 1px solid rgba(255,255,255,0.08);
      border-radius: 10px; padding: 9px 12px;
    }}
    .copy-row code {{ font-size: 12.5px; word-break: break-all; flex: 1; color: #c7f9e5; }}
    .copy-btn {{
      background: rgba(16, 185, 129, 0.18); color: var(--accent-bright); border: 1px solid var(--border);
      border-radius: 8px; padding: 5px 10px; font-size: 12px; font-weight: 600; cursor: pointer;
    }}
    .apks {{ display: grid; grid-template-columns: 1fr 1fr; gap: 18px; margin-top: 18px; }}
    @media (max-width: 780px) {{ .apks {{ grid-template-columns: 1fr; }} }}
    .card-head {{ display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 10px; }}
    .badge {{
      font-size: 11.5px; font-weight: 600; padding: 3px 9px; border-radius: 999px;
      background: rgba(255,255,255,0.06); color: var(--ink);
    }}
    .badge-vt {{ background: rgba(16, 185, 129, 0.18); color: var(--accent-bright); }}
    code.hash {{ display: block; margin-top: 10px; font-size: 11px; color: var(--muted); word-break: break-all; }}
    footer {{ margin-top: 34px; text-align: center; color: var(--muted); font-size: 13px; }}
    footer a {{ color: var(--accent-bright); text-decoration: none; }}
  </style>
</head>
<body>
  <div class="wrap">
    <header>
      <img src="assets/icon.png" alt="Reroute icon" />
      <div>
        <h1>Reroute F-Droid Repository</h1>
        <p class="sub">No-root hardware button remapper, Gemini &amp; Circle to Search bridge, push unlocker &amp; live icon badges for OriginOS &amp; ColorOS.</p>
        <div class="pills">
          <span class="pill">v{ver}</span>
          <span class="pill">MIT Open Source</span>
          <span class="pill">Zero Telemetry</span>
          <span class="pill">F-Droid Index v1 &amp; v2</span>
        </div>
      </div>
    </header>

    <div class="grid">
      <div class="card">
        <h2>Add to F-Droid, Droid-ify, Neo Store or Obtainium</h2>
        <p>Subscribe to automatic signed updates straight from this official repository — no third-party store delays required.</p>
        <div class="actions">
          <a class="btn btn-primary" href="{fdroid_deep}">Add to F-Droid / Droid-ify / Neo Store</a>
          <a class="btn btn-ghost" href="{obt_url}" target="_blank" rel="noopener">Add to Obtainium</a>
          <a class="btn btn-ghost" href="{GITHUB_URL}" target="_blank" rel="noopener">GitHub Source</a>
          <a class="btn btn-ghost" href="{YOUTUBE_URL}" target="_blank" rel="noopener">YouTube Demos</a>
          <a class="btn btn-ghost" href="{TELEGRAM_URL}" target="_blank" rel="noopener">Telegram @reroute_app</a>
        </div>

        <div class="field-label">Repository URL</div>
        <div class="copy-row">
          <code id="repoUrl">{REPO_URL}</code>
          <button class="copy-btn" onclick="copyText('repoUrl', this)">Copy</button>
        </div>

        <div class="field-label">Repository Signing Fingerprint (SHA-256)</div>
        <div class="copy-row">
          <code id="repoFp">{fp_colon}</code>
          <button class="copy-btn" onclick="copyText('repoFp', this)">Copy</button>
        </div>
      </div>

      <div class="card qr-box">
        <img src="assets/fdroid_qr.png" alt="Scan to add Reroute F-Droid Repository" />
        <p style="margin-top: 12px; margin-bottom: 0; font-size: 13px;">Scan in <strong>Droid-ify</strong>, <strong>Neo Store</strong>, or <strong>F-Droid</strong> to add the repository with pinned fingerprint.</p>
      </div>
    </div>

    <div class="apks">
      {lite_card}
      <div class="card">
        <div class="card-head">
          <span class="badge">arm64-v8a · {full_mb} MB</span>
          <span class="badge badge-vt">VirusTotal 67/68 Clean</span>
        </div>
        <h3>Reroute Full v{ver}</h3>
        <p>Everything in Lite plus embedded Apache-2.0 ONNX Runtime for 100% offline Custom Wake Word (Silero VAD + openWakeWord) and Offline AI Photo Studio (LaMa eraser, SlimSAM &amp; 3× upscaler).</p>
        <div class="actions">
          <a class="btn btn-primary" href="fdroid/repo/{full_apk['file_name']}">Download Full APK ({full_mb} MB)</a>
          <a class="btn btn-ghost" href="{VT_FULL_URL}" target="_blank" rel="noopener">VirusTotal 67/68</a>
        </div>
        <code class="hash">SHA-256: {full_apk['sha256']}</code>
      </div>
    </div>

    <div class="apks" style="margin-top: 20px;">
      <div class="card">
        <div class="card-head">
          <span class="badge">YouTube Shorts · Live Demo</span>
        </div>
        <h3>Short Video Walkthroughs</h3>
        <p>Watch Reroute running without root on a Vivo X300 Ultra (Chinese OriginOS):</p>
        <div class="actions">
          <a class="btn btn-primary" href="{YT_GUIDE_URL}" target="_blank" rel="noopener">Watch Full 47s Walkthrough (1080p)</a>
          <a class="btn btn-ghost" href="{YT_SHORT_1}" target="_blank" rel="noopener">Short: Power → Gemini</a>
          <a class="btn btn-ghost" href="{YT_SHORT_2}" target="_blank" rel="noopener">Short: Push Fix &amp; Installer</a>
          <a class="btn btn-ghost" href="{YT_SHORT_3}" target="_blank" rel="noopener">Short: 5 Day-1 Fixes</a>
          <a class="btn btn-ghost" href="{YT_SHORT_4}" target="_blank" rel="noopener">Short: Circle to Search</a>
        </div>
      </div>
      <div class="card">
        <div class="card-head">
          <span class="badge">OriginOS &amp; ColorOS FAQ</span>
        </div>
        <h3>Common Chinese ROM Fixes</h3>
        <p style="margin-bottom: 8px;"><strong>Remap power button on Vivo OriginOS / OPPO ColorOS:</strong> Enable Reroute Accessibility Service once to redirect 0.5s hold to Gemini, ChatGPT, or Perplexity (double-hold keeps the stock power menu).</p>
        <p style="margin-bottom: 0;"><strong>Fix delayed notifications (PEM / Athena):</strong> Use Push &amp; Permissions with Shizuku or the exported ADB script — zero root, reversible anytime.</p>
      </div>
    </div>

    <div id="support" class="card" style="margin-top: 22px;">
      <div class="card-head">
        <span class="badge">100% Voluntary · No Paywalls</span>
        <span class="badge">MIT Open Source</span>
      </div>
      <h3>Support &amp; Help Grow Reroute (Happy New Year 2026!)</h3>
      <p>Reroute is 100% free with zero ads and zero telemetry. Building and maintaining it takes a lot of time and resources — and my ChatGPT subscription is running out. Leaving a <strong>★ Star on GitHub</strong> or chipping in via DonationAlerts or direct crypto would be genuinely appreciated (always 100% optional):</p>
      <div class="actions" style="margin-bottom: 14px;">
        <a class="btn btn-primary" href="{GITHUB_URL}" target="_blank" rel="noopener">★ Star on GitHub</a>
        <a class="btn btn-ghost" href="{DONATE_URL}" target="_blank" rel="noopener">Support via DonationAlerts</a>
        <a class="btn btn-ghost" href="{TELEGRAM_URL}" target="_blank" rel="noopener">Telegram @reroute_app</a>
      </div>

      <div class="field-label">Bitcoin (BTC — Native SegWit)</div>
      <div class="copy-row">
        <code id="wBtc">{BTC_ADDRESS}</code>
        <button class="copy-btn" onclick="copyText('wBtc', this)">Copy</button>
      </div>

      <div class="field-label">USDT (TRC20 / TRON)</div>
      <div class="copy-row">
        <code id="wTron">{TRON_ADDRESS}</code>
        <button class="copy-btn" onclick="copyText('wTron', this)">Copy</button>
      </div>

      <div class="field-label">TON (Toncoin / USDT-TON)</div>
      <div class="copy-row">
        <code id="wTon">{TON_ADDRESS}</code>
        <button class="copy-btn" onclick="copyText('wTon', this)">Copy</button>
      </div>

      <div class="field-label">Ethereum / BNB Smart Chain / EVM (ETH · BNB · USDT · USDC)</div>
      <div class="copy-row">
        <code id="wEvm">{EVM_ADDRESS}</code>
        <button class="copy-btn" onclick="copyText('wEvm', this)">Copy</button>
      </div>

      <div class="field-label">Solana (SOL · USDC)</div>
      <div class="copy-row">
        <code id="wSol">{SOL_ADDRESS}</code>
        <button class="copy-btn" onclick="copyText('wSol', this)">Copy</button>
      </div>
    </div>

    <footer>
      APK Signing Certificate SHA-256: <code>b4:4f:8a:84:20:85:24:f4:b9:72:e7:b3:89:bb:fe:a0:f1:d6:6b:5e:e0:a1:c5:fd:2c:51:ee:84:c6:f2:24:7f</code><br />
      <a href="{GITHUB_URL}">GitHub</a> · <a href="{RELEASES_URL}">Releases</a> · <a href="{YOUTUBE_URL}">YouTube</a> · <a href="{TELEGRAM_URL}">Telegram @reroute_app</a> · <a href="{ISSUES_URL}">Issues</a> · <a href="#support">Optional Support</a>
    </footer>
  </div>
  <script>
    function copyText(id, btn) {{
      navigator.clipboard.writeText(document.getElementById(id).textContent.trim()).then(() => {{
        const prev = btn.textContent;
        btn.textContent = 'Copied!';
        setTimeout(() => btn.textContent = prev, 1500);
      }});
    }}
  </script>
</body>
</html>
"""


def main() -> None:
    parser = argparse.ArgumentParser(description="Build Reroute F-Droid repo + landing site")
    parser.add_argument("--root", default=str(Path(__file__).resolve().parent.parent))
    parser.add_argument("--out", required=True, help="Output directory for gh-pages site")
    args = parser.parse_args()

    root = Path(args.root).resolve()
    out_dir = Path(args.out).resolve()
    if out_dir.exists():
        shutil.rmtree(out_dir)
    repo_dir = out_dir / "fdroid" / "repo"
    assets_dir = out_dir / "assets"
    repo_dir.mkdir(parents=True, exist_ok=True)
    assets_dir.mkdir(parents=True, exist_ok=True)
    (out_dir / ".nojekyll").write_text("", encoding="utf-8")

    jdk_bin = find_jdk_bin()
    aapt2 = find_aapt2()
    ks_info = ensure_repo_keystore(jdk_bin, root / "keystore")

    releases_dir = root / "releases"
    apk_paths = sorted(
        [p for p in releases_dir.glob("Reroute_*_release.apk") if p.is_file()],
        key=lambda p: (0 if "Lite" not in p.name else 1, p.name),
    )
    if not apk_paths:
        raise FileNotFoundError(f"No release APKs found in {releases_dir}")

    apks = [inspect_apk(aapt2, jdk_bin, p) for p in apk_paths]
    # Keep only the latest versionCode APKs cleanly (Full + Lite of latest release)
    latest_vc = max(a["versionCode"] for a in apks)
    apks = [a for a in apks if a["versionCode"] == latest_vc]
    for a in apks:
        shutil.copy2(a["path"], repo_dir / a["file_name"])

    fastlane_en = root / "fastlane" / "metadata" / "android" / "en-US"
    title_txt = (fastlane_en / "title.txt").read_text(encoding="utf-8").strip()
    short_desc = (fastlane_en / "short_description.txt").read_text(encoding="utf-8").strip()
    full_desc = (fastlane_en / "full_description.txt").read_text(encoding="utf-8").strip()
    changelog_path = fastlane_en / "changelogs" / f"{apks[0]['versionCode']}.txt"
    whats_new = changelog_path.read_text(encoding="utf-8").strip() if changelog_path.exists() else ""

    # Copy icons, featureGraphic, and phone screenshots into F-Droid repo structure
    repo_icons_dir = repo_dir / "icons"
    app_en_dir = repo_dir / "dev.reroute.app" / "en-US"
    shots_dst_dir = app_en_dir / "phoneScreenshots"
    repo_icons_dir.mkdir(parents=True, exist_ok=True)
    shots_dst_dir.mkdir(parents=True, exist_ok=True)

    icon_src = fastlane_en / "images" / "icon.png"
    fg_src = fastlane_en / "images" / "featureGraphic.png"
    shutil.copy2(icon_src, repo_icons_dir / "icon.png")
    shutil.copy2(icon_src, app_en_dir / "icon.png")
    shutil.copy2(icon_src, assets_dir / "icon.png")
    shutil.copy2(fg_src, app_en_dir / "featureGraphic.png")

    def fref(rel_from_repo: str) -> dict:
        p = repo_dir / rel_from_repo.lstrip("/")
        return {
            "name": "/" + rel_from_repo.lstrip("/"),
            "sha256": sha256_file(p),
            "size": p.stat().st_size,
        }

    shot_refs_v2 = []
    shot_names_v1 = []
    for shot in sorted((fastlane_en / "images" / "phoneScreenshots").glob("*.png")):
        shutil.copy2(shot, shots_dst_dir / shot.name)
        shot_refs_v2.append(fref(f"/dev.reroute.app/en-US/phoneScreenshots/{shot.name}"))
        shot_names_v1.append(shot.name)

    now_ms = int(time.time() * 1000)
    app_added_ms = now_ms
    preferred_signer = apks[0]["signer"]
    max_ver_code = max(a["versionCode"] for a in apks)

    # ---------------- F-Droid Index v2 ----------------
    versions_v2 = {}
    for a in apks:
        manifest_v2 = {
            "versionName": a["versionName"],
            "versionCode": a["versionCode"],
            "usesSdk": {
                "minSdkVersion": a["minSdkVersion"],
                "targetSdkVersion": a["targetSdkVersion"],
            },
            "signer": {
                "sha256": [a["signer"]],
            },
            "usesPermission": [
                ({"name": name, "maxSdkVersion": max_sdk} if max_sdk is not None else {"name": name})
                for name, max_sdk in a["permissions"]
            ],
        }
        if a["nativecode"]:
            manifest_v2["nativecode"] = a["nativecode"]

        ver_entry = {
            "added": now_ms,
            "file": {
                "name": "/" + a["file_name"],
                "sha256": a["sha256"],
                "size": a["size"],
            },
            "manifest": manifest_v2,
        }
        if whats_new:
            ver_entry["whatsNew"] = {"en-US": whats_new}
        versions_v2[a["sha256"]] = ver_entry

    index_v2 = {
        "repo": {
            "name": {"en-US": "Reroute Official F-Droid Repo"},
            "description": {
                "en-US": "Official F-Droid repository for Reroute — free, open-source (MIT), no-root, zero-telemetry hardware button remapper, Gemini & Circle to Search bridge, push unlocker, and live icon badges for OriginOS & ColorOS."
            },
            "icon": {"en-US": fref("/icons/icon.png")},
            "address": REPO_URL,
            "timestamp": now_ms,
            "categories": {
                "System": {"name": {"en-US": "System"}},
                "Automation": {"name": {"en-US": "Automation"}},
            },
        },
        "packages": {
            "dev.reroute.app": {
                "metadata": {
                    "added": app_added_ms,
                    "categories": ["System", "Automation"],
                    "changelog": RELEASES_URL,
                    "issueTracker": ISSUES_URL,
                    "lastUpdated": now_ms,
                    "license": "MIT",
                    "sourceCode": GITHUB_URL,
                    "webSite": SITE_URL,
                    "donate": [DONATE_URL],
                    "bitcoin": BTC_ADDRESS,
                    "name": {"en-US": title_txt},
                    "summary": {"en-US": short_desc},
                    "description": {"en-US": full_desc},
                    "icon": {"en-US": fref("/dev.reroute.app/en-US/icon.png")},
                    "featureGraphic": {"en-US": fref("/dev.reroute.app/en-US/featureGraphic.png")},
                    "screenshots": {"phone": {"en-US": shot_refs_v2}},
                    "preferredSigner": preferred_signer,
                },
                "versions": versions_v2,
            }
        },
    }

    index_v2_bytes = json.dumps(index_v2, ensure_ascii=False, indent=2).encode("utf-8")
    index_v2_path = repo_dir / "index-v2.json"
    index_v2_path.write_bytes(index_v2_bytes)

    entry_obj = {
        "timestamp": now_ms,
        "version": 20002,
        "maxAge": 14,
        "index": {
            "name": "/index-v2.json",
            "sha256": hashlib.sha256(index_v2_bytes).hexdigest(),
            "size": len(index_v2_bytes),
            "numPackages": 1,
        },
        "diffs": {},
    }
    entry_bytes = json.dumps(entry_obj, ensure_ascii=False, indent=2).encode("utf-8")
    (repo_dir / "entry.json").write_bytes(entry_bytes)
    build_signed_jar(jdk_bin, ks_info, "entry.json", entry_bytes, repo_dir / "entry.jar")

    # ---------------- F-Droid Index v1 ----------------
    pkgs_v1 = []
    for a in apks:
        item = {
            "added": now_ms,
            "apkName": a["file_name"],
            "hash": a["sha256"],
            "hashType": "sha256",
            "minSdkVersion": a["minSdkVersion"],
            "packageName": a["packageName"],
            "sig": a["sig"],
            "signer": a["signer"],
            "size": a["size"],
            "targetSdkVersion": a["targetSdkVersion"],
            "uses-permission": [[name, max_sdk] for name, max_sdk in a["permissions"]],
            "versionCode": a["versionCode"],
            "versionName": a["versionName"],
        }
        if a["nativecode"]:
            item["nativecode"] = a["nativecode"]
        pkgs_v1.append(item)

    index_v1 = {
        "repo": {
            "timestamp": now_ms,
            "version": 20002,
            "name": "Reroute Official F-Droid Repo",
            "icon": "icon.png",
            "address": REPO_URL,
            "description": "Official F-Droid repository for Reroute — free, open-source (MIT), no-root, zero-telemetry OriginOS & ColorOS toolkit.",
        },
        "requests": {"install": [], "uninstall": []},
        "apps": [
            {
                "categories": ["System", "Automation"],
                "changelog": RELEASES_URL,
                "suggestedVersionCode": str(max_ver_code),
                "description": full_desc,
                "issueTracker": ISSUES_URL,
                "license": "MIT",
                "sourceCode": GITHUB_URL,
                "summary": short_desc,
                "webSite": SITE_URL,
                "donate": DONATE_URL,
                "bitcoin": BTC_ADDRESS,
                "added": app_added_ms,
                "packageName": "dev.reroute.app",
                "lastUpdated": now_ms,
                "localized": {
                    "en-US": {
                        "name": title_txt,
                        "summary": short_desc,
                        "description": full_desc,
                        "icon": "icon.png",
                        "featureGraphic": "featureGraphic.png",
                        "phoneScreenshots": shot_names_v1,
                        "whatsNew": whats_new,
                    }
                },
            }
        ],
        "packages": {"dev.reroute.app": pkgs_v1},
    }
    index_v1_bytes = json.dumps(index_v1, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    build_signed_jar(jdk_bin, ks_info, "index-v1.json", index_v1_bytes, repo_dir / "index-v1.jar")

    # ---------------- QR Code & Landing Pages ----------------
    qr_payload = f"{REPO_URL}?fingerprint={ks_info['fingerprint']}"
    make_qr(qr_payload, repo_dir / "qr.png")
    shutil.copy2(repo_dir / "qr.png", assets_dir / "fdroid_qr.png")

    landing_html = render_landing_html(ks_info["fingerprint"], ks_info["fingerprint_colon"], apks)
    (out_dir / "index.html").write_text(landing_html, encoding="utf-8")
    (out_dir / "robots.txt").write_text(
        "User-agent: *\nAllow: /\nSitemap: https://lkeen553a.github.io/reroute/sitemap.xml\n",
        encoding="utf-8",
    )
    lastmod = time.strftime("%Y-%m-%d", time.gmtime())
    (out_dir / "sitemap.xml").write_text(
        f'<?xml version="1.0" encoding="UTF-8"?>\n'
        f'<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
        f'  <url><loc>https://lkeen553a.github.io/reroute/</loc><lastmod>{lastmod}</lastmod><changefreq>weekly</changefreq><priority>1.0</priority></url>\n'
        f'</urlset>\n',
        encoding="utf-8",
    )
    (repo_dir / "index.html").write_text(
        '<!DOCTYPE html><html><head><meta http-equiv="refresh" content="0;url=../../" /></head><body><a href="../../">Reroute F-Droid Repository</a></body></html>\n',
        encoding="utf-8",
    )

    print("BUILD_FDROID_OK")
    print("REPO_URL:", REPO_URL)
    print("FINGERPRINT:", ks_info["fingerprint"])
    print("FINGERPRINT_COLON:", ks_info["fingerprint_colon"])
    print("FDROID_LINK:", qr_payload)
    print("OBTAINIUM_URL:", obtainium_redirect_url())
    print("APKS:", [(a["file_name"], a["versionName"], a["versionCode"], a["nativecode"], a["signer"][:12]) for a in apks])


if __name__ == "__main__":
    main()
