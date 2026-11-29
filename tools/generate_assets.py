"""Reproducible original prototype assets. Never reads or copies Star Rail game assets."""
from pathlib import Path
import base64, hashlib, json, math, struct, uuid, zlib

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
MOD = 'adastra_starrail'

def write(path, obj):
    p = RES / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')

def png(width, height, pixels):
    def chunk(kind, body):
        return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', zlib.crc32(kind + body))
    raw = b''.join(b'\0' + bytes(pixels[y*width*4:(y+1)*width*4]) for y in range(height))
    return b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width,height,8,6,0,0,0)) + chunk(b'IDAT',zlib.compress(raw,9)) + chunk(b'IEND',b'')

def fill(a,b,block,**props):
    result = {'from':a,'to':b,'block':block}
    if props: result['properties']=props
    return result

fills=[fill([0,0,0],[16,0,56],'minecraft:polished_deepslate'),
       fill([0,6,0],[16,6,56],'minecraft:smooth_quartz'),
       fill([0,1,0],[0,5,56],'minecraft:gray_concrete'),fill([16,1,0],[16,5,56],'minecraft:gray_concrete'),
       fill([1,1,0],[15,5,0],'minecraft:red_concrete'),fill([1,1,56],[15,5,56],'minecraft:red_concrete'),
       fill([7,0,1],[9,0,55],'minecraft:red_concrete')]
for start,end in [(4,17),(23,33),(39,45),(51,53)]:
    for x in (0,16): fills.append(fill([x,2,start],[x,4,end],'minecraft:glass'))
for z in (20,36,48):
    fills.extend([fill([1,1,z],[15,5,z],'minecraft:smooth_quartz'),fill([7,1,z],[9,3,z],'minecraft:air')])
for z in range(3,55,6): fills.append(fill([7,6,z],[9,6,z],'minecraft:sea_lantern'))
for x in (0,16):
    fills.extend([fill([x,1,1],[x,1,55],'minecraft:polished_blackstone'),
                  fill([x,5,1],[x,5,55],'minecraft:cut_copper')])
    for z in range(5,55,6):
        fills.append(fill([x,2,z],[x,4,z],'minecraft:dark_oak_log',axis='y'))
for z in (8,16,24,32,40,52):
    for x in (1,15):
        fills.append(fill([x,4,z],[x,4,z],'minecraft:lantern',hanging='true'))
for z in (11,17,26,32):
    fills.extend([fill([2,1,z],[5,1,z],MOD+':sofa',facing='south'),fill([11,1,z],[14,1,z],MOD+':sofa',facing='south')])
fills.extend([fill([8,1,0],[8,2,0],MOD+':express_door',facing='south'),
              fill([3,1,41],[5,1,43],'minecraft:dark_oak_planks'),fill([12,1,38],[14,3,38],'minecraft:bookshelf'),
              fill([3,1,51],[5,1,53],'minecraft:white_wool'),fill([11,1,51],[13,1,53],'minecraft:white_wool')])
train={'version':1,'size':[17,7,57],'fills':fills,'support':'manual origin below must be sturdy; automatic shared dimension: none',
       'door':[8,1,0],'safe_point':[8.5,1,3.5],'legal_region':[[1,1,1],[16,6,56]],
       'npc_anchors':{'himeko':[4.5,1,13.5],'welt':[12.5,1,14.5],'march_7th':[4.5,1,27.5],'dan_heng':[12.5,1,40.5],'pom_pom':[8.5,1,7.5]},
       'rooms':['entrance','parlor','passenger lounge','archive','rest compartment'],'waystone_reservation':[2,1,4],
       'asset_status':'original functional prototype; final reference layout and high-detail art not supplied'}
write(f'data/{MOD}/blueprints/train.json',train)
dock={'version':1,'size':[13,7,7], 'fills':[
    fill([2,1,0],[12,1,6],'minecraft:iron_block'),fill([2,6,0],[12,6,6],'minecraft:red_concrete'),
    fill([2,2,0],[12,2,0],'minecraft:iron_bars'),fill([2,2,6],[12,2,6],'minecraft:iron_bars'),
    fill([12,2,1],[12,5,5],'minecraft:gray_concrete'),fill([12,2,3],[12,3,3],MOD+':express_door',facing='west'),
    fill([0,0,1],[0,0,1],'minecraft:quartz_stairs',facing='east'),fill([0,0,5],[0,0,5],'minecraft:quartz_stairs',facing='east'),
    fill([9,6,2],[11,6,4],'minecraft:sea_lantern')],
    'preserve':[{'pos':[1,y,z],'block':block} for y,block in [(0,'minecraft:shroomlight'),(1,'ad_astra:iron_plating')] for z in range(7)]+[
        {'pos':[0,0,2],'block':'ad_astra:iron_pillar','properties':{'axis':'x'}},
        {'pos':[0,0,4],'block':'ad_astra:iron_pillar','properties':{'axis':'x'}},
        {'pos':[0,1,3],'block':'ad_astra:iron_plating'}],
    'support':'audited native 31x32x31 template: immutable edge support cells must match exactly; no writes to them', 'door':[12,2,3],
    'safe_point':[10.5,2,3.5],'waystone_reservation':[4,2,2]}
