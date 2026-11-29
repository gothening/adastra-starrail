"""Run one isolated project-local server using the verified NeoForge installation."""
import argparse
import os
import shutil
import subprocess
from prepare_server import ROOT, INSTANCE, LIBRARIES


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode',choices=('standard','waystones','clients'))
    args=parser.parse_args()
    home=INSTANCE if args.mode=='standard' else ROOT/'run'/('independent-'+args.mode)
    mods=home/'mods'
    mods.mkdir(parents=True,exist_ok=True)
    accepted=(INSTANCE/'eula.txt').read_text().splitlines()
    if 'eula=true' not in accepted:
        raise RuntimeError('The isolated test server requires explicit EULA acceptance.')
    if home!=INSTANCE:
        shutil.copyfile(INSTANCE/'eula.txt',home/'eula.txt')
    artifacts=[*ROOT.glob('libs/*.jar'),*ROOT.glob('build/libs/adastra_starrail-*.jar')]
    if args.mode=='waystones':
        artifacts.extend(ROOT.glob('libs/optional/*.jar'))
    if args.mode=='clients':
        artifacts.extend(ROOT.glob('build/qa/*.jar'))
    for jar in artifacts:
        if not jar.name.endswith('-sources.jar'):
            shutil.copyfile(jar,mods/jar.name)
    port={'standard':25587,'clients':25585,'waystones':25586}[args.mode]
    (home/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nmax-players=4\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nlevel-name=validation\nlevel-seed=91042\n',encoding='ascii')
    original=(LIBRARIES/'net/neoforged/neoforge/21.1.236/win_args.txt').read_text()
    config=original.replace('libraries/',LIBRARIES.as_posix()+'/').replace('-DlibraryDirectory=libraries','-DlibraryDirectory='+LIBRARIES.as_posix())
    (home/'launch.args').write_text(config,encoding='utf-8')
    java=os.path.join(os.environ['JAVA_HOME'],'bin','java.exe')
    flags=['-Xmx2G','-Dfile.encoding=UTF-8']
    if args.mode!='clients':
        flags+=['-Dadastra_starrail.testMode=true','-Dadastra_starrail.stopAfterTests=true']
    result=subprocess.run([java,*flags,'@launch.args','nogui'],cwd=home)
    raise SystemExit(result.returncode)


if __name__=='__main__':
    main()
