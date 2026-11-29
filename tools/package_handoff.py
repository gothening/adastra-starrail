"""Create and verify a lightweight source handoff and optional test-world archive."""
from pathlib import Path
import hashlib
import json
import zipfile

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "delivery"
PREFIX = "Ad_Astra_StarRail"


def digest(data):
    return hashlib.sha256(data).hexdigest()


def main():
    OUTPUT.mkdir(exist_ok=True)
    included = {}
    def add(path, destination=None):
        if path.is_file():
            included[destination or path.relative_to(ROOT).as_posix()] = path.read_bytes()
    for directory in ("src", "assets-src", "tests", "tools", "gradle",
                      "Ad_Astra_StarRail_Development_Docs", "handoff"):
        for path in (ROOT / directory).rglob("*"):
            if "__pycache__" not in path.parts and path.name not in ("environment-report.json", "files-sha256.json"):
                add(path)
    for pattern in ("*.md", "*.gradle", "gradle.properties", "gradlew", "gradlew.bat", ".gitignore"):
        for path in ROOT.glob(pattern):
            add(path)
    for name in ("adastra-1.21.1-1.16.26-neoforge.jar", "VNDialog-1.0.6-1.21.1.jar"):
        add(ROOT / "libs" / name)
    for path in (ROOT / "build/libs").glob("*.jar"):
        add(path, "dist/" + path.name)
    for path in (ROOT / "audit").glob("*"):
        if path.suffix in (".log", ".txt"):
            add(path)
    for path in (ROOT / "audit/evidence").glob("*.txt"):
        add(path)
    add(ROOT / "audit/minecraft-1.21.1.json")
    for name in ("ExpressOne", "ExpressTwo", "ExpressSolo"):
        for path in (ROOT / "run" / name / "screenshots").glob("*.png"):
            add(path)
    manifest = [{"path": name, "size": len(data), "sha256": digest(data)}
                for name, data in sorted(included.items())]
    included["handoff/files-sha256.json"] = (json.dumps(manifest, indent=2) + "\n").encode()
    main_zip = OUTPUT / "Ad_Astra_StarRail_Handoff_2026-11-10.zip"
    with zipfile.ZipFile(main_zip, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for name, data in sorted(included.items()):
            archive.writestr(PREFIX + "/" + name, data)
    with zipfile.ZipFile(main_zip) as archive:
        assert archive.testzip() is None
        for item in manifest:
            assert digest(archive.read(PREFIX + "/" + item["path"])) == item["sha256"]

    world_zip = OUTPUT / "Ad_Astra_StarRail_Test_Worlds_2026-11-10.zip"
    worlds = ("run/independent-server/validation", "run/independent-waystones/validation",
              "run/independent-clients/validation", "run/ExpressSolo/saves/Validation")
    world_manifest = []
    with zipfile.ZipFile(world_zip, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for directory in worlds:
            for path in sorted((ROOT / directory).rglob("*")):
                if path.is_file() and path.name != "session.lock":
                    data = path.read_bytes()
                    name = path.relative_to(ROOT).as_posix()
                    archive.writestr(PREFIX + "/" + name, data)
                    world_manifest.append({"path": name, "sha256": digest(data), "size": len(data)})
        archive.writestr(PREFIX + "/handoff/worlds-sha256.json", json.dumps(world_manifest, indent=2))
    with zipfile.ZipFile(world_zip) as archive:
        assert archive.testzip() is None
        for item in world_manifest:
            assert digest(archive.read(PREFIX + "/" + item["path"])) == item["sha256"]
    sums = "".join(f"{digest(p.read_bytes())}  {p.name}\n" for p in (main_zip, world_zip))
    (OUTPUT / "SHA256SUMS.txt").write_text(sums, encoding="ascii")
    for path in (main_zip, world_zip):
        print(f"PASS {path.name}: {path.stat().st_size:,} bytes")
    print(f"PASS {len(manifest)} project files and {len(world_manifest)} world files verified.")


if __name__ == "__main__":
    main()