# A fixed outboard coach. Its closed body has real block collision throughout.
coach=[fill([13,1,1],[33,1,5],'minecraft:polished_blackstone'),
       fill([13,2,0],[32,4,6],'minecraft:blue_terracotta'),
       fill([13,2,0],[32,2,6],'minecraft:cut_copper'),
       fill([13,5,0],[32,5,6],'minecraft:polished_deepslate'),
       fill([13,6,1],[32,6,5],'minecraft:smooth_stone'),
       fill([33,2,1],[34,4,5],'minecraft:blue_terracotta'),
       fill([33,5,2],[34,5,4],'minecraft:polished_deepslate'),
       fill([35,2,2],[35,3,4],'minecraft:polished_blackstone'),
       fill([35,3,3],[35,3,3],'minecraft:sea_lantern')]
for x in (15,20,25,30):
    for z in (0,6):
        coach.append(fill([x,3,z],[x+1,4,z],'minecraft:light_blue_stained_glass'))
        coach.append(fill([x,3,1 if z==0 else 5],[x+1,4,1 if z==0 else 5],'minecraft:ochre_froglight'))
for x in (15,17,28,30):
    coach.append(fill([x,0,1],[x,0,5],'minecraft:polished_blackstone'))
dock['size']=[36,7,7]
dock['version']=2
dock['fills'].extend(coach)
for blueprint in (dock,train):
    blueprint.update(origin=[0,0,0],rotation='quarter turns about origin on Y; positive X rotates to positive Z',
                     reservation='every cell inside size, including air; declared preserve cells read-only',
                     collision='native block collision at each transformed placement')
train['sofa_seats']=[[x,1,z] for z in (11,17,26,32) for x in (*range(2,6),*range(11,15))]
write(f'data/{MOD}/blueprints/train.json',train)
write(f'data/{MOD}/blueprints/dock.json',dock)

# Export the same visible voxels as an editable, embedded-texture Blockbench project.
colors={'polished_blackstone':(46,40,49),'blue_terracotta':(64,75,101),'cut_copper':(179,106,75),
        'polished_deepslate':(66,67,73),'smooth_stone':(155,157,160),'sea_lantern':(210,242,221),
        'light_blue_stained_glass':(117,179,202),'ochre_froglight':(233,202,137)}
blocks={}
for part in coach:
    a,b=part['from'],part['to']
    for x in range(a[0],b[0]+1):
        for y in range(a[1],b[1]+1):
            for z in range(a[2],b[2]+1): blocks[x,y,z]=part['block'].split(':')[1]
elements=[]
while blocks:
    x,y,z=min(blocks)
    material=blocks[x,y,z]
    end=x
    while blocks.get((end+1,y,z))==material: end+=1
    for i in range(x,end+1): del blocks[i,y,z]
    elements.append({'name':material,'from':[x-13,y,z],'to':[end-12,y+1,z+1],
                     'uuid':str(uuid.uuid5(uuid.NAMESPACE_URL,f'coach/{x}/{y}/{z}')),
                     'faces':{f:{'uv':[0,0,1,1],'texture':list(colors).index(material)}
                              for f in ('up','down','east','west','north','south')}})
textures=[{'name':key,'id':str(i),'width':1,'height':1,'source':'data:image/png;base64,'+
           base64.b64encode(png(1,1,bytes((*rgb,255)))).decode()} for i,(key,rgb) in enumerate(colors.items())]
source=ROOT/'assets-src/train/docked_coach.bbmodel'
source.parent.mkdir(parents=True,exist_ok=True)
source.write_text(json.dumps({'meta':{'format_version':'4.10','model_format':'free','box_uv':False},
    'name':'Docked observation coach','resolution':{'width':1,'height':1},'elements':elements,
    'outliner':[e['uuid'] for e in elements],'textures':textures},indent=2),encoding='utf-8')
