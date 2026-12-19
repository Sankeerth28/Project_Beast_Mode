"""In Blender 4.5, run from repository root. Writes only the candidate workspace."""
from pathlib import Path
from math import radians,cos,sin,pi
import json,sys,os
import bpy,bmesh,numpy as np
from mathutils import Matrix as M, Vector as V
HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
sys.path.insert(0,str(HERE.parent))
from movement import Motion
from render_previews import _configure_cycles_optix
from build_anatomy import POC_EXERCISES
W=Path(os.environ.get('BEAST_OUTPUT_DIR','workstation_artifacts')).resolve()
D=W/'candidate'
D.mkdir(exist_ok=True)
ATLAS=W/'atlas'/'human-muscle-rig-1.0.0'/'human-muscle-rig.glb'
credit="human-muscle-rig © 2026 Robin Neubauer, CC BY 4.0. Adapted from BodyParts3D, © The Database Center for Life Science, CC BY 4.0. See NOTICE."
def material(name,rgb,rough=.55,metal=0):
    mat=bpy.data.materials.new(name)
    mat.use_nodes=True
    mat.diffuse_color=(*rgb,1.)
    n=mat.node_tree.nodes.get("Principled BSDF")
    n.inputs['Base Color'].default_value=(*rgb,1.)
    n.inputs['Roughness'].default_value=rough
    n.inputs['Metallic'].default_value=metal
    return mat

def uniform(body):
    # Blend the forefoot weights at the metatarsal crease. The original boot
    # weights pinch the tips together when the toes are extended in a plank.
    for v in body.data.vertices:
        if v.co.z < .132 and v.co.y<-.087:
            s='_l' if v.co.x>0 else '_r'
            t=min(1,max(0,(-v.co.y-.106)/.078))
            t=t*t*(3-2*t)
            for g in list(v.groups):body.vertex_groups[g.group].remove([v.index])
            body.vertex_groups['foot'+s].add([v.index],1-t,'REPLACE')
            body.vertex_groups['ball'+s].add([v.index],t,'REPLACE')
    # Split the compression suit's hem and sleeves in rest space. New vertices
    # interpolate existing UVs and armature weights through bmesh.
    mesh=body.data
    bm=bmesh.new()
    bm.from_mesh(mesh)
    for z in [.142,.153,.673,.685,1.064,1.097,1.547]:
        bmesh.ops.bisect_plane(bm,geom=list(bm.verts)+list(bm.edges)+list(bm.faces),dist=.00001,plane_co=(0,0,z),plane_no=(0,0,1))
    for x in (-.316,-.304,.316,.304):
        bmesh.ops.bisect_plane(bm,geom=list(bm.verts)+list(bm.edges)+list(bm.faces),dist=.00001,plane_co=(x,0,0),plane_no=(1,0,0))
    bm.to_mesh(mesh)
    bm.free()
    mesh.update()
    for mat in [material('Flex • obsidian',(.014,.023,.044),.68),
                material('Core • petrol',(.016,.143,.165),.56),
                material('Binding • sulphur',(.61,.92,.042),.48),
                material('Grip • graphite',(.034,.049,.079),.63)]:
        mesh.materials.append(mat)
    for poly in mesh.polygons:
        x,y,z=poly.center
        i=0
        if z<.142:i=4
        elif z<.153:i=3
        elif abs(x)<.24 and .673<=z<1.097:
            i=3 if z<.685 else 1
            if 1.064<=z:i=4
        elif abs(x)<.316 and 1.097<=z<1.547:
            i=3 if abs(x)>.304 else 2
        poly.material_index=i
        poly.use_smooth=True
    mesh.update()

