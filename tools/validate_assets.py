from collections import deque
from pathlib import Path
import json

root = Path(__file__).resolve().parents[1]
resources = root / 'src/main/resources'
count = 0
for path in resources.rglob('*.json'):
    json.loads(path.read_text(encoding='utf-8'))
    count += 1
print(f'PASS {count} resource JSON files parse')

for path in (resources / 'data/adastra_starrail/blueprints').glob('*.json'):
    b = json.loads(path.read_text(encoding='utf-8'))
    sx,sy,sz=b['size']
    blocks={}
    for fill in b['fills']:
        for x in range(fill['from'][0],fill['to'][0]+1):
            for y in range(fill['from'][1],fill['to'][1]+1):
                for z in range(fill['from'][2],fill['to'][2]+1):
                    assert 0 <= x < sx and 0 <= y < sy and 0 <= z < sz, (path,x,y,z)
                    if fill['block']=='minecraft:air': blocks.pop((x,y,z),None)
                    else: blocks[x,y,z]=fill['block']
    for support in b.get('preserve',[]):
        p=tuple(support['pos']);assert p not in blocks,('support would be overwritten',p)
        blocks[p]=support['block']
    wx,wy,wz=b['waystone_reservation']
    assert (wx,wy,wz) not in blocks and (wx,wy+1,wz) not in blocks
    assert (wx,wy-1,wz) in blocks
    assert tuple(b['door']) in blocks
    safe=tuple(int(v) for v in b['safe_point'])
    def walkable(p):
        x,y,z=p
        return 0<=x<sx and 0<y<sy-1 and 0<=z<sz and p not in blocks and (x,y+1,z) not in blocks and (x,y-1,z) in blocks
    assert walkable(safe), (path,'unsafe spawn')
    visited={safe}; queue=deque([safe])
    while queue:
        x,y,z=queue.popleft()
        for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1)):
            if p not in visited and walkable(p): visited.add(p);queue.append(p)
    for name,point in b.get('npc_anchors',{}).items():
        assert tuple(int(v) for v in point) in visited,(name,'unreachable')
    if path.stem=='train':
        for z in (3,14,27,41,52): assert (8,1,z) in visited,('unreachable room',z)
    print(f'PASS {path.stem}: full extents, safe point, native waystone reservation, reachable rooms/NPC anchors')

for path in (resources / 'data/dialog/dialogs').glob('express_*.json'):
    d=json.loads(path.read_text(encoding='utf-8'))
    nodes={entry['id']:entry for entry in d['entries']}
    assert len(nodes)==len(d['entries']) and d['start'] in nodes
    visited=set();queue=deque([d['start']])
    while queue:
        key=queue.popleft()
        if key in visited: continue
        visited.add(key)
        node=nodes[key]
        assert not any(k in node for k in ('command','commands','visibility_command'))
        for option in node.get('options',[]):
            assert not any(k in option for k in ('command','commands','visibility_command'))
            assert option['target'] in nodes
            queue.append(option['target'])
    assert len(visited)==len(nodes)
    assert len(nodes['start']['options'])>=3
    print(f'PASS {d["id"]}: reachable repeatable branches, no commands/rewards')

models=list((root/'assets-src/npc').glob('*.bbmodel'))
assert len(models)==5
for p in models:
    d=json.loads(p.read_text(encoding='utf-8')); assert d['elements'] and d['textures']
assert not list((resources/'data/adastra_starrail').glob('recipe/**/*.json'))
print('PASS five editable Blockbench prototypes and no survival recipes')
