"""Run the pinned NeoForge profile offline using already checked Mojang downloads."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import zipfile
from prepare_server import ROOT, INSTALLER, INSTANCE, LIBRARIES, GAME, valid


def library(coordinate):
    name, _, extension = coordinate.partition('@')
    group, artifact, version, *classifier = name.split(':')
    filename = '-'.join([artifact, version, *classifier]) + '.' + (extension or 'jar')
    return LIBRARIES / group.replace('.', '/') / artifact / version / filename


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('side', choices=('client', 'server'))
    args = parser.parse_args()
    side = args.side
    java = Path(os.environ['JAVA_HOME']) / 'bin/java.exe'
    if hashlib.sha256(INSTALLER.read_bytes()).hexdigest() != 'd28391536577dac1613a617216fec6f5c6b7fa6d439e27ca55e833b027f5a5cf':
        raise ValueError('Installer checksum mismatch')
    with zipfile.ZipFile(INSTALLER) as jar:
        profile = json.loads(jar.read('install_profile.json'))
        binpatch = ROOT / '.toolchain' / (side + '.lzma')
        binpatch.write_bytes(jar.read('data/' + side + '.lzma'))
    metadata = json.loads((ROOT / 'audit/minecraft-1.21.1.json').read_text())
    game = GAME / (side + '.jar')
    mappings = GAME / (side + '_mappings.txt')
    for path, key in ((game, side), (mappings, side + '_mappings')):
        if not valid(path, metadata['downloads'][key]['sha1']):
            raise ValueError(path)
    substitutions = {key: value[side] for key, value in profile['data'].items()}
    substitutions.update(BINPATCH=str(binpatch), MINECRAFT_JAR=str(game), ROOT=str(INSTANCE),
                         INSTALLER=str(INSTALLER), SIDE=side)
    def resolve(value):
        for key, replacement in substitutions.items():
            value = value.replace('{' + key + '}', replacement)
        return str(library(value[1:-1])) if value.startswith('[') else value

    for step in profile['processors']:
        if side not in step.get('sides', ['client', 'server']):
            continue
        arguments = [resolve(a) for a in step['args']]
        if 'DOWNLOAD_MOJMAPS' in arguments:
            dest = Path(resolve('{MOJMAPS}'))
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(mappings, dest)
            continue
        tool = library(step['jar'])
        with zipfile.ZipFile(tool) as jar:
            manifest = jar.read('META-INF/MANIFEST.MF').decode().replace('\r\n ', '')
        entry = next(line.split(': ', 1)[1] for line in manifest.splitlines() if line.startswith('Main-Class: '))
        cp = os.pathsep.join(str(p) for p in [tool, *map(library, step['classpath'])])
        print(f'Running {step["jar"]} for {side}', flush=True)
        subprocess.run([str(java), '-cp', cp, entry, *arguments], cwd=INSTANCE, check=True)
    print(f'Installed NeoForge 21.1.236 ({side})', flush=True)


if __name__ == '__main__':
    main()
