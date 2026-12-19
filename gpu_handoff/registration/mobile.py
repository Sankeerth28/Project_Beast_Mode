import sys,os
from pathlib import Path
R=Path(__file__).resolve().parent
sys.path.insert(0,str(Path('tools/local_gpu_pipeline/production').resolve()))
os.environ['BEAST_OUTPUT_DIR']=str(R/'work')
(R/'work').mkdir(exist_ok=True)
from export import hardware,write,bpy
for kind in ['barbell_back_squat','forearm_plank']:
    bpy.ops.wm.open_mainfile(filepath=str(R/'trials'/(kind+'.blend')),use_scripts=False)
    sc=bpy.context.scene
    sc.name=kind
    rig=sc.objects['Atlas76']
    bpy.context.view_layer.objects.active=rig
    rig.select_set(True)
    bpy.ops.object.mode_set(mode='EDIT')
    for b in list(rig.data.edit_bones):
        if b.name.startswith('ToolSocket_'):rig.data.edit_bones.remove(b)
    bpy.ops.object.mode_set(mode='OBJECT')
    hardware()
    for a in bpy.data.actions:
        for fc in a.fcurves:
            for k in fc.keyframe_points:
                k.co.x-=1;k.handle_left.x-=1;k.handle_right.x-=1
    sc.frame_start=0;sc.frame_end-=1;sc.frame_set(0)
    write(R/'work/raw'/(kind+'_atlas.glb'),True)
