"""Inspect geometry-only alternatives before spending another render pass."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from pilots03 import *
root=P/'trials'
name='bulgarian_split_squat.blend'
bpy.ops.wm.open_mainfile(filepath=str(P/'masters'/name))
pivot=bpy.data.objects['Backrest pivot']
pivot.animation_data_clear()
pivot.location=(0,1.05-.25,.435)
pivot.rotation_euler.x=0
save(root/'masters'/name)
data={}
for src in sorted((root/'masters').glob('*.blend')):
    bpy.ops.wm.open_mainfile(filepath=str(src))
    sc=bpy.context.scene
    objs=[o for o in sc.objects if o.type=='MESH' and o.name.startswith(('Layer','Backrest pivot'))]
    assert objs
    rows=[]
    for f in range(1,sc.frame_end+1):
        sc.frame_set(f)
        rows.append({o.name:round(float(positions(o)[:,2].min())*1000,2) for o in objs})
    data[src.stem]=rows
    print('TRIAL',src.stem,rows[0],flush=True)
(root/'reports/floor-mm.json').write_text(json.dumps(data))
