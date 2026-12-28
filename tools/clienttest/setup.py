import json, os, sys, urllib.request, concurrent.futures as cf, hashlib
R='/tmp/mc'
if not os.path.exists(R+'/26.3.json'):
    os.makedirs(R, exist_ok=True); m=json.load(urllib.request.urlopen('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))
    open(R+'/26.3.json','wb').write(urllib.request.urlopen([x for x in m['versions'] if x['id']=='26.3'][0]['url']).read())
v=json.load(open(R+'/26.3.json'))
def get(url, path):
    if os.path.exists(path) and os.path.getsize(path)>0: return path
    os.makedirs(os.path.dirname(path), exist_ok=True)
    for i in range(4):
        try:
            with urllib.request.urlopen(url, timeout=120) as r, open(path+'.part','wb') as f: f.write(r.read())
            os.replace(path+'.part', path); return path
        except Exception as e: err=e
    raise err
def allowed(lib):
    ok=True
    for r in lib.get('rules',[]):
        osn=r.get('os',{}).get('name')
        m = (osn is None or osn=='linux')
        if r['action']=='allow': ok = m if osn else True
        elif m and osn: ok=False
    return ok
jobs=[]; cp=[]
for lib in v['libraries']:
    if not allowed(lib): continue
    a=lib['downloads'].get('artifact')
    if a:
        p=R+'/libraries/'+a['path']; jobs.append((a['url'],p)); cp.append(p)
jobs.append((v['downloads']['client']['url'], R+'/client.jar'))
ai=v['assetIndex']; idx=R+'/assets/indexes/'+ai['id']+'.json'; get(ai['url'], idx)
objs=json.load(open(idx))['objects']
for k,o in objs.items():
    if k.startswith('minecraft/sounds/') or k.startswith('minecraft/sounds.json')==False and k.endswith('.ogg'): continue
    h=o['hash']; jobs.append(('https://resources.download.minecraft.net/'+h[:2]+'/'+h, R+'/assets/objects/'+h[:2]+'/'+h))
fm='https://maven.fabricmc.net/'
for g,a,ver in [('net/fabricmc','fabric-loader','0.20.1'),('org/ow2/asm','asm','9.10.1'),('org/ow2/asm','asm-analysis','9.10.1'),('org/ow2/asm','asm-commons','9.10.1'),('org/ow2/asm','asm-tree','9.10.1'),('org/ow2/asm','asm-util','9.10.1'),('net/fabricmc','sponge-mixin','0.17.5+mixin.0.8.7'),
    ('net/fabricmc/fabric-api','fabric-api','0.170.0+26.3'),('net/fabricmc/fabric-api','fabric-client-gametest-api-v1','6.0.17+131f8d475d')]:
    p=R+'/fabric/'+a+'-'+ver+'.jar'; jobs.append((fm+g+'/'+a+'/'+ver+'/'+a+'-'+ver+'.jar', p))
with cf.ThreadPoolExecutor(16) as ex: list(ex.map(lambda j: get(*j), jobs))
cp.append(R+'/client.jar')
open(R+'/classpath.txt','w').write(':'.join(cp))
print('ok', len(jobs), 'files; assets index', ai['id'])
