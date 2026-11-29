"""Create a loopback-only build mirror; original artifact hashes stay unchanged.

The source version JSON was fetched from BMCLAPI and verified against Mojang's manifest.
Only download URLs in a derived copy are rewritten. No dependency mod JAR is modified.
"""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import argparse, hashlib, json, subprocess

parser=argparse.ArgumentParser()
parser.add_argument('--proxy',default='http://127.0.0.1:7897')
parser.add_argument('--port',type=int,default=27885)
args=parser.parse_args()
root=Path(__file__).resolve().parents[1]
source=root/'audit/minecraft-1.21.1.json'
assert hashlib.sha1(source.read_bytes()).hexdigest()=='82ba6501da174a665c1787775f946487422f2432'
original=json.loads(source.read_text(encoding='utf-8'))
output=root/'audit/build-mirror';output.mkdir(exist_ok=True)

def fetch(task):
    name,metadata=task
    suffix='jar' if name in ('client','server') else 'txt'
    destination=output/f'{name}.{suffix}'
    expected=metadata['sha1']
    if not destination.exists() or hashlib.sha1(destination.read_bytes()).hexdigest()!=expected:
        url=metadata['url'].replace('https://piston-data.mojang.com','https://bmclapi2.bangbang93.com')
        subprocess.run(['curl.exe','--proxy',args.proxy,'--fail','--location','--silent','--show-error','--retry','2','--max-time','180',url,'-o',str(destination)],check=True)
    assert hashlib.sha1(destination.read_bytes()).hexdigest()==expected,(name,'hash mismatch')
    print(f'PASS verified Mojang {name} {expected}',flush=True)
    return name,destination.name

with ThreadPoolExecutor(max_workers=4) as pool:
    results=dict(pool.map(fetch,original['downloads'].items()))
derived=json.loads(json.dumps(original))
base=f'http://127.0.0.1:{args.port}'
for key,name in results.items():derived['downloads'][key]['url']=base+'/'+name
data=json.dumps(derived,separators=(',',':')).encode()
(output/'version.json').write_bytes(data)
manifest={'latest':{'release':'1.21.1','snapshot':'1.21.1'},'versions':[{'id':'1.21.1','type':'release','url':base+'/version.json','sha1':hashlib.sha1(data).hexdigest(),'releaseTime':'2024-08-08T12:24:45+00:00','time':'2024-08-08T12:24:45+00:00'}]}
(output/'version_manifest.json').write_text(json.dumps(manifest),encoding='utf-8')
(output/'PROVENANCE.json').write_text(json.dumps({'source_metadata_sha1':hashlib.sha1(source.read_bytes()).hexdigest(),'derived_metadata_sha1':hashlib.sha1(data).hexdigest(),'change':'download URL fields only; artifact SHA-1/size untouched','source':'BMCLAPI mirror of Mojang; validated against Mojang version manifest'},indent=2),encoding='utf-8')
print('Serve this directory on loopback port',args.port,flush=True)
