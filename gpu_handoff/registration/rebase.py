"""Rebase the atlas parent and compensate every descendant in armature space."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
from fit import *
def hip(r):
    return (r.data.bones['thigh_l'].head_local+r.data.bones['thigh_r'].head_local)/2
def trial(kind):
    sc,nat=load(kind,False)
    nr=nat.data.bones['Root'].matrix_local.copy()
    pelvisOffset=nat.data.bones['pelvis'].head_local-hip(nat)
    rootOffset=nr.translation-hip(nat)
    basis=[]
    for f in range(2*sc.frame_end-1):
        sc.frame_set(1+f//2,subframe=.5*(f%2))
        basis.append((nat.matrix_world@nat.pose.bones['Root'].matrix@nr.inverted()).to_3x3())
    sc,r=load(kind,True)
    rest={b.name:b.matrix_local.copy() for b in r.data.bones}
    old=[]
    for f in range(2*sc.frame_end-1):
        sc.frame_set(1+f//2,subframe=.5*(f%2))
        old.append({p.name:p.matrix.copy() for p in r.pose.bones})
    for o in sc.objects:
        if o.type=='MESH' and 'root' in o.vertex_groups:
            i=o.vertex_groups['root'].index
            assert not any(g.weight>0 and g.group==i for v in o.data.vertices for g in v.groups)
    center=hip(r)
    deltas={'root':nr.translation-rest['root'].translation,'pelvis':center+pelvisOffset-rest['pelvis'].translation}
    fit=json.loads((R/'reports/fit.json').read_text())
    # One common tool socket per side, never substitute it for a biological landmark.
    r.animation_data_clear()
    bpy.context.view_layer.objects.active=r
    r.hide_set(False);r.select_set(True)
    bpy.ops.object.mode_set(mode='EDIT')
    for n,d in deltas.items():
        b=r.data.edit_bones[n]
        assert not b.use_connect
        b.translate(d)
    for n in ('hand_l','hand_r','foot_l','foot_r'):
        b=r.data.edit_bones[n]
        marker=r.data.edit_bones.new('ToolSocket_'+n)
        marker.parent=b;marker.use_deform=False
        marker.head=b.matrix@Vector(fit[n]);marker.tail=marker.head+Vector((0,0,.025))
    bpy.ops.object.mode_set(mode='OBJECT')
    new={n:r.data.bones[n].matrix_local.copy() for n in rest}
    prev={}
    for i,bones in enumerate(old):
        sc.frame_set(1+i//2,subframe=.5*(i%2))
        dst={}
        for p in r.pose.bones:
            n=p.name
            if n not in bones:continue
            goal=bones[n]@rest[n].inverted()@new[n]
            if n=='root':
                # Natural root rotation is part of the motion source. Translation comes from the atlas hips.
                rot=r.matrix_world.to_3x3().inverted()@basis[i]
                goal=rot.to_4x4()@new[n]
                goal.translation=(bones['thigh_l'].translation+bones['thigh_r'].translation)/2+rot@rootOffset
            kw=dict(parent_matrix=dst[p.parent.name],parent_matrix_local=new[p.parent.name]) if p.parent else {}
            p.matrix_basis=p.bone.convert_local_to_pose(goal,new[n],invert=True,**kw)
            dst[n]=goal
            if n in prev and prev[n].dot(p.rotation_quaternion)<0:p.rotation_quaternion.negate()
            prev[n]=p.rotation_quaternion.copy()
            for prop in ('location','rotation_quaternion'):p.keyframe_insert(data_path=prop,frame=i/2+1)
    action=r.animation_data.action;action.name=kind+'_canonical'
    for fc in action.fcurves:
        for k in fc.keyframe_points:k.interpolation='LINEAR'
    sc.frame_set(1)
    bpy.context.preferences.filepaths.save_version=0
    bpy.ops.wm.save_as_mainfile(filepath=str(R/'trials'/(kind+'.blend')),relative_remap=False,compress=True)
for kind in kinds:trial(kind)
