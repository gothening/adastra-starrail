"""Launch an offline test identity in its own project directory (localhost only)."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import uuid
import zipfile
from prepare_server import ROOT, INSTALLER, LIBRARIES
from prepare_client import ASSETS


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('name', choices=('ExpressOne', 'ExpressTwo', 'ExpressSolo'))
    args = parser.parse_args()
    home = ROOT/'run'/args.name
    mods = home/'mods'
    mods.mkdir(parents=True, exist_ok=True)
    for jar in [*ROOT.glob('libs/*.jar'), *ROOT.glob('build/libs/adastra_starrail-*.jar'), *ROOT.glob('build/qa/*.jar')]:
        if not jar.name.endswith('-sources.jar'):
            shutil.copyfile(jar, mods/jar.name)
    with zipfile.ZipFile(INSTALLER) as z:
        profile = json.loads(z.read('version.json'))
    vanilla = json.loads((ROOT/'audit/minecraft-1.21.1.json').read_text())
    by_name = {}
    for lib in [*vanilla['libraries'], *profile['libraries']]:
        path = lib['downloads']['artifact']['path']
        if 'natives-' in path and not path.endswith('-natives-windows.jar'):
            continue
        group, artifact, version, *classifier = lib['name'].split(':')
        by_name[group,artifact,*classifier] = LIBRARIES/path
    paths = list(by_name.values())
    for p in paths:
        if not p.is_file():
            raise FileNotFoundError(p)
    # Native libraries are extracted by LWJGL from its published native JARs.
    cp = os.pathsep.join(map(str,paths))
    version = 'neoforge-21.1.236'
    jvm = [s.replace('${library_directory}',str(LIBRARIES)).replace('${version_name}',version)
           .replace('${classpath_separator}',os.pathsep) for s in profile['arguments']['jvm']]
    digest = hashlib.md5(('OfflinePlayer:'+args.name).encode()).digest()
    identity = uuid.UUID(bytes=digest,version=3)
    game = ['--gameDir',str(home),'--assetsDir',str(ASSETS),'--assetIndex','17','--version',version,
            '--accessToken','0','--uuid',str(identity),'--username',args.name,'--userType','legacy',
            '--width','960','--height','540',*profile['arguments']['game']]
    if args.name=='ExpressSolo':
        game += ['--quickPlaySingleplayer','Validation']
    else:
        game += ['--quickPlayMultiplayer','127.0.0.1:25585']
    (home/'options.txt').write_text('lang:zh_cn\nrenderDistance:4\nsimulationDistance:4\nmaxFps:35\nfullscreen:false\npauseOnLostFocus:false\ntutorialStep:none\nskipMultiplayerWarning:true\nonboardAccessibility:false\n',encoding='utf-8')
    cmd=['-Xmx2G','-Dfile.encoding=UTF-8','-Djava.net.preferIPv4Stack=true',
         '-Dsun.net.client.defaultConnectTimeout=5000','-Dsun.net.client.defaultReadTimeout=5000',
         *jvm,'-cp',cp,profile['mainClass'],*game]
    argfile=home/'launch.args'
    argfile.write_text('\n'.join('"'+s.replace('\\','/')+'"' for s in cmd)+'\n',encoding='utf-8')
    java = Path(os.environ['JAVA_HOME'])/'bin/java.exe'
    with (ROOT/'audit'/f'client-{args.name}.log').open('wb') as log:
        result=subprocess.run([str(java),'@'+str(argfile)],cwd=home,stdout=log,stderr=subprocess.STDOUT,timeout=210)
    raise SystemExit(result.returncode)


if __name__ == '__main__':
    main()
