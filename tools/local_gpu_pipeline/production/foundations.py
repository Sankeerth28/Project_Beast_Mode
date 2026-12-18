"""Three adjustable contour studies on the same hm08 binding. No identity fields."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from scenes import *
from export import write
from math import exp

def delta(point):
    x,y,z=point
    def fall(center,width):
        return exp(-((z-center)/width)**2)
    trunk=exp(-(abs(x)/.231)**8)
    hip=fall(.944,.148)*trunk
    waist=fall(1.142,.105)*trunk
    shoulder=fall(1.431,.214)
    chest=fall(1.345,.079)*exp(-((abs(x)-.079)/.07)**2)*max(0,min(1,-y/.086))
    # Local changes roll off before the wrist and the outer limbs.
    jaw=fall(1.605,.05)
    return V((x*(.157*hip-.11*waist-.145*shoulder*exp(-(abs(x)/.35)**4)-.082*jaw),
              y*(.086*hip-.095*waist-.045*shoulder)-.042*chest,0))

def make(label,value):
    rig,body=open_base(False,'standing')
    rig.name='Human53'
    sc=bpy.context.scene
    sc.name=label
    sc['proportionPreset']=label
    body.shape_key_add(name='Athletic')
    key=body.shape_key_add(name='Hip and shoulder contour')
    for v in key.data:v.co+=delta(v.co)
    key.value=value
    rig.location.z-=positions(body)[:,2].min()
    bpy.context.view_layer.update()
    for img in bpy.data.images:
        if img.packed_file:
            img.filepath_raw='//textures/'+img.name
    root=D/'foundations'/label
    root.mkdir(exist_ok=True,parents=True)
    bpy.ops.wm.save_as_mainfile(filepath=str(root/(label+'.blend')),compress=True,relative_remap=False)
    # Bake the selected contour only for the runtime copy, keeping the source slider.
    body.shape_key_add(name='Baked',from_mix=True)
    target=[v.co.copy() for v in body.data.shape_keys.key_blocks['Baked'].data]
    body.shape_key_clear()
    for v,co in zip(body.data.vertices,target):v.co=co
    bpy.context.view_layer.update()
    write(root/(label+'.glb'),False)
    cam=studio(sc)
    for i in range(48):
        camera(cam,7.5*i,6,2.02,(0,0,.886))
        still(sc,root/'frames'/f'{i:03d}.png',560,640,16)
    # Work on the mobile copy only.
    for obj in list(sc.objects):
        if obj.type in ('LIGHT','CAMERA') or (obj.type=='MESH' and not obj.vertex_groups):
            bpy.data.objects.remove(obj,do_unlink=True)
    modifier=body.modifiers.new('Mobile silhouette','DECIMATE')
    modifier.ratio=.55
    write(root/(label+'_lod1.glb'),False)

for label,value in [('masculine',0.),('neutral',.52),('feminine',1.)]:
    make(label,value)
