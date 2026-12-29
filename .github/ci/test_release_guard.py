import tempfile
import unittest
from pathlib import Path

from release_guard import (
    APP_ID, APK_NAME, apk_metadata, certificates, gradle_metadata,
    plan, verify_compatibility, verify_published, sha256,
)


def release(tag, *, draft=False, prerelease=False, assets=True):
    return {
        "tag_name": tag, "draft": draft, "prerelease": prerelease,
        "assets": [{"name": APK_NAME, "state": "uploaded", "size": 42, "digest": "sha256:" + "a" * 64}] if assets else [],
    }


def meta(name="14.1.0", code=1410, package=APP_ID):
    return {"package": package, "name": name, "code": code}


class ReleaseGuardTest(unittest.TestCase):
    def setUp(self):
        self.releases = [release("v12.0.0"), release("v14.0.0"), release("v13.0.0"), release("v99.0.0", prerelease=True)]

    def test_selects_greatest_stable_version_not_list_order(self):
        result = plan(meta(), self.releases)
        self.assertEqual(result["publish"], "true")
        self.assertEqual(result["previous_tag"], "v14.0.0")
        self.assertEqual(result["tag"], "v14.1.0")

    def test_same_version_does_not_replace_release(self):
        self.assertEqual(plan(meta("14.0.0", 1400), self.releases)["publish"], "false")
        self.assertEqual(plan(meta("14.0.0", 1401), self.releases)["publish"], "false")

    def test_downgrade_and_existing_draft_blocked(self):
        with self.assertRaises(ValueError):
            plan(meta("13.0.0", 1300), self.releases)
        with self.assertRaises(ValueError):
            plan(meta(), self.releases + [release("v14.1.0", draft=True)])

    def test_missing_baseline_or_asset_is_not_silently_ignored(self):
        with self.assertRaises(ValueError):
            plan(meta(), [])
        with self.assertRaises(ValueError):
            plan(meta(), [release("v14.0.0", assets=False)])

    def test_previous_tag_and_apk_versions_may_use_two_parts(self):
        self.assertEqual(plan(meta(), [release("v14.0")])["previous_tag"], "v14.0")
        verify_compatibility(meta(), meta("14.0", 1400), meta(), "v14.0.0", ["a"], ["a"])

    def test_manifest_and_signer_parsing(self):
        self.assertEqual(apk_metadata("package: name='com.example.vipfinance' versionCode='1410' versionName='14.1.0' platformBuildVersionName='16'\n"), meta())
        self.assertEqual(certificates("Signer #1 certificate SHA-256 digest: " + "A" * 64 + "\n"), ["a" * 64])
        self.assertEqual(certificates("  Signer #1 certificate #1 SHA-256 digest: " + ":".join(["AB"] * 32) + "\r\n"), ["ab" * 32])
        self.assertEqual(certificates("Signer (minSdkVersion=24, maxSdkVersion=35) certificate SHA-256 digest: " + "b" * 64 + "\n"), ["b" * 64])
        self.assertEqual(certificates("V2 Signer: certificate SHA-256 digest: 07ab966b50feefc33f82365a773b6fad897bc003c4f3390f33a0c23c56c933ed\n"), ["07ab966b50feefc33f82365a773b6fad897bc003c4f3390f33a0c23c56c933ed"])
        for invalid in ("unsigned", "Signer #1 public key SHA-256 digest: " + "a" * 64):
            with self.assertRaises(ValueError):
                certificates(invalid)

    def test_version_code_must_increase(self):
        verify_compatibility(meta(), meta("14.0.0", 1400), meta(), "v14.0.0", ["a"], ["a"])
        for code in (1400, 1300):
            with self.assertRaises(ValueError):
                verify_compatibility(meta(code=code), meta("14.0.0", 1400), meta(code=code), "v14.0.0", ["a"], ["a"])

    def test_wrong_package_source_version_or_signature_blocked(self):
        for candidate, expected, signers in (
            (meta(package="com.other.app"), meta(), ["a"]),
            (meta("14.2.0"), meta(), ["a"]),
            (meta(), meta(), ["b"]),
        ):
            with self.subTest(candidate=candidate, signers=signers):
                with self.assertRaises(ValueError):
                    verify_compatibility(candidate, meta("14.0.0", 1400), expected, "v14.0.0", signers, ["a"])

    def test_wrong_prior_tag_blocked(self):
        with self.assertRaises(ValueError):
            verify_compatibility(meta(), meta("13.0.0", 1300), meta(), "v14.0.0", ["a"], ["a"])

    def test_gradle_metadata(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "build.gradle"
            path.write_text('defaultConfig {\n applicationId "com.example.vipfinance"\n versionCode 1410\n versionName "14.1.0" // test\n}')
            self.assertEqual(gradle_metadata(path), meta())
            path.write_text(path.read_text().replace("14.1.0", "latest"))
            with self.assertRaises(ValueError):
                gradle_metadata(path)

    def test_published_asset_must_match_size_hash_url_and_audience(self):
        with tempfile.TemporaryDirectory() as d:
            apk = Path(d) / APK_NAME
            apk.write_bytes(b"signed test")
            data = release("v14.1.0")
            asset = data["assets"][0]
            asset.update(size=apk.stat().st_size, digest="sha256:" + sha256(apk), browser_download_url="https://github.com/test/repo/releases/download/v14.1.0/VIP-Finance.apk")
            verify_published(data, "v14.1.0", apk, "test/repo")
            data["draft"] = True
            with self.assertRaises(ValueError):
                verify_published(data, "v14.1.0", apk, "test/repo")
            data["draft"] = False
            asset["digest"] = "sha256:" + "b" * 64
            with self.assertRaises(ValueError):
                verify_published(data, "v14.1.0", apk, "test/repo")


if __name__ == "__main__":
    unittest.main()
