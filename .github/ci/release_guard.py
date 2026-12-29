"""Fail-closed checks for publishing a signed VIP Finance Android update."""
import argparse
import hashlib
import json
import re
import subprocess
from pathlib import Path

APP_ID = "com.example.vipfinance"
APK_NAME = "VIP-Finance.apk"


def version_tuple(text):
    match = re.fullmatch(r"v?(\d+)\.(\d+)(?:\.(\d+))?", text)
    if not match:
        raise ValueError(f"Unrecognized stable release version: {text!r}")
    return tuple(int(part or 0) for part in match.groups())


def gradle_metadata(path):
    text = Path(path).read_text(encoding="utf-8")
    fields = {
        "package": r'^\s*applicationId\s+["\']([^"\']+)["\']',
        "code": r"^\s*versionCode\s+(\d+)\b",
        "name": r'^\s*versionName\s+["\']([^"\']+)["\']',
    }
    result = {}
    for key, pattern in fields.items():
        matches = re.findall(pattern, text, re.MULTILINE)
        if len(matches) != 1:
            raise ValueError(f"Expected exactly one literal {key} in build.gradle")
        result[key] = matches[0]
    result["code"] = int(result["code"])
    if result["package"] != APP_ID or result["code"] <= 0:
        raise ValueError("Invalid applicationId or versionCode")
    if not re.fullmatch(r"(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)", result["name"]):
        raise ValueError("New versionName must be numeric MAJOR.MINOR.PATCH")
    return result


def uploaded_apk(release):
    assets = [a for a in release.get("assets", []) if a.get("name") == APK_NAME]
    if len(assets) != 1 or assets[0].get("state") != "uploaded" or assets[0].get("size", 0) <= 0:
        raise ValueError(f'{release.get("tag_name")} is missing its uploaded {APK_NAME}')
    return assets[0]


def sha256(path):
    with open(path, "rb") as file:
        return hashlib.file_digest(file, "sha256").hexdigest()


def check_asset_bytes(asset_size, asset_digest, path):
    if Path(path).stat().st_size != int(asset_size):
        raise ValueError("APK size differs from GitHub release metadata")
    if asset_digest and asset_digest != "sha256:" + sha256(path):
        raise ValueError("APK hash differs from GitHub release metadata")


def plan(metadata, releases):
    stable = [r for r in releases if not r.get("draft") and not r.get("prerelease")]
    if not stable:
        raise ValueError("No previous stable release found; refusing to publish without a compatibility baseline")
    # Match the app's numeric version comparison, not chronological release order.
    previous = max(stable, key=lambda r: version_tuple(r["tag_name"]))
    old_version = version_tuple(previous["tag_name"])
    new_version = version_tuple(metadata["name"])
    tag = "v" + metadata["name"]
    base = {"publish": "false", "version": metadata["name"], "version_code": metadata["code"], "tag": tag}
    if new_version < old_version:
        raise ValueError(f"{tag} is older than published {previous['tag_name']}")
    if new_version == old_version:
        uploaded_apk(previous)
        return base
    if any(r["tag_name"] == tag for r in releases):
        raise ValueError(f"A release already exists for {tag}; refusing to replace it")
    asset = uploaded_apk(previous)
    return {
        **base, "publish": "true", "previous_tag": previous["tag_name"],
        "previous_size": asset["size"], "previous_digest": asset.get("digest") or "",
    }


def read_release_pages(path):
    data = json.loads(Path(path).read_text())
    if not isinstance(data, list):
        raise ValueError("Invalid releases response")
    if data and all(isinstance(page, list) for page in data):
        return [r for page in data for r in page]
    if all(isinstance(r, dict) for r in data):
        return data
    raise ValueError("Invalid paginated releases response")


def apk_metadata(badging):
    first_line = next((line for line in badging.splitlines() if line.startswith("package:")), "")
    fields = dict(re.findall(r"(\w+)='([^']*)'", first_line))
    if not {"name", "versionCode", "versionName"} <= fields.keys():
        raise ValueError("APK package metadata not found")
    return {"package": fields["name"], "code": int(fields["versionCode"]), "name": fields["versionName"]}


