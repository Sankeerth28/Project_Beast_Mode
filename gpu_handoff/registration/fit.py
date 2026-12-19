from pathlib import Path
import bpy,numpy as np,json,os
from mathutils import Vector,Matrix
R=Path(__file__).resolve().parent
H=Path(os.getenv('HANDOFF',str(R.parent/'handoff'))).resolve()
kinds=['barbell_back_squat','forearm_plank']
keys=['root','pelvis','foot_l','foot_r','hand_l','hand_r']
def load(kind,atlas):
    bpy.ops.wm.open_mainfile(filepath=str(H/'masters'/(kind+('_atlas' if atlas else '')+'.blend')),load_ui=False,use_scripts=False)
    sc=bpy.context.scene
    rig=next(o for o in sc.objects if o.type=='ARMATURE')
    return sc,rig
def sample(kind,atlas):
    sc,rig=load(kind,atlas)
    rows=[]
    for f in range(1,sc.frame_end+1):
        sc.frame_set(f)
        row={}
        for n in keys:
            b=rig.pose.bones['Root' if n=='root' and not atlas else n]
            row[n]=np.array(rig.matrix_world@b.matrix)
        rows.append(row)
    return rows
if __name__=='__main__':
    (R/"reports").mkdir(exist_ok=True)
    (R/"trials").mkdir(exist_ok=True)
    table={n:[] for n in keys}
    for kind in kinds:
        x=sample(kind,False);y=sample(kind,True)
        for n in keys:
            delta=np.array([(np.linalg.inv(q[n])@p[n])[:3,3] for p,q in zip(x,y)])
            table[n].extend(delta)
            print('FIT',kind,n,(delta.mean(0)*1000).round(2),np.linalg.norm(delta-delta.mean(0),axis=1).max()*1000)
    m={}
    for n,v in table.items():
        a=np.array(v);m[n]=a.mean(0).tolist()
        print('FIT joint',n,(a.mean(0)*1000).round(2),np.linalg.norm(a-a.mean(0),axis=1).max()*1000)
    (R/'reports/fit.json').write_text(json.dumps(m,indent=2))
