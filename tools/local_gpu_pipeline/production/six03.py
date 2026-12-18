"""Eight-library motion R&D. Distances are metres. Never install these studies."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from pilots03 import *
from movement import elbow,align
from mathutils import Quaternion as Q
names=['conventional_deadlift','incline_db_press','lat_pulldown','push_up','bulgarian_split_squat','rowing_ergometer_intervals']
def fixture(name,delta):
    assets=append(P/'masters'/(name+'.blend') if name in ['Ergometer','Pulldown'] else folder(8)/(name+'_02.blend'),lambda n:True)
    for o in assets:
        o.animation_data_clear();o.location=delta
    return assets
def clamp(a,b,l,r):
    d=b-a
    return a+d.normalized()*min(l+r-.001,max(abs(l-r)+.005,d.length))
def solve(m,s,arm,point,goal,pole,orientation,errors):
    names=['upperarm','lowerarm','hand'] if arm else ['thigh','calf','foot']
    a,b,c=[n+s for n in names];r=m.rest
    u=r[b]-r[a];v=r[c]-r[b]
    end=clamp(point,goal,u.length,v.length)
    errors.append((end-goal).length)
    joint=elbow(point,end,u.length,v.length,V(pole))
    first=joint-point;second=end-joint
    if arm:
        m.rotate(a,align(u,v,first,second));m.rotate(b,align(v,u,second,first))
    else:
        m.rotate(a,u.rotation_difference(first));m.rotate(b,v.rotation_difference(second))
    m.rotate(c,orientation)
    return end
def motion(i,name):
    sc,m=load()
    obs=sc.objects
    steel=material('Alloy',(.28,.33,.41),.33,.73)
    if i==0:bar=equipment(False)
    if i in (1,4):bench=fixture('Bench',(0,.012 if i==1 else 1.05,0))
    if i==1:
        bells=[fixture('Dumbbell',(0,0,0)) for _ in range(2)]
        obs['Backrest pivot'].location=(0,-.238,.435);obs['Backrest pivot'].rotation_euler.x=radians(30)
    if i==2:fixture('Pulldown',(0,.12,0))
    if i==3:equipment(True)
    if i==5:
        fixture('Ergometer',(0,0,0))
        for ob in list(sc.objects):
            if ob.name.startswith('Footplate'):
                ob.location=V((0,-.421,.348))-ob.rotation_euler.to_matrix()@V((0,-.39,.31))
    errors=[];times=[]
    for f in range(1,74):
        t=(1-cos(2*pi*(f-1)/72))/2
        if i==0:hip=(0,.0+.22*t,.99-.339*t);angle=5+54*t
        if i==1:hip=(0,-.168,.57);angle=-60
        if i==2:hip=(0,.027,.61);angle=-6-6*t
        if i==3:hip=(0,-.144-.018*t,.422-.14*t);angle=73+11*t
        if i==4:hip=(0,.04+.044*t,.89-.285*t);angle=9+11*t
        if i==5:hip=(0,.091+.471*t,.495);angle=19-30*t
        hip=V(hip);rot=rx(angle)
        m.rot={};m.rotate('Root',rot)
        root=m.rig.pose.bones['Root'];origin=m.rest['Root']
        root.location=root.bone.matrix_local.to_quaternion().inverted()@(hip+rot@(origin-m.hip)-origin)
        m.rotate('neck_01',rx(angle if i in [1,3] else angle*.54))
        root.keyframe_insert(data_path='location',frame=f)
        for j,sign in enumerate([1,-1]):
            s='_l' if sign==1 else '_r'
            leg=hip+rot@(m.rest['thigh'+s]-m.hip)
            shoulder=hip+rot@(m.rest['upperarm'+s]-m.hip)
            foot=(sign*.177,0,.114 if i==0 else .096)
            toe=rx(0);pole=(sign*.07,-1,0)
            if i==1:foot=(sign*.255,-.68,.096)
            if i==2:foot=(sign*.26,-.44,.187)
            if i==3:foot=(sign*.13,.737,.186);toe=rx(63);pole=(0,0,1)
            if i==4:
                foot=(sign*.14,-.34,.096) if j==0 else (sign*.14,.66,.536)
                if j:toe=rx(108);pole=(0,-1,-1)
            if i==5:foot=(sign*.17,-.315,.378);toe=rx(-45);pole=(sign*.1,0,1)
            if i==3:
                # Maintain the full leg span from ankle to hip.
                L=sum((m.rest[a+s]-m.rest[b+s]).length for a,b in [('calf','thigh'),('foot','calf')])-.0015
                foot=(foot[0],leg.y+(L*L-(foot[0]-leg.x)**2-(foot[2]-leg.z)**2)**.5,foot[2])
            solve(m,s,False,leg,V(foot),pole,toe,errors)
            if i==3:m.rotate('ball'+s,rx(24))
            if i==0:wrist=(sign*.291,-.118,shoulder.z-.522);ep=(sign*.1,1,0)
            if i==1:wrist=(sign*(.405-.18*t),shoulder.y-.11,shoulder.z+.123+.397*t);ep=(sign*.8,.68,-.3)
            if i==2:wrist=(sign*.401,-.124,1.547-.44*t);ep=(sign*.7,.5,-1)
            if i==3:wrist=(sign*.326,-.604,.090);ep=(sign*.55,1,0)
            if i==4:wrist=(sign*.185,-.387,1.155-.30*t);ep=(sign*.41,.73,-1)
            if i==5:wrist=(sign*.188,-.531+.98*t,.836-.044*t);ep=(sign*.48,1,-.5)
            r=m.rest;mid=r['middle_01'+s]-r['hand'+s];axis=r['index_01'+s]-r['pinky_01'+s]
            aim=[(0,0,-1),(0,0,1),(0,0,1),(0,-1,-.27),(0,-1,0),(0,-1,0)][i]
            hand=align(mid,axis,V(aim),V((-sign,0,0)))
            end=solve(m,s,True,shoulder,V(wrist),ep,hand,errors)
            if i not in [3,4]:
                for digit in ['index','middle','ring','pinky']:
                    for z,ang in enumerate([42,94,145],1):
                        m.rotate(f'{digit}_0{z}'+s,rx(ang if i in [1,2,5] else -ang)@hand)
            if i==3:
                for digit in ['index','middle','ring','pinky','thumb']:
                    for z in (1,2,3):m.rotate(f'{digit}_0{z}'+s,rx(-27)@hand)
            palm=end+hand@mid*.78
            if i==1:
                for part in bells[j]:move(part,palm-V((0,0,.14)),f)
        if i==0:move(bar,palm,f)
        if i==2:
            grip=V((0,palm.y,palm.z))
            move(obs['Lat grip'],grip-V((0,-.244,1.94)),f)
            lift=max(0,1.64-palm.z)
            for n in ['011','012','013']:move(obs['Stack.'+n],(0,.12,lift),f)
            connect(obs['Live cable'],(0,-.124,2.22),grip,f)
            connect(obs['Return cable'],(0,.62,2.22),(0,.62,.761+lift),f)
            connect(obs['Overhead'],(0,.62,2.22),(0,-.124,2.22),f)
        if i==5:
            move(obs['Sliding seat'],(0,hip.y-.38,0),f)
            grip=V((0,palm.y,palm.z));move(obs['Handle'],grip-V((0,-.52,.72)),f)
            connect(obs['Live cable'],(0,-.86,.79),grip,f)
        for n in m.rot:m.rig.pose.bones[n].keyframe_insert(data_path='rotation_quaternion',frame=f)
        times.append(round(max(errors[-4:])*1000,3))
    m.rig.animation_data.action.name=name
    sc.name=name
    sc['developmentOnly']=True
    (P/'reports'/(name+'.json')).write_text(json.dumps(dict(maxTargetClampMm=max(times),frameClampMm=times)))
    capture(name,sc,[34,48,51,77,64,75][i],(0,0,[.92,.76,1.16,.36,.848,.65][i]),[2.8,2.45,3.21,2.42,2.6,2.9][i],36)
for i,n in enumerate(names):
    if len(list((P/'renders'/n).glob('*.png')))<36:motion(i,n)