write(f'data/{MOD}/dimension/astral_express.json',{'type':f'{MOD}:astral_express','generator':{'type':'minecraft:flat','settings':{'biome':'minecraft:the_void','features':False,'lakes':False,'layers':[],'structure_overrides':[]}}})
write(f'data/{MOD}/dimension_type/astral_express.json',{'ultrawarm':False,'natural':False,'piglin_safe':False,'respawn_anchor_works':False,'bed_works':False,'has_raids':False,'has_skylight':False,'has_ceiling':False,'coordinate_scale':1.0,'ambient_light':1.0,'logical_height':256,'min_y':0,'height':256,'infiniburn':'#minecraft:infiniburn_overworld','effects':f'{MOD}:astral_express','monster_spawn_block_light_limit':0,'monster_spawn_light_level':0,'fixed_time':18000})

for name in ('express_door','sofa'):
    elements = ([{'from':[0,0,6],'to':[16,16,10]}] if name=='express_door' else [{'from':[0,0,0],'to':[16,8,16]},{'from':[0,8,12],'to':[16,16,16]}])
    texture='minecraft:block/red_concrete' if name=='sofa' else 'minecraft:block/iron_block'
    for element in elements: element['faces']={face:{'texture':'#all'} for face in ('up','down','north','south','east','west')}
    write(f'assets/{MOD}/models/block/{name}.json',{'textures':{'all':texture,'particle':texture},'elements':elements})
    write(f'assets/{MOD}/blockstates/{name}.json',{'variants':{f'facing={f}':{'model':f'{MOD}:block/{name}','y':r} for f,r in [('south',0),('west',90),('north',180),('east',270)]}})
    write(f'assets/{MOD}/models/item/{name}.json',{'parent':f'{MOD}:block/{name}'})
write(f'assets/{MOD}/models/item/train_component.json',{'parent':'minecraft:item/generated','textures':{'layer0':'minecraft:item/minecart'}})
write(f'assets/{MOD}/lang/zh_cn.json',{'item.adastra_starrail.train_component':'列车生成组件（创造/管理员）','block.adastra_starrail.express_door':'星穹列车门','block.adastra_starrail.sofa':'列车沙发','entity.adastra_starrail.express_npc':'列车乘员'})
write(f'assets/{MOD}/lang/en_us.json',{'item.adastra_starrail.train_component':'Train Generator (Creative/Admin)','block.adastra_starrail.express_door':'Astral Express Door','block.adastra_starrail.sofa':'Express Sofa','entity.adastra_starrail.express_npc':'Express Crew'})

dialogues=[
('himeko','姬子','欢迎上车。咖啡刚煮好——放心，这杯没有用熔岩加热。',[
 ('列车为什么停在空间站？','偶尔停下来也很好。窗外的星海值得慢慢看，空间站也需要一位细心的主人。'),
 ('有什么建造建议？','先留出走廊和照明，再考虑装饰。再漂亮的大厅，若被箱子堵住，也会让旅途变得局促。'),
 ('咖啡真的能喝吗？','当然可以想象它的香气。至于苦味，你可以把它当作第一次被苦力怕炸掉屋顶的回忆。')]),
('welt','瓦尔特','不用着急。先看清脚下的方块，再决定下一步。',[
 ('如何面对远行？','带好补给，也给返程留下一盏灯。勇气与准备并不矛盾。'),
 ('空间站该怎样规划？','把氧气、能源和通路分开考虑。让故障有边界，比一味堆叠机器更可靠。'),
 ('你也喜欢造东西？','从一小块模型开始，慢慢把想法变成能看见的形状。这个世界很适合这样的练习。')]),
('march_7th','三月七','快看窗外！要是能把这一整片星空装进相册就好了！',[
 ('帮我找个拍照角度。','站到窗边一点点——别贴着玻璃！让列车的灯光落在侧面，星星就像背景里的小火把。'),
 ('我的房子又被炸了。','先抱抱你！再把院子照亮，给苦力怕留一块“禁止入内”的牌子。虽然它可能不识字。'),
 ('一起聊聊旅行吧。','我最喜欢出发前那一刻：背包刚整理好，地图上还有好多空白。每一页都等着新故事呢！')]),
('dan_heng','丹恒','资料室很安静。有什么想了解的？',[
 ('如何整理探险记录？','坐标、维度、返程路线。把这三项放在最前面，感想可以慢慢补。'),
 ('有什么观察星空的方法？','先记下固定的参照，再比较变化。不要把玻璃上的反光也算成新发现。'),
 ('可以在这里休息吗？','可以。把装备放稳，别挡住通道。安静并不意味着你必须离开。')]),
('pom_pom','帕姆','欢迎乘坐列车，帕！鞋底有没有沾着月球尘土？',[
 ('列车有什么规矩？','不破坏地板，不堵住走廊，不往沙发缝里塞圆石！尤其是最后一条，帕！'),
 ('沙发可以坐吗？','当然！右键沙发就好，想站起来时按潜行键。请不要把它当成储物箱，帕。'),
 ('怎么回到我的空间站？','使用进来时那扇列车门。每位乘客的返回记录各自保管，帕姆不会把你送到别人的站里。')])]
