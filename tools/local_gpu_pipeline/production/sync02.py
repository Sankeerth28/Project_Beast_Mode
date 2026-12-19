import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from refine import *
reports={}
for kind in POC_EXERCISES:
    poses=[]
    for atlas in (False,True):
        bpy.ops.wm.open_mainfile(filepath=str(folder(4)/(kind+('_atlas' if atlas else '_02')+'.blend')))
        sc=bpy.context.scene;rig=next(o for o in sc.objects if o.type=='ARMATURE')
        names=['head','neck_01','thigh_l','shin_l' if atlas else 'calf_l','foot_l','upper_arm_l' if atlas else 'upperarm_l','forearm_l' if atlas else 'lowerarm_l','hand_l']
        samples=[]
        for f in range(1,sc.frame_end+1):
            sc.frame_set(f)
            samples.append([list(rig.matrix_world@rig.pose.bones[n].head) for n in names])
        poses.append(np.array(samples))
    diff=np.linalg.norm(poses[0]-poses[1],axis=2)*1000
    reports[kind]=dict(samples=len(diff),meanDistanceMm=dict(zip(names,diff.mean(0).round(2))),maxDistanceMm=dict(zip(names,diff.max(0).round(2))))
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=str(folder(5)/'mobile02/paired.glb'))
reports['pairedActions']=[a.name for a in bpy.data.actions]
(folder(16)/'phase02.json').write_text(json.dumps(reports,indent=2))
