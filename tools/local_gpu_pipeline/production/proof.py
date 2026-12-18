from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from scenes import *
for src in sorted(D.glob('*.blend')):
    bpy.ops.wm.open_mainfile(filepath=str(src))
    sc=bpy.context.scene
    plank='plank' in src.stem
    cam=studio(sc)
    sc.frame_set((1+sc.frame_end)//2)
    for angle in [45,90]:
        camera(cam,angle,13 if plank else 12,2.52 if not plank else 2.28,(0,-.12,.22) if plank else (0,0,.71))
        still(sc,D/'proof'/(src.stem+str(angle)+'.png'),832,640,16)
