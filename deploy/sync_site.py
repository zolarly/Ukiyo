"""Mirror a signed Ukiyo release. Run via ukiyo-site.service on Linux."""
from concurrent.futures import ThreadPoolExecutor
import fcntl
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

from build_site import build, load_manifest, matches

STATE = Path("/var/lib/ukiyo-site")
RELEASES = "https://github.com/zolarly/Ukiyo/releases"
PACKAGE = "io.github.zolarly.ukiyo"
SIGNER = "fda72f8ce248491c361b4200cca6f87cb0f0a0bf7b28f0bcdc9dc01fe4079b03"


def fetch(url, path, limit, *, local=False, offset=None):
    # All requests are HTTPS, including redirects to GitHub's release storage.
    options = (["--resolve", "zolarly.site:443:127.0.0.1", "--noproxy", "*",
                "--max-time", "30"] if local else
               ["--location", "--max-redirs", "6", "--connect-timeout", "20",
                "--max-time", "180", "--speed-limit", "512", "--speed-time", "45",
                "--retry", "2", "--retry-delay", "5", "--retry-all-errors"])
    if offset is not None:
        options += ["--http1.1", "--range", f"{offset}-{offset + limit - 1}"]
    subprocess.run(["curl", "--disable", "--fail", "--silent", "--show-error",
                    "--proto", "=https", "--proto-redir", "=https", *options,
                    "--max-filesize", str(limit), "--output", str(path), url], check=True)


def download_apk(url, apk, size):
    # A dropped CDN connection only costs one part. At most 16 parts per release.
    chunk = max(256 * 1024, (size + 15) // 16)
    if size <= chunk:
        fetch(url, apk, size)
        return

    def download_part(start):
        length = min(chunk, size - start)
        part = apk.with_suffix(f".part-{start}")
        fetch(url, part, length, offset=start)
        if part.stat().st_size != length:
            raise ValueError("Incomplete APK range")
        return part

    # map returns paths in request order, even when responses arrive out of order.
    with ThreadPoolExecutor(max_workers=4) as pool, apk.open("wb") as output:
        for part in pool.map(download_part, range(0, size, chunk)):
            with part.open("rb") as data:
                shutil.copyfileobj(data, output)
            part.unlink()


def verify_apk(apk, info):
    signature = subprocess.check_output(
        ["apksigner", "verify", "--print-certs", str(apk)], text=True)
    signers = re.findall(r"^Signer #\d+ certificate SHA-256 digest: (\S+)", signature, re.M)
    if signers != [SIGNER]:
        raise ValueError("Unexpected signing certificate")
    badging = subprocess.check_output(["aapt", "dump", "badging", str(apk)],
                                      text=True, errors="replace")
    package = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",
                        badging, re.M)
    if not package or package.groups() != (PACKAGE, str(info["versionCode"]), info["versionName"]):
        raise ValueError("Package or version does not match release")


def check_served(html, info):
    with tempfile.TemporaryDirectory() as tmp:
        response = Path(tmp) / "response"
        fetch("https://zolarly.site/", response, len(html), local=True)
        if response.read_bytes() != html:
            raise RuntimeError("Nginx returned a different homepage")
        fetch("https://zolarly.site/ukiyo.apk", response, info["size"], local=True)
        if not matches(response, info):
            raise RuntimeError("Nginx returned a different APK")


def activate(current, target):
    # Both Nginx paths pass through this one pointer on the same filesystem.
    link = current.with_name(".next")
    link.unlink(missing_ok=True)
    link.symlink_to(target.name, target_is_directory=True)
    os.replace(link, current)


def prune(root, active):
    # Only release directories created by this mirror, never uploads or other sites.
    for old in root.glob("release-*"):
        if old != active and old.is_dir() and not old.is_symlink():
            shutil.rmtree(old)


def sync(root):
    current = root / "current"
    previous = current.resolve(strict=True)
    installed = load_manifest(previous / "ukiyo.json")
    stage = Path(tempfile.mkdtemp(prefix="release-", dir=root))
    try:
        manifest = stage / "ukiyo.json"
        fetch(f"{RELEASES}/latest/download/ukiyo.json", manifest, 8192)
        info = load_manifest(manifest)
        version = info["versionName"]
        if info["versionCode"] < installed["versionCode"]:
            raise ValueError("Refusing downgrade")
        same = info["versionCode"] == installed["versionCode"]
        if same and info["sha256"] != installed["sha256"]:
            raise ValueError("Refusing replaced release")

        apk = stage / "ukiyo.apk"
        reuse = same and matches(previous / apk.name, info)
        if reuse:
            os.link(previous / apk.name, apk)
        else:
            print(f"Downloading v{version}, {info['size']} bytes", flush=True)
            download_apk(f"{RELEASES}/download/v{version}/Ukiyo.apk", apk, info["size"])

        html = build(apk, manifest).encode("utf-8")
        verify_apk(apk, info)
        page = previous / "index.html"
        if reuse and page.is_file() and page.read_bytes() == html:
            check_served(html, info)
            print(f"v{version} already in sync")
        else:
            (stage / "index.html").write_bytes(html)
            stage.chmod(0o755)
            for file in stage.iterdir():
                file.chmod(0o644)
            activate(current, stage)
            try:
                check_served(html, info)
            except Exception:
                activate(current, previous)
                raise
            print(f"Published v{version}, SHA-256 {info['sha256']}")
    finally:
        if current.resolve() != stage:
            shutil.rmtree(stage)

    prune(root, current.resolve(strict=True))


if __name__ == "__main__":
    with (STATE / ".sync.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        sync(STATE)
