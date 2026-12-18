from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from refine import *
for parent in [4,1,6]:
    for src in folder(parent).glob('*_02.blend'):
        bpy.ops.wm.open_mainfile(filepath=str(src))
        sc=bpy.context.scene
        for o in sc.objects:
            if o.type!='MESH':continue
            if not o.data.uv_layers:
                uv=o.data.uv_layers.new()
                for loop in o.data.loops:
                    x,y,z=o.data.vertices[loop.vertex_index].co
                    uv.data[loop.index].uv=(.5+x,.5+y+z*.2)
        if parent==4:
            bpy.data.objects['Skin']['layer']='natural_surface'
            for o in sc.objects:
                if o.animation_data and o.animation_data.action:
                    for fc in o.animation_data.action.fcurves:
                        for key in fc.keyframe_points:key.co.x-=1;key.handle_left.x-=1;key.handle_right.x-=1
            sc.frame_start=0;sc.frame_end-=1;sc.frame_set(0)
            hardware()
        dest=folder({4:5,1:1,6:7}[parent])/'raw02'
        write(dest/(src.stem[:-3]+'.glb'),parent!=1)
        if parent==1:
            for o in sc.objects:
                if o.type=='MESH' and len(o.data.vertices)>500:
                    mod=o.modifiers.new('LOD','DECIMATE');mod.ratio=.64
            write(dest/(src.stem[:-3]+'_lod.glb'),False)
