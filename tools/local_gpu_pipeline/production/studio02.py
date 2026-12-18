from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from refine import *
def fresh():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    for screen in bpy.data.screens:
        for a in screen.areas:
            for s in a.spaces:
                if s.type=='FILE_BROWSER' and s.params:s.params.directory=b'/'*512;s.params.directory=b'//'
    global black,metal,accent
    black=material('Carbon',(.019,.024,.038),.58)
    metal=material('Titanium',(.18,.21,.24),.28,.82)
    accent=material('Signal',(.53,.76,.04))
def box(n,p,d,m=None):return prop(n,m or black,p,d,bevel=.006)
def drum(n,p,w,r,m=None):return prop(n,m or metal,p,w,r,.003)
def finish(n,angle,size,z,section=8):
    save(folder(section)/(n+'_02.blend'))
    sc=bpy.context.scene;cam=studio(sc)
    shot(sc,cam,'equipment/'+n+'.png',angle,20,size,(0,0,z))
fresh()
drum('Grip',(0,0,.14),.44,.016)
for s in [-1,1]:
    drum('Bell',(.157*s,0,.14),.112,.14,black)
    drum('Ring',(.215*s,0,.14),.006,.104,accent)
    drum('Hub',(.22*s,0,.14),.012,.09)
finish('Dumbbell',42,.74,.14)
fresh()
for s in [-1,1]:
    box('Rack upright',(s*.55,0,1.14),(.075,.075,2.28))
    box('Foot',(s*.55,0,.035),(.09,1.24,.07))
    box('J cup',(s*.55,-.1,1.44),(.085,.16,.045),metal)
    box('Stop',(s*.55,-.17,1.48),(.084,.025,.09),accent)
    for i in range(12):box('Index',(s*.55,-.039,.53+.07*i),(.027,.003,.006),metal)
drum('Pull up',(0,0,2.21),1.12,.016)
finish('Rack',32,3.04,1.13)
fresh()
for y in [-.47,.43]:
    box('Foot',(0,y,.031),(.63,.084,.062))
    box('Support',(0,y,.21),(.065,.06,.36),metal)
box('Spine',(0,0,.34),(.1,1.14,.08))
box('Seat',(0,-.43,.438),(.33,.31,.076))
bpy.ops.mesh.primitive_cube_add(size=1,location=(0,-.25,.435))
pad=bpy.context.object;pad.name='Backrest pivot';pad.data.transform(M.Diagonal((.32,.89,.075,1)));pad.data.transform(M.Translation((0,.445,0)));pad.rotation_euler.x=radians(30);pad.data.materials.append(black)
pad.modifiers.new('Padded rim','BEVEL').width=.024
finish('Bench',63,1.88,.43)
fresh()
box('Rail',(0,0,.24),(.15,2.28,.12),metal)
for y in [-1,1]:box('Feet',(0,y,.112),(.6,.122,.22))
box('Sliding seat',(0,.38,.351),(.33,.26,.088))
drum('Flywheel',(0,-.9,.53),.25,.27,black)
drum('Axle',(0,-.9,.53),.277,.2)
drum('Handle',(0,-.52,.72),.5,.016)
for s in [-1,1]:box('Footplate',(.17*s,-.39,.31),(.14,.285,.047)).rotation_euler.x=-.8
finish('Ergometer',65,2.82,.38)
fresh()
box('Platform',(0,0,.045),(1.12,1.37,.09))
for s in [-1,1]:
    box('Cable guide',(s*.19,.498,1.16),(.04,.055,2.27),metal)
    drum('Thigh roll',(s*.133,-.25,.67),.225,.082,black)
for i in range(14):box('Stack',(0,.5,.14+.046*i),(.338,.22,.041))
box('Seat',(0,-.09,.481),(.39,.4,.09));box('Post',(0,-.09,.25),(.08,.08,.48),metal)
box('Beam',(0,.2,2.27),(.14,.83,.08))
drum('Pulley',(0,-.19,2.22),.092,.077,accent)
box('Cable',(0,-.244,2.08),(.006,.006,.28),metal)
drum('Lat grip',(0,-.244,1.94),1.19,.016)
finish('Pulldown',38,3.2,1.12)
fresh()
drum('Roller',(0,0,.075),.46,.075,black)
for i in range(14):drum('Rib',(-.208+i*.032,0,.075),.009,.076)
bpy.ops.mesh.primitive_torus_add(major_radius=.207,minor_radius=.008,location=(0,-.36,.009))
bpy.context.object.data.materials.append(accent)
finish('Recovery',35,1.05,.1)
fresh()
bronze=material('Bronze',(.55,.239,.053),.27,.81)
for i in range(3):
    bpy.ops.mesh.primitive_cylinder_add(vertices=96,radius=1.61-i*.146,depth=.084,location=(0,0,.042+.084*i))
    bpy.context.object.data.materials.append(bronze if i==1 else black)
for x in [-1.46,-1,1,1.46]:
    for h,z,r,m in [(3,1.5,.147,black),(.18,.09,.208,bronze),(.16,2.93,.23,bronze)]:
        bpy.ops.mesh.primitive_cylinder_add(vertices=16,radius=r,depth=h,location=(x,1,z))
        bpy.context.object.data.materials.append(m)
for radius in [1,1.08]:
    bpy.ops.mesh.primitive_torus_add(major_radius=radius,minor_radius=.024,location=(0,1.18,1.68),rotation=(pi/2,0,0))
    bpy.context.object.data.materials.append(bronze)
finish('Halo',18,4.72,1.46,9)
for name in ['masculine','masculine_lod']:
    fresh()
    bpy.ops.import_scene.gltf(filepath=str(base/'mobile02'/(name+'.glb')))
    sc=bpy.context.scene;cam=studio(sc)
    for wire in [False,True]:
        if wire:
            for o in list(sc.objects):
                if o.type=='MESH' and o.vertex_groups:
                    o.data.materials.clear();o.data.materials.append(accent)
                    o.modifiers.new('Topology','WIREFRAME').thickness=.00085
        shot(sc,cam,name+str(wire)+'.png',30,6,1.08,(0,0,1.34))
