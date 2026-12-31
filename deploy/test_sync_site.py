"""Run on Linux with python3 -B -m unittest discover -s deploy."""
import hashlib
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import sync_site as site


def release(patch_number, data):
    return dict(versionName=f"1.1.{patch_number}", versionCode=10100 + patch_number,
                size=len(data), sha256=hashlib.sha256(data).hexdigest())


class SyncTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.current = self.root / "current"
        self.old = self.root / "release-old"
        self.old.mkdir()
        self.current.symlink_to(self.old.name)
        self.installed = release(1, b"old")
        manifest = self.old / "ukiyo.json"
        manifest.write_text(json.dumps(self.installed))
        apk = self.old / "ukiyo.apk"
        apk.write_bytes(b"old")
        self.page = site.build(apk, manifest).encode()
        (self.old / "index.html").write_bytes(self.page)
        self.payload = b"new release"
        self.latest = release(2, self.payload)
        self.urls = []

    def fetch(self, url, target, limit, **kwargs):
        self.urls.append(url)
        if url.endswith("ukiyo.json"):
            target.write_text(json.dumps(self.latest))
        else:
            offset = kwargs.get("offset", 0)
            target.write_bytes(self.payload[offset:offset + limit])

    def test_split_download_and_incomplete_range(self):
        data = bytes(range(251)) * 3000
        self.latest = release(2, data)
        self.payload = data[:-1]
        with self.assertRaises(ValueError):
            self.sync()
        self.assertEqual(self.current.resolve(), self.old)
        self.payload = data
        self.sync()
        self.assertEqual((self.current / "ukiyo.apk").read_bytes(), data)
        self.assertFalse(list(self.current.glob("*.part-*")))

    def sync(self, *, invalid=False, nginx_error=False):
        with patch.object(site, "fetch", self.fetch), \
             patch.object(site, "verify_apk", side_effect=ValueError if invalid else None), \
             patch.object(site, "check_served", side_effect=RuntimeError if nginx_error else None):
            site.sync(self.root)

    def test_new_release_and_idempotence(self):
        self.sync()
        self.assertEqual(self.urls[-1], f"{site.RELEASES}/download/v1.1.2/Ukiyo.apk")
        self.assertEqual((self.current / "ukiyo.apk").read_bytes(), self.payload)
        self.assertFalse(self.old.exists())
        self.assertIn(b"v1.1.2", (self.current / "index.html").read_bytes())
        active = self.current.resolve()
        (self.root / "release-interrupted").mkdir()
        (self.root / "other").mkdir()
        self.sync()
        self.assertEqual(list(self.root.glob("release-*")), [active])
        self.assertTrue((self.root / "other").exists())
        self.assertEqual(active, self.current.resolve())
        self.assertEqual(len(self.urls), 3)

    def test_reject_rollback_or_replacement(self):
        for info in (release(0, self.payload), release(1, self.payload),
                     dict(self.latest, versionCode=10103), dict(self.latest, size=2**29)):
            self.latest = info
            with self.assertRaises(ValueError):
                self.sync()
        self.assertEqual(self.current.resolve(), self.old)
        self.assertTrue(all(url.endswith("ukiyo.json") for url in self.urls))

    def test_invalid_bytes_signature_and_nginx_rollback(self):
        for data in (b"short", b"x" * self.latest["size"]):
            self.payload = data
            with self.assertRaises(ValueError):
                self.sync()
        self.payload = b"new release"
        with self.assertRaises(ValueError):
            self.sync(invalid=True)
        with self.assertRaises(RuntimeError):
            self.sync(nginx_error=True)
        self.assertEqual(self.current.resolve(), self.old)
        self.assertEqual((self.current / "index.html").read_bytes(), self.page)
        self.assertEqual((self.current / "ukiyo.apk").read_bytes(), b"old")
        self.assertEqual(list(self.root.glob("release-*")), [self.old])

    def test_same_version_repairs_missing_files(self):
        self.latest = self.installed
        self.payload = b"old"
        (self.current / "index.html").unlink()
        self.sync()
        self.assertEqual(len(self.urls), 1)
        (self.current / "ukiyo.apk").unlink()
        self.sync()
        self.assertEqual((self.current / "ukiyo.apk").read_bytes(), b"old")
        self.assertEqual((self.current / "index.html").read_bytes(), self.page)

    def test_require_official_signer_and_package(self):
        cert = f"Signer #1 certificate SHA-256 digest: {site.SIGNER}\n"
        name = f"package: name='{site.PACKAGE}' versionCode='10102' versionName='1.1.2'"
        for outputs in [("wrong signer", name), (cert + cert, name),
                        (cert, name.replace("ukiyo", "other")), (cert, name.replace("10102", "10101"))]:
            with patch.object(site.subprocess, "check_output", side_effect=outputs):
                with self.assertRaises(ValueError):
                    site.verify_apk("test.apk", self.latest)
        with patch.object(site.subprocess, "check_output", side_effect=[cert, name]):
            site.verify_apk("test.apk", self.latest)
