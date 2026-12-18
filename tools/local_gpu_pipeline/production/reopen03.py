import bpy
from pathlib import Path
root=Path('workstation_artifacts/r3/reopen/review03').resolve()
for src in sorted(root.rglob('*.blend')):
    bpy.ops.wm.open_mainfile(filepath=str(src),load_ui=False,use_scripts=False)
    sc=bpy.context.scene
    sc.frame_set((sc.frame_start+sc.frame_end)//2)
    bad=[i.name for i in bpy.data.images if i.source=='FILE' and (not i.packed_file or not i.size[0])]
    print('CHECK',src.name,len(sc.objects),bad,len(bpy.data.libraries),flush=True)
    assert sc.objects and not bad and not any(o.library for o in sc.objects)
