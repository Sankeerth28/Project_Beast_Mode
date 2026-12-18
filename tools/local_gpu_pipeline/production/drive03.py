from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from refine import *
P=Path('../review03').resolve()
def capture(name,sc,angle,target,scale,count):
    sc.frame_set(1)
    save(P/'masters'/(name+'.blend'))
    cam=studio(sc);camera(cam,angle,12,scale,target)
    for i in range(count):
        sc.frame_set(1+i*2)
        path=P/'renders'/name/f'{i:03}.png'
        if not path.exists():still(sc,path,720,576,10)
def line(label,a,b,m):
    bpy.ops.mesh.primitive_cylinder_add(vertices=12,radius=.005,depth=1)
    o=bpy.context.object;o.name=label;o.data.materials.append(m)
    return o
def connect(o,a,b,f):
    d=V(b)-V(a)
    o.location=(V(a)+V(b))/2;o.scale.z=d.length;o.rotation_mode='QUATERNION';o.rotation_quaternion=d.to_track_quat('Z','Y')
    for p in ['location','scale','rotation_quaternion']:o.keyframe_insert(data_path=p,frame=f)
def move(o,loc,f):
    o.location=loc;o.keyframe_insert(data_path='location',frame=f)
if __name__=='__main__':
    for name in ['Pulldown','Ergometer']:
        bpy.ops.wm.open_mainfile(filepath=str(folder(8)/(name+'_02.blend')))
        sc=bpy.context.scene;sc.render.fps=24;sc.frame_start=1;sc.frame_end=73
        obs=sc.objects;mat=material('Steel cable',(.31,.38,.43),.3,.6)
        a=line('Live cable',0,0,mat)
        if name=='Pulldown':
            bpy.data.objects.remove(obs['Cable'],do_unlink=True)
            b=line('Return cable',0,0,mat)
            c=line('Overhead',0,0,mat)
        for f in range(1,74):
            t=(1-cos(2*pi*(f-1)/72))*.5
            if name=='Pulldown':
                move(obs['Lat grip'],(0,0,-.55*t),f)
                for ob in obs:
                    if ob.name.startswith('Stack') and ob.name[-3:] in ['011','012','013']:move(ob,(0,0,.55*t),f)
                connect(a,(0,-.244,2.22),(0,-.244,1.94-.55*t),f)
                connect(b,(0,.5,2.22),(0,.5,.761+.55*t),f)
                connect(c,(0,.5,2.22),(0,-.244,2.22),f)
            else:
                move(obs['Sliding seat'],(0,-.37+.63*t,0),f)
                move(obs['Handle'],(0,.14+1.0*t,-.065+.14*t),f)
                connect(a,(0,-.86,.79),(0,-.38+t,.655+.14*t),f)
        capture(name,sc,49 if name=='Pulldown' else 67,(0,0,1.16 if name=='Pulldown' else .46),3.32 if name=='Pulldown' else 2.89,36)
