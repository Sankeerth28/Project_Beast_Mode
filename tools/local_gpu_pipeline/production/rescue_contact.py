"""World-space diagnostics on reimported GLBs. Mesh distances are screening proxies."""
import bpy,json,numpy as np
from pathlib import Path
P=Path('../handoff').resolve()
data={}
for src in sorted((P/'exchange').glob('*.glb')):
    if not (P/'actions'/(src.stem+'.json')).exists() or 'atlas' in src.stem:continue
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.context.scene.render.fps=24
    bpy.ops.import_scene.gltf(filepath=str(src),disable_bone_shape=True)
    sc=bpy.context.scene
    rig=next(o for o in sc.objects if o.type=='ARMATURE')
    end=round(max(a.frame_range.y for a in bpy.data.actions))
    rows=[]
    for f in range(end+1):
        sc.frame_set(f)
        deps=bpy.context.evaluated_depsgraph_get()
        def mesh(o):
            ev=o.evaluated_get(deps)
            v=ev.data.vertices
            xyz=np.empty(len(v)*3,np.float32);v.foreach_get('co',xyz)
            M=np.array(ev.matrix_world)
            return xyz.reshape(-1,3)@M[:3,:3].T+M[:3,3]
        d={o.name:mesh(o) for o in sc.objects if o.type=='MESH'}
        xyz=np.vstack(list(d.values()))
        if not f:start=prev=xyz
        def mm(x):return round(float(x)*1000,3)
        def dist(v):return np.linalg.norm(v,axis=1)
        row=dict(frame=f,stepMaxMm=mm(dist(xyz-prev).max()),driftFromStartMm=mm(dist(xyz-start).max()))
        prev=xyz
        skin=d['Skin'];shoe=d['shoes05']
        for s in ['_l','_r']:
            def pt(n):return np.array(rig.matrix_world@rig.pose.bones[n+s].head)
            ankle=pt('foot')
            side=shoe[dist(shoe-ankle)<.31]
            row['shoeMin'+s]=mm(side[:,2].min())
            for name in ['Olympic bar','Grip','Lat grip','Handle']:
                targets=[v for k,v in d.items() if k.startswith(name)]
                if not targets:continue
                hand=pt('middle_01')
                grip=min(targets,key=lambda v:np.linalg.norm(v.mean(0)-hand))
                row['knuckleToHandleCenterYZ'+s]=mm(np.linalg.norm(hand[1:]-(grip.max(0)+grip.min(0))[1:]/2))
        if 'split' in src.stem:
            a=d['Seat'];foot=shoe[np.all((shoe[:,:2]>=a.min(0)[:2])&(shoe[:,:2]<=a.max(0)[:2]),axis=1)]
            row['shoeToSeatTop']=mm(foot[:,2].min()-a[:,2].max())
        if 'push_up' in src.stem or 'plank' in src.stem:
            row['upperBodyToMat']=mm(skin[skin[:,1]<-.35,2].min()-.018)
        if 'Live cable' in d:
            cable=d['Live cable'];grip=d.get('Handle',d.get('Lat grip'))
            row['cableToHandleCenter']=mm(dist(cable-(grip.max(0)+grip.min(0))/2).min())
        rows.append(row)
    print('CHECK',src.stem,rows[-1],flush=True)
    data[src.stem]=rows
(P/'reports/contact.json').write_text(json.dumps(data))
