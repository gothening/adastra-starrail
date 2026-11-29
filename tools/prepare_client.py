"""Prepare a standalone Windows x64 client from pinned launcher metadata."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import shutil
import threading
import requests
from prepare_server import ROOT, CACHE, LIBRARIES, valid

ASSETS = ROOT / 'run/independent-assets'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--proxy')
    parser.add_argument('--libraries', action='store_true')
    args = parser.parse_args()
    local = threading.local()
    def download(job):
        dest, digest, urls = job
        if valid(dest, digest):
            return
        if not hasattr(local, 'session'):
            local.session = requests.Session()
            if args.proxy:
                local.session.proxies.update(https=args.proxy)
        for url in urls * 2:
            try:
                r = local.session.get(url, timeout=(6, 35))
                r.raise_for_status()
                if hashlib.sha1(r.content).hexdigest() != digest:
                    raise ValueError(f'Bad SHA-1 for {dest.name}')
                dest.parent.mkdir(parents=True, exist_ok=True)
                tmp=dest.with_suffix('.part')
                tmp.write_bytes(r.content)
                tmp.replace(dest)
                return
            except (requests.RequestException, ValueError) as error:
                last = error
        return f'{dest.name}: {last}'
    meta = json.loads((ROOT/'audit/minecraft-1.21.1.json').read_text())
    jobs = {}
    if args.libraries:
        for lib in meta['libraries']:
            a = lib['downloads']['artifact']
            path = a['path']
            if 'natives-' in path and not path.endswith('-natives-windows.jar'):
                continue
            dest = LIBRARIES/path
            group, name, version, *_ = lib['name'].split(':')
            for cached in (ROOT/'libs/maven'/path, CACHE/group/name/version/a['sha1']/dest.name):
                if valid(cached, a['sha1']):
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copyfile(cached, dest)
                    break
            jobs[path] = (dest, a['sha1'], ['https://repo.maven.apache.org/maven2/'+path,
                          'https://bmclapi2.bangbang93.com/maven/'+path, a['url']])
    else:
        index = ROOT/'.toolchain/asset-index-17.json'
        if not valid(index, meta['assetIndex']['sha1']):
            raise ValueError('Invalid asset index')
        dest = ASSETS/'indexes/17.json'
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(index, dest)
        assets = json.loads(index.read_text())['objects']
        for name, item in sorted(assets.items(), key=lambda pair: ('/sounds/' in pair[0],pair[1]['size'])):
            h = item['hash']
            path = h[:2]+'/'+h
            jobs[h] = (ASSETS/'objects'/path, h, ['https://download.mocdn.net/bmclapi/download/'+path,
                       'https://bmclapi2.bangbang93.com/assets/'+path])
    failed = []
    with ThreadPoolExecutor(max_workers=16) as pool:
        for n, error in enumerate(pool.map(download, jobs.values()),1):
            if error:
                failed.append(error)
            if n % 250 == 0:
                print(f'{n}/{len(jobs)} checked, {len(failed)} failures',flush=True)
    print(f'{len(jobs)-len(failed)}/{len(jobs)} verified',flush=True)
    if failed:
        raise RuntimeError('\n'.join(failed))


if __name__ == '__main__':
    main()
