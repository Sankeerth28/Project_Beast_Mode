"""World-space pose constraints. Coordinates in metres, Z up, face toward -Y."""
from math import cos, pi, radians, sqrt
import bpy
from mathutils import Vector as V, Matrix as M, Quaternion as Q

def rx(a):
    return Q((1,0,0), radians(a))

def elbow(a,b,u,v,pole):
    d=(b-a).length
    if d>u+v+0.0002 or d<abs(u-v):
        raise ValueError(f"Unreachable limb target {d:.4f} for {u:.4f}+{v:.4f}")
    n=(b-a).normalized()
    span=(u*u-v*v+d*d)/(2*d)
    side=(pole-n*n.dot(pole)).normalized()
    return a+n*span+side*sqrt(max(0,u*u-span*span))

def align(first,second,aim,ref):
    def axes(x,y):
        x=x.normalized()
        z=x.cross(y).normalized()
        return M((x,z.cross(x),z)).transposed()
    return (axes(aim,ref)@axes(first,second).transposed()).to_quaternion()

class Motion:
    def __init__(self,rig,atlas=False):
        self.rig=rig
        self.atlas=atlas
        rig.animation_data_clear()
        rig.matrix_world=M.Identity(4)
        for p in rig.pose.bones:
            p.matrix_basis=M.Identity(4)
            p.rotation_mode='QUATERNION'
        for c in list(rig.constraints):
            rig.constraints.remove(c)
        self.rest={b.name:b.head_local.copy() for b in rig.data.bones}
        self.root='root' if atlas else 'Root'
        self.arm='upper_arm' if atlas else 'upperarm'
        self.fore='forearm' if atlas else 'lowerarm'
        self.calf='shin' if atlas else 'calf'
        self.hip=(self.rest['thigh_l']+self.rest['thigh_r'])*.5
        self.shoulder=(self.rest[self.arm+'_l']+self.rest[self.arm+'_r'])*.5
        self.prev={}
        self.floor=.018
        self.ankle=.064 if atlas else .0924
        self.heel=.16 if atlas else .195
        self.plankAngle=84.
        self.offset=0.
        self.scale=1.0
        self.palm={}
        bpy.context.view_layer.update()

    def rotate(self,name,world):
        # Convert desired rotation relative to bind pose into the bone's
        # local basis. Never rotate the translation column around the origin.
        pb=self.rig.pose.bones[name]
        ancestor=pb.parent
        while ancestor and ancestor.name not in self.rot:
            ancestor=ancestor.parent
        parent=self.rot[ancestor.name] if ancestor else Q()
        rest=pb.bone.matrix_local.to_quaternion()
        local=rest.inverted()@parent.inverted()@world@rest
        if name in self.prev and local.dot(self.prev[name])<0:
            local.negate()
        pb.rotation_quaternion=local.normalized()
        self.prev[name]=local.copy()
        self.rot[name]=world
        if self.atlas:
            for i in (1,2):
                ease=name[:-2]+f'_ease{i}'+name[-2:]
                if ease in self.rest:
                    self.rotate(ease,parent.slerp(world,i/3))

    def pose(self,kind,u,bar=None,frame=None):
        atlas=self.atlas
        self.rot={}
        self.palm={}
        get=self.rest
        depth=(1-cos(2*pi*u))*.5
        plank=kind=='forearm_plank'
        # Hip hinge under the bar, or a constant prone hold with small thoracic breathing.
        if plank:
            trunk=rx(self.plankAngle)
            hip=V((0,-.13 if not atlas else -.10,self.offset))
        else:
            trunk=rx(4+28*depth)
            hip=V((0,.004+.228*depth, self.floor+self.ankle+self.hip.z-get['foot_l'].z-(.016 if atlas else .001)-(.420 if not atlas else .367)*depth))
        origin=get[self.root]
        pb=self.rig.pose.bones[self.root]
        self.rotate(self.root,trunk)
        pb.location=pb.bone.matrix_local.to_quaternion().inverted()@(hip+trunk@(origin-self.hip)-origin)
        if plank:
            self.rotate('spine_02',rx(self.plankAngle+.34*depth))
        self.rotate('neck_01',rx(self.plankAngle-1 if plank else 1+9*depth))
        shoulder=hip+trunk@(self.shoulder-self.hip)
        shelf=shoulder+trunk@V((0,.095 if not atlas else .086,.032))
        if bar:
            bar.location=shelf
            if frame: bar.keyframe_insert(data_path='location',frame=frame)
        for sign,s in [(1,'_l'),(-1,'_r')]:
            thigh='thigh'+s
            calf=self.calf+s
            foot='foot'+s
            top=hip+trunk@(get[thigh]-self.hip)
            leg1=get[calf]-get[thigh]
            leg2=get[foot]-get[calf]
            if plank:
                legDir=V((sign*.012,.99,-.108))
                q1=leg1.rotation_difference(legDir)
                q2=leg2.rotation_difference(legDir)
                qf=rx(66 if not atlas else 65)
            else:
                ankle=V((sign*self.heel,0,self.floor+self.ankle))
                knee=elbow(top,ankle,leg1.length,leg2.length,V((sign*.18,-1,0)))
                q1=leg1.rotation_difference(knee-top)
                q2=leg2.rotation_difference(ankle-knee)
                qf=Q((0,0,1),sign*radians(9 if not atlas else 0))
            self.rotate(thigh,q1)
            self.rotate(calf,q2)
            self.rotate(foot,qf)
            if plank:
                self.rotate(('toes' if atlas else 'ball')+s,rx(11 if atlas else 24))
            a,b,h=self.arm+s,self.fore+s,'hand'+s
            shoulder_side=shoulder+trunk@(get[a]-self.shoulder)
            l1=get[b]-get[a]
            l2=get[h]-get[b]
            if plank:
                down=V((.035*sign,.005,-1)).normalized()
                forward=V((-.15*sign,-1,-.044 if atlas else .005)).normalized()
                joint=shoulder_side+down*l1.length
                wrist=joint+forward*l2.length
            else:
                wrist=shelf+V((sign*(.39 if not atlas else .34),.062 if atlas else .081,-.054 if atlas else -.051))
                joint=elbow(shoulder_side,wrist,l1.length,l2.length,V((sign*1.1,.84,-1)))
                mid=get["middle_01"+s]-get[h]
                original=wrist-shelf
                base=align(mid,get["index_01"+s]-get["pinky_01"+s],V((0,-.048,.08)),V((-sign,0,0)))
                for _ in range(6):
                    aim=(wrist-joint).normalized().lerp(V((0,-.048,.08)).normalized(),.30).normalized()
                    aim.x=0;aim.normalize()
                    turn=align(mid,get["index_01"+s]-get["pinky_01"+s],aim,V((-sign,0,0)))@base.inverted()
                    wrist=shelf+V((original.x,0,0))+turn@V((0,original.y,original.z))
                    joint=elbow(shoulder_side,wrist,l1.length,l2.length,V((sign*1.1,.84,-1)))
            upper=joint-shoulder_side
            lower=wrist-joint
            r1=align(l1,l2,upper,lower)
            r2=align(l2,l1,lower,upper)
            self.rotate(a,r1)
            self.rotate(b,r2)
            middle=get['middle_01'+s]-get[h]
            lateral=get['index_01'+s]-get[('little' if atlas else 'pinky')+'_01'+s]
            if plank:
                hand=align(middle,lateral,V((-.10*sign,-1,-.065)),V((-sign,0,0)))
            else:
                hand=align(middle,lateral,aim,V((-sign,0,0)))
                self.palm[s]=wrist+hand@middle
            self.rotate(h,hand)
            if plank:
                for digit in ['thumb','index','middle','ring','little' if atlas else 'pinky']:
                    for i in (1,2,3):
                        name=f'{digit}_0{i}'+s
                        if i<3:
                            segment=get[f'{digit}_0{i+1}'+s]-get[name]
                        else:
                            segment=get[name]-get[f'{digit}_02'+s]
                        d=hand@segment
                        direction=V((-.62*sign,-1,-.04)) if digit=='thumb' else V((d.x,d.y,-.002 if i==1 else 0))
                        self.rotate(name,d.rotation_difference(direction)@hand)
            else:
                for i in (1,2,3):
                    self.rotate(f"thumb_0{i}"+s,rx(50 if atlas else 39)@hand)
                for finger in ['index','middle','ring','little' if atlas else 'pinky']:
                    for i,angle in enumerate([31,69,109] if finger in ("little","pinky") else [48,97,148],1):
                        self.rotate(finger+'_0'+str(i)+s,rx(angle if atlas else angle-15)@hand)
        if frame:
            pb.keyframe_insert(data_path='location',frame=frame)
            for name in self.rot:
                self.rig.pose.bones[name].keyframe_insert(data_path='rotation_quaternion',frame=frame)
        bpy.context.view_layer.update()
        return shelf

    def animate(self,kind,bar):
        scene=bpy.context.scene
        scene.render.fps=24
        scene.render.fps_base=1
        scene.frame_start=1
        span=96 if kind=='forearm_plank' else 76
        scene.frame_end=span+1
        for i in range(0,span+1,2):
            self.pose(kind,i/span,bar,i+1)
        self.rig.animation_data.action.name=kind
        scene.frame_set(1)
