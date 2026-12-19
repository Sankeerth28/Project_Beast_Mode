"""Independent glTF Y-up channel evaluation, including hierarchy, without Blender."""
import sys,os,json
from pathlib import Path
import numpy as np
R=Path(__file__).resolve().parent
H=Path(os.getenv('HANDOFF',str(R.parent/'handoff')))
sys.path.insert(0,str(Path('tools/local_gpu_pipeline/production').resolve()))
from verify import parse_glb,_read_accessor,transform
def sample(f):
    d,b,_=parse_glb(f)
    nodes=d['nodes'];a=d['animations'][0]
    parent={i:j for j,n in enumerate(nodes) for i in n.get('children',[])}
    targets=['root','pelvis','hand_l','hand_r','foot_l','foot_r','thigh_l','thigh_r']
    def read(i):return np.array(_read_accessor(d,b,i))
    tracks=[]
    for c in a['channels']:
        s=a['samplers'][c['sampler']]
        time=read(s['input']).flatten()
        count=97 if "plank" in f.name else 77
        assert len(time) in (2,count) and np.allclose(time,np.linspace(0,(count-1)/24,len(time)))
        vals=read(s["output"])
        if len(time)==2:
            assert np.allclose(vals[0],vals[1],atol=1e-5)
            vals=np.linspace(vals[0],vals[1],count)
        tracks.append((c['target']['node'],c['target']['path'],vals))
    assert all(len(v)==count for i,p,v in tracks)
    out=[]
    for t in range(count):
        for i,p,v in tracks:nodes[i][p]=v[t]
        def world(i):
            assert 'matrix' not in nodes[i]
            m=transform(nodes[i])
            return world(parent[i])@m if i in parent else m
        out.append({n['name'].lower():world(i)[:3,3] for i,n in enumerate(nodes) if n['name'].lower() in targets})
    return {n:np.array([r[n] for r in out]) for n in targets}
results={}
for name in ['barbell_back_squat','forearm_plank']:
    base=sample(H/'exchange'/(name+'.glb'))
    results[name]={}
    for label,p in [('before',H),('after',R)]:
        q=sample(p/'exchange'/(name+'_atlas.glb'))
        err={n:round(float(np.max(np.linalg.norm(q[n]-base[n],axis=1)))*1000,5) for n in base}
        print(name,label,err)
        results[name][label]=err
        if label=='after':assert max(err['root'],err['pelvis'])<10
(R/'reports/mobile_world.json').write_text(json.dumps(results,indent=2))
