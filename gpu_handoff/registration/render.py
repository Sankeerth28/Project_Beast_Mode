"""Low-sample Cycles proof. Project native joint positions using the same camera."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from fit import *
sys.path.insert(0,str(Path('tools/local_gpu_pipeline/production').resolve()))
(R/'work').mkdir(exist_ok=True)
os.environ['BEAST_OUTPUT_DIR']=str(R/'work')
from scenes import studio,camera,still
from bpy_extras.object_utils import world_to_camera_view
out={}
for kind in kinds:
    plank='plank' in kind
    for stage in ('natural','before','after'):
        if stage=='after':
            bpy.ops.wm.open_mainfile(filepath=str(R/'trials'/(kind+'.blend')),load_ui=False,use_scripts=False)
            sc=bpy.context.scene;r=sc.objects['Atlas76']
        else:sc,r=load(kind,stage=='before')
        cam=studio(sc)
        camera(cam,85 if plank else 63,7,2.48 if plank else 2.95,(0,-.12,.26) if plank else (0,0,.72))
        for f in [1,1+(sc.frame_end-1)//2]:
            sc.frame_set(f)
            label=f'{kind}_{stage}_{f}'
            still(sc,R/'renders'/(label+'.png'),1080,880,12)
            out[label]={}
            for n in keys+['thigh_l','thigh_r']:
                loc=r.matrix_world@r.pose.bones['Root' if stage=='natural' and n=='root' else n].head
                p=world_to_camera_view(sc,cam,loc)
                out[label][n]=dict(world=list(loc),pixel=[1080*p.x,880*(1-p.y)])
(R/'reports/projection.json').write_text(json.dumps(out,indent=2))
