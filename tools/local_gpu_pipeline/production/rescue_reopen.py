from pathlib import Path
import bpy
P=Path('../handoff/work/unpack/handoff').resolve()
for f in sorted(P.rglob('*.blend')):
    if f.parent.name=='actions':
        with bpy.data.libraries.load(str(f)) as (src,dst):assert src.actions
    else:
        bpy.ops.wm.open_mainfile(filepath=str(f),load_ui=False,use_scripts=False)
        sc=bpy.context.scene
        sc.frame_set((sc.frame_start+sc.frame_end)//2)
        assert sc.objects and not any(o.library for o in sc.objects)
        for i in bpy.data.images:
            if i.source=='FILE':assert i.packed_file and i.size[0],i.name
        if f.parent.name=='mapped':
            maps=[i for i in bpy.data.images if i.name.startswith(('skin_','weave_')) and i.name.endswith('.png')]
            assert len(maps)==4 and all(tuple(i.size)==(2048,2048) for i in maps)
    print('REOPEN',f.relative_to(P),flush=True)
