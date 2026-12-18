"""Write portable GLBs with a single scene clip. Retain the editable source objects."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from scenes import *

def merge(parts,name):
    # Bake only hard-surface modifiers. Merge parts with identical motion into a single node.
    bpy.ops.object.select_all(action='DESELECT')
    bpy.context.view_layer.objects.active=parts[0]
    for ob in parts:ob.select_set(True)
    bpy.ops.object.convert(target='MESH')
    bpy.ops.object.join()
    result=bpy.context.object
    result.name=name
    return result

def hardware():
    hard=[ob for ob in bpy.context.scene.objects if ob.type=='MESH' and not ob.vertex_groups]
    for ob in hard:
        for m in ob.modifiers:
            if m.type=='BEVEL':m.segments=1
    bar=next((o for o in hard if o.name.startswith('Olympic bar')),None)
    if bar:
        static=[o for o in hard if o!=bar and o.parent!=bar]
        parts=[bar,*list(bar.children)]
        merge(static,'Platform')
        bar=merge(parts,'Olympic bar • 2200 mm')
        # The local origin of the bar is the platform beneath it. This keeps bind
        # coordinates above the platform as well as the entire animated trajectory.
        bar.data.transform(M.Translation((0,0,1)))
        for fc in bar.animation_data.action.fcurves:
            if fc.data_path=='location' and fc.array_index==2:
                for k in fc.keyframe_points:
                    k.co.y-=1
                    k.handle_left.y-=1
                    k.handle_right.y-=1
        bpy.context.scene.frame_set(0)
    elif hard:merge(hard,'Mat • non-slip')

def write(path,animated=True):
    path.parent.mkdir(exist_ok=True,parents=True)
    status=bpy.ops.export_scene.gltf(filepath=str(path),export_format='GLB',export_animation_mode='SCENE',export_anim_scene_split_object=False,
        export_force_sampling=True,export_frame_range=True,export_apply=True,export_skins=True,
        export_yup=True,export_animations=animated,export_materials='EXPORT',export_extras=True,
        export_image_format='AUTO',use_visible=True,export_keep_originals=False)
    if 'FINISHED' not in status:raise RuntimeError(path)

def split_layers():
    obj=next(o for o in bpy.context.scene.objects if o.name.startswith('Atlas •'))
    for name,mask in [('Skeletal',{1}),('Connective',{2}),('Muscle',{0,3,4}),('Focus',{5})]:
        part=obj.copy()
        part.data=obj.data.copy()
        part.name='Layer • '+name
        bpy.context.scene.collection.objects.link(part)
        bm=bmesh.new()
        bm.from_mesh(part.data)
        bmesh.ops.delete(bm,geom=[f for f in bm.faces if f.material_index not in mask],context='FACES')
        bm.to_mesh(part.data)
        bm.free()
        part.data.update()
        part['layer']=name
    bpy.data.objects.remove(obj,do_unlink=True)

if __name__=='__main__':
    for src in sorted(D.glob('*.blend')):
        bpy.ops.wm.open_mainfile(filepath=str(src))
        scene=bpy.context.scene
        if scene['atlas']:
            split_layers()
            (D/'study').mkdir(exist_ok=True)
            bpy.context.preferences.filepaths.save_version=0
            bpy.ops.wm.save_as_mainfile(filepath=str(D/'study'/src.name),compress=True)
        else:
            bpy.data.objects['AscensionHumanBody']['layer']='natural_surface'
        # Align all action keys to t=0 for players that use the last key as clip duration.
        for action in bpy.data.actions:
            for fc in action.fcurves:
                for k in fc.keyframe_points:
                    k.co.x-=1
                    k.handle_left.x-=1
                    k.handle_right.x-=1
        scene.frame_start=0
        scene.frame_end-=1
        scene.frame_set(0)
        scene.name=scene['exercise']
        hardware()
        write(D/('study' if scene['atlas'] else 'hero_glb')/(src.stem+'.glb'))