for role,name,greeting,branches in dialogues:
    options=[{'text':{'text':q},'target':f'topic_{i}'} for i,(q,answer) in enumerate(branches)]
    options.append({'text':{'text':'先聊到这里。'},'target':'goodbye'})
    entries=[{'id':'start','speaker':{'text':name},'text':{'text':greeting},'options':options}]
    for i,(question,answer) in enumerate(branches):
        entries.append({'id':f'topic_{i}','speaker':{'text':name},'text':{'text':answer},'options':[{'text':{'text':'再聊一个话题。'},'target':'start'},{'text':{'text':'下次再聊。'},'target':'goodbye'}]})
    entries.append({'id':'goodbye','speaker':{'text':name},'text':{'text':'愿你的下一段旅程平安顺利。'}})
    write(f'data/dialog/dialogs/express_{role}.json',{'id':f'express_{role}','title':name,'description':'可重复原创中文闲谈；无命令、任务、奖励或剧情状态','start':'start','entries':entries})

# Authored Minecraft-style prototype skins; source geometry is also included as editable Blockbench projects.
palettes=[((145,35,38),(246,238,222),(231,182,74)),((68,60,54),(55,49,43),(157,155,149)),((240,176,201),(228,235,249),(87,161,210)),((36,48,49),(30,63,67),(177,176,165)),((55,47,46),(110,33,35),(226,210,162))]
for index,(role,name,_,_) in enumerate(dialogues):
    hair,coat,accent=palettes[index]
    pixels=bytearray([*coat,255]*4096)
    def rect(x0,y0,x1,y1,color):
        for y in range(y0,y1):
            for x in range(x0,x1): pixels[(y*64+x)*4:(y*64+x+1)*4]=bytes((*color,255))
    rect(0,0,64,16,hair);rect(8,8,16,16,(237,204,179));rect(9,11,10,12,(43,63,73));rect(14,11,15,12,(43,63,73));rect(11,14,13,15,(180,112,106))
    rect(20,20,28,32,coat);rect(23,20,25,30,accent);rect(20,30,28,32,accent)
    rect(4,20,12,32,(47,43,48));rect(20,52,28,64,(47,43,48));rect(44,20,48,24,(237,204,179));rect(36,52,40,56,(237,204,179))
    if role=='welt': rect(8,10,16,11,(51,48,47))
    image=png(64,64,pixels)
    out=RES/f'assets/{MOD}/textures/entity/{role}.png';out.parent.mkdir(parents=True,exist_ok=True);out.write_bytes(image)
    cubes=[('head',[-4,24,-4],[4,32,4]),('body',[-4,12,-2],[4,24,2]),('right_arm',[-8,12,-2],[-4,24,2]),('left_arm',[4,12,-2],[8,24,2]),('right_leg',[-4,0,-2],[0,12,2]),('left_leg',[0,0,-2],[4,12,2])]
    if role in ('himeko','march_7th'):cubes.append(('long_hair',[-4.5,20,2],[4.5,31,4.5]))
    if role=='pom_pom':cubes.extend([('ear_right',[-6,30,-2],[-2,39,2]),('ear_left',[2,30,-2],[6,39,2])])
    elements=[]
    for n,a,b in cubes:
        elements.append({'name':n,'from':a,'to':b,'origin':[0,0,0],'uuid':str(uuid.uuid5(uuid.NAMESPACE_DNS,f'{MOD}:{role}:{n}')),'faces':{face:{'uv':[8,8,16,16] if n=='head' and face=='north' else [20,20,28,32],'texture':0} for face in ('north','south','east','west','up','down')}})
    model={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':name+' — original prototype','resolution':{'width':64,'height':64},'elements':elements,'outliner':[e['uuid'] for e in elements],'textures':[{'name':role+'.png','id':'0','width':64,'height':64,'source':'data:image/png;base64,'+base64.b64encode(image).decode()}]}
    p=ROOT/'assets-src/npc'/f'{role}.bbmodel';p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(model,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')

print('Generated two blueprints, dimension resources, five original dialogue graphs and five prototype skins/Blockbench projects.')

if __name__ == '__main__':
    manifest={str(p.relative_to(ROOT)).replace('\\','/'):hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(RES.rglob('*')) if p.is_file()}
    out=ROOT/'audit/assets-sha256.json';out.parent.mkdir(exist_ok=True);out.write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8')
