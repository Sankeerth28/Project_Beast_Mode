from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from drive03 import *
from math import sqrt
def plate(name,rows,mat,bone='spine_03',n=48,x=0,y=0,crest=0,arc=pi,sign=0):
    pts=[];faces=[]
    for j,(z,w,d) in enumerate(rows):
        for i in range(n+1):
            a=arc*(2*i/n-1)
            pts.append((x+w*sin(a),y-d*cos(a),z-crest*max(0,cos(a))**5+.11*sign*w*sin(a)))
            if j and i:
                h=len(pts)-1;faces.append((h-n-2,h-n-1,h,h-1))
    mesh=bpy.data.meshes.new(name);mesh.from_pydata(pts,[],faces);mesh.update()
    ob=bind(body,mesh,name,bone,mat);ob.parent=rig;ob['socket']=bone
    mod=ob.modifiers.new('Shell','SOLIDIFY');mod.thickness=.005
    mod=ob.modifiers.new('Rolled edge','BEVEL');mod.width=.002;mod.segments=2
    return ob
def jewel(n,x,y,z,w,h,m,b='spine_03'):
    mesh=bpy.data.meshes.new(n)
    mesh.from_pydata([(x-w,y,z),(x,y,z+h),(x+w,y,z),(x,y,z-h),(x,y-.029,z)],[],[(i,(i+1)%4,4) for i in range(4)])
    obj=bind(body,mesh,n,b,m);obj.parent=rig;obj['socket']=b
for k,name in enumerate(['Spartan','Olympian','Vanguard']):
    bpy.ops.wm.open_mainfile(filepath=str(P/'masters'/(['Cedar','Iris','Onyx'][k]+'.blend')))
    sc=bpy.context.scene;body=sc.objects['Skin'];rig=sc.objects['AscensionHumanRig']
    if k!=1:
        for ob in list(sc.objects):
            if ob.name.startswith(('afro','short02')):bpy.data.objects.remove(ob,do_unlink=True)
    bronze=material('Chased rim',[(.68,.32,.08),(.86,.58,.16),(.58,.73,.9)][k],.27,.89)
    iron=material('Cuirass',[(.045,.044,.054),(.385,.149,.054),(.036,.086,.128)][k],.34,.81)
    enamel=material('Enamel',[(.34,.012,.019),(.019,.166,.16),(.039,.626,.86)][k],.32,.41)
    leather=material('Oiled leather',(.043,.023,.021),.74)
    for ob in sc.objects:
        if ob.name in ['Tee','Singlet','Sports top','Shorts','Leggings']:
            for j in range(len(ob.data.materials)):ob.data.materials[j]=leather
    N=[48,36,8][k]
    plate('Torso',[(1.032,.183,.148),(1.196,.158,.136),(1.325,.227,.214),(1.421,.244,.188),(1.482,.19,.154),(1.522,.112,.117)],iron,n=N,y=-.012)
    for j in range([3,5,4][k]):
        z=1.067+j*.052;w=.185-.013*sin(j*.99);d=.164+.014*max(0,j-1)
        plate('Lames',[(z,w,d),(z+.055,w-.012,d-.01)],iron,n=N,crest=.031,y=-.022)
        plate('Seam',[(z,w+.004,d+.003),(z+.009,w+.004,d+.003)],bronze,n=N,crest=.031,y=-.022)
    for j in range([1,4,2][k]):
        z=1.50-.034*j
        plate('Gorget',[(z,.199+.012*j,.224),(z+.014,.202+.012*j,.221)],bronze,n=N,y=-.026,arc=1.42,crest=.131 if k!=1 else .102)
    jewel('Insignia',0,-.268,1.363,.036,.064,enamel)
    plate('Neck guard',[(1.477,.205,.156),(1.537,.112,.117),(1.553,.104,.109)],iron,n=N,y=-.024)
    plate('Neck rim',[(1.548,.109,.115),(1.56,.108,.113)],bronze,n=N,y=-.024)
    plate('Belt',[(.972,.197,.159),(1.053,.188,.154)],bronze,'pelvis')
    for sign,s in [(1,'_l'),(-1,'_r')]:
        for j in range([3,2,4][k]):
            z=1.397+j*.047;w=.112-.012*j
            plate('Pauldron',[(z,w,.143),(z+.049,w-.015,.12)],iron,'upperarm'+s,N,sign*(.274-.019*j),-.026,.006,pi,sign)
            plate('Rim',[(z,w+.004,.147),(z+.012,w+.004,.147)],bronze,'upperarm'+s,N,sign*(.274-.019*j),-.026,.006,pi,sign)
        z=1.397+([3,2,4][k]-1)*.047
        plate('Shoulder cap',[(z+.022,.11,.139),(z+.073,.089,.098),(z+.103,.007,.007)],iron,'upperarm'+s,N,sign*.226,-.026)
        for j in range(4):
            x=sign*(.026+j*.047)
            jewel('Tasset',x,-.172+.005*j*j,.892,.028,.152-j*.012,leather if k==0 else iron,'pelvis')
            jewel('Stud',x,-.189+.005*j*j,.992,.011,.013,bronze,'pelvis')
        if k==1:
            for j in range(4):jewel('Laurel',sign*(.025+j*.017),-.162+.005*j*j,1.761+.011*j,.013,.035,bronze,'head')
        else:
            jewel('Cheek guard',sign*.076,-.166,1.656,.035,.089,iron,'head')
    if k==1:
        plate('Diadem',[(1.739,.104,.13),(1.771,.105,.136)],bronze,'head',48,0,-.047,.013)
        jewel('Diadem gem',0,-.19,1.755,.018,.042,enamel,'head')
    else:
        plate('Helm',[(1.735,.117,.145),(1.802,.116,.142),(1.864,.075,.083),(1.88,.002,.003)],iron,'head',N,0,-.044)
        plate('Brow',[(1.731,.12,.15),(1.746,.121,.151)],bronze,'head',N,0,-.044)
        if k==0:
            jewel('Nasal',0,-.192,1.699,.015,.071,bronze,'head')
            for j in range(18):
                a=-1.1+j*.139
                jewel('Crest',0,-.048+.148*sin(a),1.798+.162*cos(a),.022,.081,enamel,'head')
        else:
            plate('Faceted mask',[(1.56,.055,.09),(1.614,.105,.146),(1.697,.121,.154)],iron,'head',8,0,-.049)
            plate('Visor',[(1.701,.122,.156),(1.725,.122,.153)],enamel,'head',8,0,-.049)
            for j in range(7):
                a=j*pi/3.0
                jewel('Star',.103*sin(a),-.174,1.774+.06*cos(a),.009,.019,bronze,'head')
    sc.frame_end=49;sc.render.fps=24
    for f in [1,25,49]:
        b=rig.pose.bones['spine_03'];b.rotation_mode='XYZ';b.rotation_euler.x=radians(.9 if f==25 else 0);b.keyframe_insert(data_path='rotation_euler',frame=f)
    save(P/'masters'/(name+'.blend'))
    cam=studio(sc)
    for i in range(24):
        sc.frame_set(1+i*2);camera(cam,15*i,6,2.26,(0,0,.95));still(sc,P/'renders'/name/f'{i:03}.png',576,640,10)
    camera(cam,27,7,1.14,(0,0,1.54));still(sc,P/'renders'/(name+'.png'),720,720,24)
