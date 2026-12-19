from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from rescue_pilots import *
import re
def mapped(n):
    return re.sub('_ease[12]','',n).replace('upper_arm','upperarm').replace('forearm','lowerarm').replace('shin','calf')
trial=True
output=P
for sub in ['masters','reports']:(output/sub).mkdir(exist_ok=True,parents=True)
for kind in POC_EXERCISES:
    if os.getenv("PILOT") and kind!=os.environ["PILOT"]:continue
    pl='plank' in kind
    bpy.ops.wm.open_mainfile(filepath=str(P/'masters'/(kind+'.blend')))
    sc=bpy.context.scene;rig=bpy.data.objects['AscensionHumanRig']
    targets=[];bars=[]
    for f in range(1,sc.frame_end+1):
        sc.frame_set(f)
        targets.append({b.name:b.head.copy() for b in rig.pose.bones})
        if not pl:bars.append(next(o for o in sc.objects if o.name.startswith('Olympic')).location.copy())
    bpy.ops.wm.open_mainfile(filepath=str(folder(4)/(kind+'_atlas.blend')))
    sc=bpy.context.scene;rig=sc.objects['Atlas76']
    keys=['head','neck_01']+[n+s for n in ['upper_arm','forearm','hand','thigh','shin','foot'] for s in ['_l','_r']]
    cache=[]
    for f in range(1,sc.frame_end+1):
        sc.frame_set(f);cache.append({b.name:b.matrix.copy() for b in rig.pose.bones})
    rig.animation_data_clear()
    def pose(f,target,bones):
        gripTransforms={}
        if not pl:
            for s in ("_l","_r"):
                origin=oldbars[f-1].copy();origin.x=bones["hand"+s].translation.x
                goal=bars[f-1].copy();goal.x=target["hand"+s].x
                turn=(bones["hand"+s].translation-origin).rotation_difference(target["hand"+s]-goal)
                gripTransforms["hand"+s]=M.Translation(goal)@turn.to_matrix().to_4x4()@M.Translation(-origin)
        offsets={}
        prev={}
        for b in rig.pose.bones:
            n=b.name;orig=bones[n];loc=orig.translation
            if n in keys or ('_ease' in n and mapped(n) in target):
                shift=target[mapped(n)]-loc
                if pl and n.startswith(("forearm","hand")):shift.z+=.006
                if n.startswith("hand") and not pl:
                    delta=bars[f-1]-oldbars[f-1]
                    shift.y=delta.y;shift.z=delta.z
                if n.startswith('foot') and (pl or trial):shift.z=0
            elif n in ['root','pelvis'] or n.startswith(('spine','clavicle')):
                u=min(1,max(0,(b.bone.head_local.z-.81)/.50))
                shift=sum(((target['thigh'+s]-bones['thigh'+s].translation)*(1-u)+(target['upperarm'+s]-bones['upper_arm'+s].translation)*u for s in ['_l','_r']),V())/2
            else:shift=offsets.get(b.parent.name,V()) if b.parent else V()
            offsets[n]=shift
            mat=orig.copy();mat.translation+=shift
            for parent in [b,*b.parent_recursive]:
                if parent.name in gripTransforms:
                    mat=gripTransforms[parent.name]@orig
                    break
            kw=dict(parent_matrix=prev[b.parent.name],parent_matrix_local=b.parent.bone.matrix_local) if b.parent else {}
            b.matrix_basis=b.bone.convert_local_to_pose(mat,b.bone.matrix_local,invert=True,**kw)
            prev[n]=mat
            for propname in ['location','rotation_quaternion']:b.keyframe_insert(data_path=propname,frame=f)
    if not pl:
        bar=next(o for o in sc.objects if o.name.startswith('Olympic'));oldbars=[]
        for i in range(len(bars)):
            sc.frame_set(i+1);oldbars.append(bar.location.copy())
        bar.animation_data_clear()
    for i,target in enumerate(targets):
        if not pl:move(bar,bars[i],i+1)
        pose(i+1,target,cache[i])
    errors=[]
    for i,target in enumerate(targets):
        sc.frame_set(i+1)
        errors.append({n:round((rig.pose.bones[n].head-target[mapped(n)]).length*1000,3) for n in keys})
    (output/'reports'/(kind+'_registration.json')).write_text(json.dumps(errors))
    sc.frame_set(1);save(output/'masters'/(kind+'_atlas.blend'))
    if trial:continue
    cam=studio(sc);camera(cam,83 if pl else 40,12,2.38 if pl else 2.74,(0,-.12,.24) if pl else (0,0,.91))
    for i in range(len(targets)//2):
        sc.frame_set(1+i*2);still(sc,P/'renders'/(kind+'_atlas')/f'{i:03}.png',720,576,10)
