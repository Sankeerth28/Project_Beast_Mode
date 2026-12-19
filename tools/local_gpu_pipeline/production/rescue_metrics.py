"""Measure world-space landmarks, rest lengths and support contacts on actual Blender data."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from rescue_pilots import *
pairs={'head':'head','neck_01':'neck_01','root':'Root','pelvis':'pelvis'}
for a,b in [('upper_arm','upperarm'),('forearm','lowerarm'),('hand','hand'),('thigh','thigh'),('shin','calf'),('foot','foot')]:
    for s in ['_l','_r']:pairs[a+s]=b+s
def points(src,atlas):
    bpy.ops.wm.open_mainfile(filepath=str(src))
    sc=bpy.context.scene
    r=next(o for o in sc.objects if o.type=='ARMATURE')
    keys={a:a if atlas else b for a,b in pairs.items() if (a if atlas else b) in r.pose.bones}
    W=r.matrix_world
    data=dict(matrix=[list(x) for x in W],lengthMm={a:round(r.data.bones[b].length*1000,3) for a,b in keys.items()})
    frames=[]
    for f in range(sc.frame_end+1):
        sc.frame_set(max(f,1))
        p={a:np.array(r.matrix_world@(r.pose.bones[b].head if f else r.data.bones[b].head_local))*1000 for a,b in keys.items()}
        p['hipCenter']=(p['thigh_l']+p['thigh_r'])/2
        frames.append(p)
    return data,frames
def compare(folder,k):
    d,x=points(folder/(k+'.blend'),False)
    e,y=points(folder/(k+'_atlas.blend'),True)
    assert len(x)==len(y)
    result={'natural':d,'atlas':e,'samples':len(x)-1,'distancesMm':{}}
    for a in sorted(x[0].keys() & y[0].keys()):
        delta=np.array([q[a]-p[a] for p,q in zip(x,y)])
        dist=np.linalg.norm(delta[1:],axis=1)
        result['distancesMm'][a]=dict(restDelta=delta[0].round(3).tolist(),mean=round(float(dist.mean()),3),max=round(float(dist.max()),3),animatedDelta=delta[1:].round(3).tolist())
    return result
data={}
for k in POC_EXERCISES:
    data[k]={}
    for label,folder in [('before',Path('../review03/masters').resolve()),('after',P/'masters')]:
        res=compare(folder,k)
        data[k][label]=res
        print('METRIC',k,label,{a:r['max'] for a,r in res['distancesMm'].items() if not a.endswith('_r')},flush=True)
(P/'reports/registration.json').write_text(json.dumps(data))
bpy.ops.wm.open_mainfile(filepath=str(P/'masters/bulgarian_split_squat.blend'))
sc=bpy.context.scene
for o in sc.objects:
    if o.type=='MESH':
        a=positions(o)
        print('BENCH',o.name,a.min(0).round(3),a.max(0).round(3),flush=True)
rows=[]
for f in range(1,sc.frame_end+1):
    sc.frame_set(f)
    a=positions(sc.objects['shoes05'])
    rear=a[a[:,1]>.25]
    seat=positions(sc.objects['Seat'])
    support=rear[np.all((rear[:,:2]>=seat.min(0)[:2])&(rear[:,:2]<=seat.max(0)[:2]),axis=1)]
    rows.append(dict(frame=f,frontFloor=round(float(a[a[:,1]<0,2].min()*1000),3),rearPad=round(float((support[:,2].min()-seat[:,2].max())*1000),3),pivotBottom=round(float(positions(sc.objects['Backrest pivot'])[:,2].min()*1000),3)))
print('SUPPORT',rows[0],rows[len(rows)//2],flush=True)
(P/'reports/bench.json').write_text(json.dumps(rows))
