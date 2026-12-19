from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from fit import *
def vertices(sc):
    deps=bpy.context.evaluated_depsgraph_get()
    for o in sorted(sc.objects,key=lambda x:x.name):
        if o.type!='MESH':continue
        ev=o.evaluated_get(deps);v=ev.data.vertices
        a=np.empty(3*len(v),np.float32);v.foreach_get('co',a)
        m=np.array(ev.matrix_world)
        yield o.name,(a.reshape(-1,3)@m[:3,:3].T+m[:3,3]).astype(np.float32)
def read(kind,stage):
    if stage=='after':
        bpy.ops.wm.open_mainfile(filepath=str(R/'trials'/(kind+'.blend')),load_ui=False,use_scripts=False)
        sc=bpy.context.scene;r=sc.objects['Atlas76']
    else:sc,r=load(kind,stage=='before')
    binds={b.name:dict(length=b.length,rest=np.array(b.matrix_local).tolist(),inverseBind=np.array((r.matrix_world@b.matrix_local).inverted()).tolist()) for b in r.data.bones}
    (R/'reports'/f'{kind}_{stage}_bind.json').write_text(json.dumps(binds))
    rows=[]
    for i in range(2*sc.frame_end-1):
        sc.frame_set(i//2+1,subframe=.5*(i%2))
        pts={}
        for n in keys+['thigh_l','thigh_r','shin_l','shin_r','forearm_l','forearm_r','toes_l','toes_r']:
            name=n if stage!='natural' else n.replace('root','Root').replace('shin','calf').replace('forearm','lowerarm').replace('toes','ball')
            pts[n]=np.array(r.matrix_world@r.pose.bones[name].head)
        pts['hip']=(pts['thigh_l']+pts['thigh_r'])/2
        if stage=='after':
            for n in keys[2:]:pts['socket_'+n]=np.array(r.matrix_world@r.pose.bones['ToolSocket_'+n].head)
        rows.append((pts,dict(vertices(sc)) if stage!='natural' else {}))
    return rows
def measure(kind):
    x=read(kind,'natural');a=read(kind,'before');b=read(kind,'after')
    assert len(x)==len(a)==len(b)
    results=[]
    for i,((target,_),(p,v),(q,w)) in enumerate(zip(x,a,b)):
        assert v.keys()==w.keys()
        def errors(z):return {n:round(float(np.linalg.norm(loc-target[n.removeprefix('socket_')])*1000),5) for n,loc in z.items()}
        drift={n:round(float(np.linalg.norm(v[n]-w[n],axis=1).max()*1000),6) for n in v}
        results.append(dict(frame=1+i/2,before=errors(p),after=errors(q),maxVertexDriftMm=drift))
    (R/'reports'/(kind+'_timeline.json')).write_text(json.dumps(results))
    out={}
    for k in ('before','after','maxVertexDriftMm'):
        out[k]={n:max(f[k][n] for f in results) for n in results[0][k]}
    out['integerFrameDriftMm']=max(max(f['maxVertexDriftMm'].values()) for f in results[::2])
    out['sampleCount']=len(results)
    print('RESULT',kind,out,flush=True)
    return out
(R/'reports/summary.json').write_text(json.dumps({k:measure(k) for k in kinds},indent=2))
