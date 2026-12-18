from compress02 import *
import struct,copy
from export_mobile_assets import _pad4
root=R/'05_exercise_mobile_assets/mobile02'
a,b,n=parse_glb(root/'barbell_back_squat.glb')
d,e,m=parse_glb(root/'forearm_plank.glb')
buf=bytearray(b)
def names(doc):return [doc['nodes'][i]['name'] for i in doc['skins'][0]['joints']]
assert names(a)==names(d)
from validate_assets import _read_accessor
assert np.allclose(_read_accessor(a,b,a['skins'][0]['inverseBindMatrices']),_read_accessor(d,e,d['skins'][0]['inverseBindMatrices']))
indices={node['name']:i for i,node in enumerate(a['nodes'])}
def add(src,binary,i):
    acc=src['accessors'][i].copy()
    view=src['bufferViews'][acc['bufferView']].copy()
    start=view.get('byteOffset',0)
    view['byteOffset']=len(buf)
    buf.extend(_pad4(binary[start:start+view['byteLength']]))
    acc['bufferView']=len(a['bufferViews'])
    a['bufferViews'].append(view);a['accessors'].append(acc)
    return len(a['accessors'])-1
clip=copy.deepcopy(d['animations'][0])
for c in clip['channels']:
    t=c['target'];t['node']=indices[d['nodes'][t['node']]['name']]
cache={}
for s in clip['samplers']:
    for field in ('input','output'):
        i=s[field]
        if i not in cache:cache[i]=add(d,e,i)
        s[field]=cache[i]
a['animations'].append(clip)
mat=next(node.copy() for node in d['nodes'] if node['name'].startswith('Mat '))
mesh=copy.deepcopy(d['meshes'][mat['mesh']])
for p in mesh['primitives']:
    p['indices']=add(d,e,p['indices'])
    for attr,i in p['attributes'].items():p['attributes'][attr]=add(d,e,i)
    p['material']=next(i for i,z in enumerate(a['materials']) if z['name']==d['materials'][p['material']]['name'])
mat['mesh']=len(a['meshes']);a['meshes'].append(mesh)
a['scenes'][a['scene']]['nodes'].append(len(a['nodes']));a['nodes'].append(mat)
a['buffers'][0]['byteLength']=len(buf)
j=_pad4(json.dumps(a,separators=(',',':')).encode(),b' ')
out=root/'paired.glb'
out.write_bytes(struct.pack('<5I',0x46546c67,2,28+len(j)+len(buf),len(j),0x4e4f534a)+j+struct.pack('<2I',len(buf),0x004e4942)+buf)
res=validate_glb(out)
res.update(standaloneBytes=n+m,savings=n+m-out.stat().st_size,plankClipBinBytes=sum(a['bufferViews'][a['accessors'][i]['bufferView']]['byteLength']for i in cache.values()))
print(res['errors'],res['animationInventory'],res['fileSizeBytes'],res['savings'],res['plankClipBinBytes'])
(R/'16_validation_reports/group02.json').write_text(json.dumps(res,indent=2))
