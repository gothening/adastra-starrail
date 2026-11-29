"""Stage the official NeoForge installer's inputs in a fresh project-local instance."""
import argparse
import hashlib
import json
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import shutil
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
INSTANCE = ROOT / "run/independent-server"
LIBRARIES = INSTANCE / "libraries"
GAME = ROOT / "audit/build-mirror"
INSTALLER = ROOT / ".toolchain/neoforge-installer.jar"
CACHE = ROOT / ".gradle-user-home/caches/modules-2/files-2.1"


def valid(path, expected):
    return path.is_file() and hashlib.sha1(path.read_bytes()).hexdigest() == expected


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--proxy")
    args = parser.parse_args()
    if hashlib.sha256(INSTALLER.read_bytes()).hexdigest() != "d28391536577dac1613a617216fec6f5c6b7fa6d439e27ca55e833b027f5a5cf":
        raise ValueError("NeoForge installer checksum mismatch")
    with zipfile.ZipFile(INSTALLER) as jar:
        entries = {}
        for name in ("install_profile.json", "version.json"):
            for library in json.loads(jar.read(name))["libraries"]:
                artifact = library["downloads"]["artifact"]
                entries[artifact["path"]] = (library["name"], artifact)

    def stage(entry):
        coordinate, artifact = entry
        dest = LIBRARIES / artifact["path"]
        dest.parent.mkdir(parents=True, exist_ok=True)
        expected = artifact["sha1"]
        if valid(dest, expected):
            return
        group, name, version = coordinate.split(":")[:3]
        cached = CACHE / group / name / version.split("@")[0] / expected / dest.name
        if valid(cached, expected):
            shutil.copyfile(cached, dest)
            return
        local = ROOT / 'libs/maven' / artifact["path"]
        if valid(local, expected):
            shutil.copyfile(local, dest)
            return
        tmp = dest.with_suffix(".part")
        command = ["curl.exe", "-fsSL", "--retry", "2", "--max-time", "90"]
        if args.proxy:
            command.extend(["--proxy", args.proxy])
        url = artifact["url"]
        if url.startswith("https://libraries.minecraft.net/") and not artifact["path"].startswith("com/mojang/"):
            url = "https://repo.maven.apache.org/maven2/" + artifact["path"]
        subprocess.run(command + [url, "-o", str(tmp)], check=True)
        if not valid(tmp, expected):
            raise ValueError(f"{dest.name} checksum mismatch")
        tmp.replace(dest)

    with ThreadPoolExecutor(max_workers=8) as pool:
        list(pool.map(stage, entries.values()))
    for source, relative, sha1 in (
        ("server.jar", "net/minecraft/server/1.21.1/server-1.21.1.jar", "59353fb40c36d304f2035d51e7d6e6baa98dc05c"),
        ("server_mappings.txt", "net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-mappings.txt", "03f8985492bda0afc0898465341eb0acef35f570"),
    ):
        if not valid(GAME / source, sha1):
            raise ValueError(source)
        dest = LIBRARIES / relative
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(GAME / source, dest)
    print(f"Verified {len(entries)} installer dependencies and two Mojang inputs.")


if __name__ == "__main__":
    main()
