"""Generate Xcode inputs from the selected mobile profile and optional local SDK configuration."""
import argparse
import os
from pathlib import Path
import plistlib
import re
from urllib.parse import urlsplit

IOS = Path(__file__).resolve().parents[1]
BUNDLE_ID = "com.myscoutee.mobile"


def configure(directory, profile, origin, store_id=""):
    parts = urlsplit(origin)
    local = profile == "local" and parts.hostname in ("localhost", "127.0.0.1", "::1")
    if (not parts.hostname or parts.username is not None or parts.password is not None
            or parts.query or parts.fragment or parts.path not in ("", "/")
            or (parts.scheme != "https" and not (parts.scheme == "http" and local))
            or parts.port == 0 or re.search(r"[\s\\$]", origin)):
        raise ValueError("MOBILE_ORIGIN must be an HTTPS origin or local HTTP loopback")
    info = plistlib.loads((directory / "MyScoutee/Info.plist").read_bytes())
    info["MobileOrigin"] = origin.rstrip("/") + "/"
    if store_id:
        if not re.fullmatch(r"[1-9][0-9]{0,17}", store_id):
            raise ValueError("IOS_APP_STORE_ID must be the numeric App Store ID")
        info["AppStoreID"] = store_id
    if local:
        info["NSAppTransportSecurity"] = {"NSAllowsLocalNetworking": True}
    config = directory / "GoogleService-Info.plist"
    sdk = None
    schemes = []
    if config.exists():
        sdk = plistlib.loads(config.read_bytes())
        if sdk.get("BUNDLE_ID") != BUNDLE_ID:
            raise ValueError("Firebase BUNDLE_ID must match " + BUNDLE_ID)
        for key in ("PROJECT_ID", "GOOGLE_APP_ID", "GCM_SENDER_ID", "API_KEY"):
            if not isinstance(sdk.get(key), str) or not sdk[key].strip():
                raise ValueError("Missing Firebase " + key)
        if sdk.get("CLIENT_ID"):
            reverse = ".".join(reversed(sdk["CLIENT_ID"].split(".")))
            if sdk.get("REVERSED_CLIENT_ID") != reverse:
                raise ValueError("Invalid Firebase REVERSED_CLIENT_ID")
            schemes.append(reverse)
    facebook = directory / "Facebook.plist"
    if facebook.exists():
        fb = plistlib.loads(facebook.read_bytes())
        if not str(fb.get("FacebookAppID", "")).isdigit() or not fb.get("FacebookClientToken"):
            raise ValueError("Facebook.plist needs FacebookAppID and FacebookClientToken")
        info["FacebookAppID"] = str(fb["FacebookAppID"])
        info["FacebookClientToken"] = fb["FacebookClientToken"]
        info["FacebookDisplayName"] = "MyScoutee"
        info["LSApplicationQueriesSchemes"] = ["fbapi", "fbauth2", "fb-messenger-share-api"]
        schemes.append("fb" + info["FacebookAppID"])
    if schemes:
        info["CFBundleURLTypes"] = [{"CFBundleTypeRole": "Editor", "CFBundleURLSchemes": schemes}]
    resources = directory / "build/AppResources"
    resources.mkdir(parents=True, exist_ok=True)
    target = resources / config.name
    if sdk:
        target.write_bytes(plistlib.dumps(sdk))
    else:
        target.unlink(missing_ok=True)
    (directory / "build/Info.plist").write_bytes(plistlib.dumps(info))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("profile", choices=["local", "dev", "prod"])
    args = parser.parse_args()
    defaults = (IOS.parent / "android" / (".env." + args.profile)).read_text().splitlines()
    default = next(line.split("=", 1)[1] for line in defaults if line.startswith("MOBILE_ORIGIN="))
    configure(IOS, args.profile, os.getenv("MOBILE_ORIGIN", default), os.getenv("IOS_APP_STORE_ID", ""))
