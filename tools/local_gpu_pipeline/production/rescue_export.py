from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from rescue_pilots import *
bpy.context.preferences.filepaths.save_version=0
for src in sorted((P/'masters').glob('*.blend')):
    if src.stem not in ("barbell_back_squat","forearm_plank","barbell_back_squat_atlas","forearm_plank_atlas","lat_pulldown","rowing_ergometer_intervals","incline_db_press","bulgarian_split_squat"):continue
    if os.getenv("ONLY") and src.stem not in os.environ["ONLY"].split(","):continue
    bpy.ops.wm.open_mainfile(filepath=str(src))
    sc=bpy.context.scene
    if any(o.library for o in bpy.data.objects):raise RuntimeError('Linked geometry')
    bpy.data.batch_remove(list(bpy.data.libraries))
    for img in bpy.data.images:
        if img.source=='FILE':
            if not img.packed_file:raise ValueError(img.name)
            for item in img.packed_files:item.filepath='//textures/'+img.name
    if src.stem in ['Ergometer','Pulldown']:continue
    sc.name=src.stem.removesuffix('_atlas')
    static=src.stem in ('Cedar','Iris','Onyx')
    if src.stem in ['barbell_back_squat','forearm_plank','conventional_deadlift','barbell_back_squat_atlas','forearm_plank_atlas']:hardware()
    if not static:
        for act in bpy.data.actions:
            for fc in act.fcurves:
                for key in fc.keyframe_points:
                    key.co.x-=1;key.handle_left.x-=1;key.handle_right.x-=1
        sc.frame_start=0;sc.frame_end-=1;sc.frame_set(0)
    write(W/'raw'/(src.stem+'.glb'),not static)
