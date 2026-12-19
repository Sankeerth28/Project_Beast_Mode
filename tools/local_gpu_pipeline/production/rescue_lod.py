"""Detach action libraries. Generate lighter natural motion alternatives in scratch."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from rescue_pilots import *
for src in sorted((P/'masters').glob('*.blend')):
    if os.getenv("ONLY") and src.stem not in os.environ["ONLY"].split(","):continue
    if src.stem in ['Cedar','Iris','Onyx','Spartan','Olympian','Vanguard','Ergometer','Pulldown']:continue
    bpy.ops.wm.open_mainfile(filepath=str(src))
    sc=bpy.context.scene
    acts={o.name:o.animation_data.action for o in sc.objects if o.animation_data and o.animation_data.action}
    assert acts
    bpy.data.libraries.write(str(P/'actions'/src.name),set(acts.values()),fake_user=True,compress=True)
    info=dict(fps=sc.render.fps,end=sc.frame_end,actions={k:v.name for k,v in acts.items()})
    rig=next(o for o in sc.objects if o.type=='ARMATURE')
    info['bones']={b.name:dict(parent=b.parent.name if b.parent else None,rest=[list(r) for r in b.matrix_local]) for b in rig.data.bones}
    (P/'actions'/(src.stem+'.json')).write_text(json.dumps(info))
    if src.stem.endswith('_atlas'):continue
    for o in sc.objects:
        if o.type!='MESH' or not o.vertex_groups:continue
        for mod in list(o.modifiers):
            if mod.type=='SUBSURF':o.modifiers.remove(mod)
        if len(o.data.polygons)>500:
            dec=o.modifiers.new('Development LOD','DECIMATE')
            dec.ratio=.63 if o.name=='Skin' else .44
            dec.use_collapse_triangulate=True
    if src.stem in ['barbell_back_squat','forearm_plank','conventional_deadlift']:hardware()
    sc.name=src.stem
    for act in bpy.data.actions:
        for fc in act.fcurves:
            for key in fc.keyframe_points:
                key.co.x-=1;key.handle_left.x-=1;key.handle_right.x-=1
    sc.frame_start=0;sc.frame_end-=1;sc.frame_set(0)
    write(P/'work/lod'/(src.stem+'.glb'),True)