def certificates(output):
    digests = re.findall(r"^[ \t]*(?:Signer(?:[ \t]+#\d+|[ \t]+\([^\r\n]+\))?|V(?:1|2|3(?:\.1)?|4)[ \t]+Signer(?:[ \t]+#\d+)?:)[ \t]+certificate(?:[ \t]+#\d+)?[ \t]+SHA-256[ \t]+digest:[ \t]*([0-9a-fA-F:]+)[ \t]*\r?$", output, re.MULTILINE)
    normalized = [digest.lower().replace(":", "") for digest in digests]
    if not normalized or any(len(digest) != 64 for digest in normalized):
        raise ValueError("No valid signing certificate SHA-256 found")
    return sorted(normalized)


def verify_compatibility(candidate, previous, expected, old_tag, candidate_cert, previous_cert):
    if candidate != expected:
        raise ValueError(f"Signed APK metadata {candidate} differs from source {expected}")
    if previous["package"] != APP_ID or candidate["package"] != APP_ID:
        raise ValueError("APK applicationId changed")
    if version_tuple(previous["name"]) != version_tuple(old_tag):
        raise ValueError("Previous APK versionName disagrees with its published tag")
    if candidate["code"] <= previous["code"] or version_tuple(candidate["name"]) <= version_tuple(previous["name"]):
        raise ValueError("New APK must increase both Android versionCode and versionName")
    if not candidate_cert or candidate_cert != previous_cert:
        raise ValueError("Signing certificate differs from previous published APK")


def run_tool(tool, *args):
    return subprocess.check_output([str(tool), *map(str, args)], text=True)


def verify_apks(args):
    build_tools = Path(args.build_tools)
    check_asset_bytes(args.previous_size, args.previous_digest, args.previous)
    old = apk_metadata(run_tool(build_tools / "aapt", "dump", "badging", args.previous))
    new = apk_metadata(run_tool(build_tools / "aapt", "dump", "badging", args.candidate))
    old_output = run_tool(build_tools / "apksigner", "verify", "--print-certs", args.previous)
    new_output = run_tool(build_tools / "apksigner", "verify", "--print-certs", args.candidate)
    # These public certificate fingerprints are already embedded in the APKs.
    # Log both successful verification outputs to diagnose SDK output-format changes.
    print("Previous APK apksigner verification:\n" + old_output)
    print("Candidate APK apksigner verification:\n" + new_output)
    old_signers = certificates(old_output)
    new_signers = certificates(new_output)
    verify_compatibility(new, old, gradle_metadata(args.gradle), args.previous_tag, new_signers, old_signers)
    print(f"Verified package, signature continuity and version upgrade: {old['name']} ({old['code']}) -> {new['name']} ({new['code']})")


def verify_published(release, tag, apk, repository):
    if release.get("tag_name") != tag or release.get("draft") or release.get("prerelease"):
        raise ValueError("Release is not the expected public stable tag")
    asset = uploaded_apk(release)
    check_asset_bytes(asset["size"], asset.get("digest"), apk)
    expected_url = f"https://github.com/{repository}/releases/download/{tag}/{APK_NAME}"
    if asset.get("browser_download_url") != expected_url:
        raise ValueError("Unexpected APK download URL")
    print(f"Published {tag} with matching APK: {expected_url}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    p = commands.add_parser("plan")
    for key in ("gradle", "releases", "output"):
        p.add_argument(key)
    p = commands.add_parser("verify-apks")
    for key in ("gradle", "build_tools", "previous", "candidate", "previous_tag", "previous_size", "previous_digest"):
        p.add_argument(key)
    p = commands.add_parser("verify-published")
    for key in ("release", "tag", "apk", "repository"):
        p.add_argument(key)
    args = parser.parse_args()
    if args.command == "plan":
        result = plan(gradle_metadata(args.gradle), read_release_pages(args.releases))
        with open(args.output, "a", encoding="utf-8") as file:
            for key, value in result.items():
                file.write(f"{key}={value}\n")
        if result["publish"] == "false":
            print(f"::notice::{result['tag']} already published; no APK will be replaced. Bump versionName and versionCode for a new release.")
        else:
            print(f"Candidate {result['tag']}; baseline {result['previous_tag']}")
    elif args.command == "verify-apks":
        verify_apks(args)
    else:
        verify_published(json.loads(Path(args.release).read_text()), args.tag, args.apk, args.repository)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError, subprocess.CalledProcessError) as error:
        raise SystemExit(f"Release guard: {error}")
