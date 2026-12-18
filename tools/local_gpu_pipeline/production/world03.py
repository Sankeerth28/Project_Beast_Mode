"""Reimport candidate files and record evaluated world floor at 24 Hz."""
import bpy,json,numpy as np
from pathlib import Path
root=Path('../review03').resolve()
report={}
for src in sorted((root/'exchange').glob('*.glb')):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc=bpy.context.scene
    sc.render.fps=24
    bpy.ops.import_scene.gltf(filepath=str(src),bone_shape_scale_factor=1.0,disable_bone_shape=True)
    sc=bpy.context.scene
    last=round(max((a.frame_range.y for a in bpy.data.actions),default=0))
    rows=[]
    for frame in range(last+1):
        sc.frame_set(frame)
        deps=bpy.context.evaluated_depsgraph_get()
        row={}
        for obj in sc.objects:
            if obj.type!='MESH':continue
            o=obj.evaluated_get(deps)
            v=o.data.vertices
            if not len(v):continue
            xyz=np.empty(len(v)*3,np.float32)
            v.foreach_get('co',xyz)
            z=np.array(o.matrix_world[2])
            height=xyz.reshape(-1,3)@z[:3]+z[3]
            if not np.isfinite(height).all():raise ValueError(obj.name)
            row[obj.name]=round(float(height.min())*1000,2)
        rows.append(row)
    report[src.name]=rows
    lo=[min(r.values()) for r in rows]
    print('WORLD',src.name,len(rows),min(lo),max(lo),flush=True)
(root/'reports/world-floor-mm.json').write_text(json.dumps(report))