def atlas_mesh(obj,exercise):
    meta=json.loads(ATLAS.with_suffix('.json').read_text())
    catalog={m['cell']:m for m in meta['structures']}
    by_id={s["id"]:s for s in meta["structures"]}
    for patch in meta["patches"]:
        catalog[patch["cell"]]=by_id[patch["covering"]]
    # Exclude the coarse surface proxy. Keep its underlying meshes in 3 selectable layers.
    bm=bmesh.new()
    bm.from_mesh(obj.data)
    bmesh.ops.delete(bm,geom=[f for f in bm.faces if f.material_index==3],context='FACES')
    bm.to_mesh(obj.data)
    bm.free()
    mesh=obj.data
    mats=[material('Muscle • superficial',(.49,.046,.034),.41),
          material('Bone • ivory',(.84,.715,.466),.48),
          material('Connective • pearl',(.78,.75,.625),.46),
          material('Muscle • deep',(.305,.021,.021),.43),
          material('Muscle • adjacent',(.65,.093,.058),.43),
          material('Focus • group',(.55,.052,.035),.42)]
    for i,mat in enumerate(mats):
        if i<len(mesh.materials):mesh.materials[i]=mat
        else:mesh.materials.append(mat)
    ids=set()
    for poly in mesh.polygons:
        poly.use_smooth=True
        cell=int(mesh.uv_layers.active.data[poly.loop_start].uv.x*512)
        info=catalog.get(cell)
        if info:ids.add(info['id'])
        if poly.material_index==0:
            if not info:raise ValueError(cell)
            focus= ('vastus_','rectus_femoris','gluteus_maximus') if exercise=='barbell_back_squat' else ('rectus_abdominis','external_oblique','internal_oblique','transversus_abdominis')
            poly.material_index=5 if info['base'].startswith(focus) else [0,3,4][(cell//2)%3]
    obj['attribution']=credit
    obj['structureCount']=len(ids)
    (D/'atlas-structures.json').write_text(json.dumps([r for r in meta['structures'] if r['id'] in ids],indent=2))
    return mats

def prop(name,mat,pos,dims,radius=0,bevel=.002,parent=None):
    if radius:
        bpy.ops.mesh.primitive_cylinder_add(vertices=64,radius=radius,depth=dims,location=pos,rotation=(0,pi/2,0))
    else:
        bpy.ops.mesh.primitive_cube_add(size=1,location=pos)
        bpy.context.object.dimensions=dims
    obj=bpy.context.object
    obj.name=name
    bpy.ops.object.transform_apply(location=True,rotation=True,scale=True)
    obj.data.materials.append(mat)
    if bevel:
        mod=obj.modifiers.new('Edge radius','BEVEL');mod.width=bevel;mod.segments=3
        obj.modifiers.new('Weighted normals','WEIGHTED_NORMAL')
    if parent:obj.parent=parent
    return obj

def equipment(plank):
    graphite=material('Carbon rubber',(.027,.037,.057),.64)
    trim=material('Lime trim',(.57,.77,.029),.4)
    alloy=material('Machined steel',(.42,.47,.52),.28,.89)
    ring=material('Slate rim',(.09,.113,.14),.45,.36)
    if plank:
        prop('Mat • non-slip',graphite,(0,-.13,.009),(.82,2.20,.018),bevel=.008)
        for sign in (-1,1):
            prop('Mat • border',trim,(sign*.381,-.13,.018),(.004,2.12,.0005),bevel=0)
        return None
    prop('Platform',graphite,(0,0,.009),(2.46,1.40,.018),bevel=.007)
    for sign in (-1,1):
        for dx in range(7):
            prop('Stance mark',trim,(sign*(.11+dx*.035),-.368,.018),(.004,.04 if dx%3==0 else .019,.0005),bevel=0)
    bar=prop('Olympic bar • 2200 mm',alloy,(0,0,0),2.2,.014)
    for side in (-1,1):
        def disk(label,mat,x,w,r):
            prop(label,mat,(side*x,0,0),w,r,min(.003,.32*w),bar)
        disk('Sleeve',alloy,.87,.46,.025)
        disk('Shoulder',ring,.646,.03,.044)
        disk('Bumper',graphite,.702,.082,.225)
        disk('Raised rim',ring,.744,.006,.195)
        disk('Recess',graphite,.748,.006,.178)
        disk('Plate stripe',trim,.752,.003,.156)
        disk('Plate face',graphite,.7545,.004,.148)
        disk('Steel hub',alloy,.755,.016,.067)
        disk('Lock collar',ring,.785,.045,.046)
        disk('Cap',trim,1.101,.003,.019)
        disk('Grip mark',ring,.44,.008,.0146)
    return bar

def positions(obj):
    ev=obj.evaluated_get(bpy.context.evaluated_depsgraph_get())
    a=np.empty(len(ev.data.vertices)*3,dtype=np.float32)
    ev.data.vertices.foreach_get('co',a)
    a=a.reshape((-1,3))
    return a@np.array(ev.matrix_world.to_3x3()).T+np.array(ev.matrix_world.translation)

def fit(m,body,kind):
    if kind=='forearm_plank':
        m.offset=.30
        for _ in range(7):
            m.pose(kind,.25)
            xyz=positions(body)
            foot=xyz[xyz[:,1]>.43,2].min()
            elbow=xyz[xyz[:,1]<-.42,2].min()
            m.offset+=float(.0188-foot)
            m.plankAngle+=float((elbow-foot)*105)
        print('PLANK',m.plankAngle,m.offset)
    else:
        for _ in range(2):
            m.pose(kind,.25)
            m.ankle+=float(.019-positions(body)[:,2].min())
        print('ANKLE',m.ankle)

def open_base(atlas,kind):
    if atlas:
        bpy.ops.wm.read_factory_settings(use_empty=True)
        bpy.ops.import_scene.gltf(filepath=str(ATLAS),bone_heuristic='BLENDER',import_shading='NORMALS')
        obj=bpy.data.objects['human-muscle-rig']
        rig=bpy.data.objects['Armature']
        for o in list(bpy.data.objects):
            if o not in [obj,rig]:bpy.data.objects.remove(o,do_unlink=True)
        obj.name='Atlas • muscles, bones and connective tissue'
        atlas_mesh(obj,kind)
    else:
        bpy.ops.wm.open_mainfile(filepath=str(W/'intermediate'/'human_base.blend'))
        rig=bpy.data.objects['AscensionHumanRig']
        obj=bpy.data.objects['AscensionHumanBody']
        uniform(obj)
    bpy.context.preferences.filepaths.save_version=0
    bpy.data.use_autopack=False
    for ob in bpy.context.scene.objects:
        ob.animation_data_clear()
    bpy.ops.outliner.orphans_purge(do_recursive=True)
    return rig,obj

def create(kind,atlas):
    plank=kind=='forearm_plank'
    rig,obj=open_base(atlas,kind)
    motion=Motion(rig,atlas)
    fit(motion,obj,kind)
    bar=equipment(plank)
    motion.animate(kind,bar)
    rig.name='Atlas76' if atlas else 'Human53'
    scene=bpy.context.scene
    scene['exercise']=kind
    scene['atlas']=atlas
    scene['source']='human-muscle-rig 1.0.0, CC BY 4.0' if atlas else 'Project Beast Mode hm08 Warrior, CC0 / MIT'
    for img in bpy.data.images:
        if img.source=='FILE' and img.packed_file:
            buf=bytes(img.packed_file.data)
            loc=W/'intermediate'/'textures'/Path(img.name).name
            loc.parent.mkdir(exist_ok=True,parents=True)
            loc.write_bytes(buf)
            img.filepath_raw='//textures/'+img.name
            img.pack(data=buf,data_len=len(buf))
        if img.source=='FILE' and img.packed_file:img.filepath='//textures/'+img.name
    from collections import Counter
    print('SLOTS',Counter(p.material_index for p in obj.data.polygons))
    path=D/(kind+('_atlas' if atlas else ''))
    bpy.ops.wm.save_as_mainfile(filepath=str(path.with_suffix('.blend')),compress=True,relative_remap=False)
    for f in (1,(scene.frame_end+1)//2,scene.frame_end):
        scene.frame_set(f)
        pts=positions(obj)
        print('BOUNDS',path.name,f,np.round(pts.min(0),4),np.round(pts.max(0),4))
        if plank:
            for lo,hi in [(-1.3,-.93),(-.93,-.81),(-.81,-.67),(-.67,-.47),(.42,1.3)]:
                sub=pts[(pts[:,1]>lo)&(pts[:,1]<=hi)]
                if len(sub):print('CONTACT',lo,round(sub[:,2].min(),4))

def studio(scene):
    backend,devices=_configure_cycles_optix(scene,'OPTIX',32)
    print('RENDER_DEVICE',backend,devices,flush=True)
    scene.render.resolution_percentage=100
    scene.render.image_settings.file_format='PNG'
    scene.render.image_settings.color_mode='RGB'
    scene.render.film_transparent=False
    scene.render.use_persistent_data=True
    scene.cycles.denoiser='OPTIX'
    scene.view_settings.exposure=-.28
    world=bpy.data.worlds.new('Charcoal cyclorama')
    scene.world=world
    world.use_nodes=True
    world.node_tree.nodes.get('Background').inputs[0].default_value=(.19,.24,.32,1)
    world.node_tree.nodes.get('Background').inputs[1].default_value=.5
    bpy.ops.mesh.primitive_plane_add(size=200)
    bpy.context.object.data.materials.append(material('Stage',(.055,.071,.094),.78))
    def area(name,point,power,color,size):
        light=bpy.data.lights.new(name,'AREA')
        light.energy=power
        light.color=color
        light.shape='DISK'
        light.size=size
        o=bpy.data.objects.new(name,light)
        scene.collection.objects.link(o)
        o.location=point
        o.rotation_euler=(V((0,0,.8))-o.location).to_track_quat('-Z','Y').to_euler()
    area('Softbox',(-2.2,-3,4.2),370,(1,.85,.71),2.8)
    area('Fill',(3,-2,2.6),235,(.75,.87,1),2.6)
    area('Rim',(-.4,2.8,3.6),560,(.65,.84,1),1.9)
    cam=bpy.data.cameras.new('Review lens')
    o=bpy.data.objects.new('Camera',cam)
    scene.collection.objects.link(o)
    scene.camera=o
    cam.type='ORTHO'
    return o

def camera(cam,angle,tilt,scale,target):
    cam.data.ortho_scale=scale
    a=radians(angle)
    t=radians(tilt)
    cam.location=V(target)+V((sin(a)*cos(t),-cos(a)*cos(t),sin(t)))*5
    cam.rotation_euler=(V(target)-cam.location).to_track_quat('-Z','Y').to_euler()

def still(scene,name,w=960,h=720,samples=32):
    scene.render.resolution_x=w
    scene.render.resolution_y=h
    scene.cycles.samples=samples
    name.parent.mkdir(exist_ok=True,parents=True)
    scene.render.filepath=str(name)
    bpy.ops.render.render(write_still=True)

if __name__=='__main__':
    for kind in POC_EXERCISES:
        for atlas in ((False,) if os.environ.get("NATURAL_ONLY") else (False,True)):
            create(kind,atlas)
