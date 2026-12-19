import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from drive03 import *
root=Path('../handoff').resolve()
for n in sys.argv[sys.argv.index('--')+1:]:
    bpy.ops.wm.open_mainfile(filepath=str(root/'masters'/(n+'.blend')))
    sc=bpy.context.scene
    cam=studio(sc)
    p='plank' in n
    split='split' in n
    camera(cam,64 if split else 83 if p else 40,12,2.6 if split else 2.38 if p else 2.74,(0,0,.848) if split else (0,-.12,.24) if p else (0,0,.91))
    for i in range(8):
        sc.frame_set(1+round(i*(sc.frame_end-1)/8))
        still(sc,root/'renders'/n/f'{i:03}.png',800,640,12)
