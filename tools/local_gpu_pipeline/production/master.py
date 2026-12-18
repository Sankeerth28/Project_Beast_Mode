"""Render full cadence, export reusable presentation studio and bindable prop libraries."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from scenes import *
from render import layer
folder=D/'library'
folder.mkdir(exist_ok=True)
bpy.context.preferences.filepaths.save_version=0

def save(name):
    bpy.context.scene.render.filepath='//renders/'
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/name),compress=True,relative_remap=False)

for plank in [True,False]:
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bar=equipment(plank)
    if bar:bar.location=(0,0,1.45)
    save('mat.blend' if plank else 'platform_and_bar.blend')

bpy.ops.wm.read_factory_settings(use_empty=True)
camera(studio(bpy.context.scene),42,11,2.86,(0,0,.9))
save('studio.blend')

for kind in POC_EXERCISES:
    plank='plank' in kind
    for mode in ['natural','muscle','focus','skeleton','cutaway']:
        path=D/(kind+('_atlas' if mode!='natural' else '')+'.blend')
        bpy.ops.wm.open_mainfile(filepath=str(path))
        if mode!='natural':layer(mode)
        sc=bpy.context.scene
        cam=studio(sc)
        root=D/'renders'/kind/mode
        sc.frame_set((1+sc.frame_end)//2)
        camera(cam,64 if plank else 34,16 if plank else 10,2.41 if plank else 2.53,
               (0,-.12,.226) if plank else (0,0,.715))
        still(sc,root/'master.png',2048,1536,128)
        if mode in ['natural','muscle']:
            camera(cam,66 if plank else 35,15 if plank else 8,2.36 if plank else 2.73,
                   (0,-.12,.222) if plank else (0,0,.914))
            for frame in range(1,sc.frame_end):
                sc.frame_set(frame)
                still(sc,root/'full'/f'{frame-1:03d}.png',1280,960,24)
