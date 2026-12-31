"""Bundle the public site into one HTML file for Nginx's existing exact routes."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import re


SITE = Path(__file__).resolve().parents[1] / "web"


def load_manifest(manifest):
    if manifest.stat().st_size > 8192:
        raise ValueError("Release manifest too large")
    info = json.loads(manifest.read_text(encoding="utf-8"))
    version = info["versionName"]
    if not re.fullmatch(r"[1-9][0-9]{0,4}(?:\.(?:0|[1-9][0-9]?)){2}", version):
        raise ValueError("Invalid release version")
    major, minor, patch = map(int, version.split("."))
    if type(info["versionCode"]) is not int or info["versionCode"] != major * 10000 + minor * 100 + patch:
        raise ValueError("Version code mismatch")
    if type(info["size"]) is not int or not 0 < info["size"] <= 256 * 1024**2:
        raise ValueError("Invalid APK size")
    if not re.fullmatch("[0-9a-f]{64}", info["sha256"]):
        raise ValueError("Invalid APK digest")
    return info


def matches(apk, info):
    if not apk.is_file() or apk.stat().st_size != info["size"]:
        return False
    digest = hashlib.sha256()
    with apk.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest() == info["sha256"]


def build(apk, manifest):
    info = load_manifest(manifest)
    if not matches(apk, info):
        raise ValueError("APK does not match the release manifest")
    version, size = info["versionName"], info["size"]

    html = (SITE / "index.html").read_text(encoding="utf-8")
    css = (SITE / "site.css").read_text(encoding="utf-8")
    js = (SITE / "site.js").read_text(encoding="utf-8")
    if html.count('<div class="version">') != 1 or 'href="/ukiyo.apk"' not in html:
        raise ValueError("Missing download link or release metadata slot")
    html = html.replace('<link rel="stylesheet" href="site.css">', f"<style>\n{css}</style>")
    html = html.replace('<script src="site.js"></script>', f"<script>\n{js}</script>")
    for name in ("nightfall.webp", "journey.webp", "orbit.svg", "scan.svg"):
        mime = "image/svg+xml" if name.endswith(".svg") else "image/webp"
        data = base64.b64encode((SITE / name).read_bytes()).decode("ascii")
        html = html.replace(f'"{name}"', f'"data:{mime};base64,{data}"')

    release = f'<a href="https://github.com/zolarly/Ukiyo/releases/tag/v{version}">v{version}</a>'
    return html.replace('<div class="version">', f'<div class="version">{release}<i></i>{size / 1048576:.2f} MB<i></i>')


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if args.output.resolve() in (args.apk.resolve(), args.manifest.resolve(), SITE / "index.html"):
        parser.error("Use a separate output file")
    args.output.write_bytes(build(args.apk, args.manifest).encode("utf-8"))
