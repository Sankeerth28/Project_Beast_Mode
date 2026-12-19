"""Only genuine OptiX renders. The anatomy studies retain upstream palette IDs."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from scenes import *

def layer(mode):
    obj=next(o for o in bpy.context.scene.objects if o.name.startswith('Atlas •'))
    if mode=='focus':
        for i,col in [(0,(.088,.135,.183)),(3,(.06,.085,.13)),(4,(.112,.169,.206)),(5,(.985,.473,.022))]:
            obj.data.materials[i].node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value=(*col,1)
    if mode in ['skeleton','cutaway']:
        # Remove entire side-specific tissues by source identity. Never bisect bones.
        meta=json.loads(ATLAS.with_suffix('.json').read_text())
        side={s['cell']:s['side'] for s in meta['structures']}
        byid={s['id']:s for s in meta['structures']}
        for p in meta['patches']:side[p['cell']]=byid[p['covering']]['side']
        bm=bmesh.new()
        bm.from_mesh(obj.data)
        uv=bm.loops.layers.uv.active
        discard=[f for f in bm.faces if f.material_index!=1 and
                 (mode=='skeleton' or side[int(f.loops[0][uv].uv.x*512)]!='right')]
        bmesh.ops.delete(bm,geom=discard,context='FACES')
        bm.to_mesh(obj.data)
        bm.free()
        obj.data.update()

def render(kind,mode):
    plank='plank' in kind
    path=D/(kind+('_atlas' if mode!='natural' else '')+'.blend')
    bpy.ops.wm.open_mainfile(filepath=str(path))
    if mode!='natural':layer(mode)
    sc=bpy.context.scene
    cam=studio(sc)
    root=D/'renders'/kind/mode
    sc.frame_set((1+sc.frame_end)//2)
    target=(0,-.12,.22) if plank else (0,0,.718)
    for angle,label in [(43,'three_quarter'),(90,'side'),(0,'front'),(180,'rear')]:
        camera(cam,angle,19 if plank else 9, (2.36 if angle in (90,43) else 1.46) if plank else (2.64 if angle!=90 else 2.12),target)
        still(sc,root/(label+'.png'),1152,864,32)
    if mode=='natural':
        camera(cam,63 if plank else 39,17 if plank else 10,2.42 if plank else 2.7,target)
        still(sc,D/'thumbnails'/('thumb_ex_'+kind+'.png'),240,150,32)
    for angle,label in [(64,'detail'),(143,'support')]:
        center=((0,-.535,.22) if plank else (0,.047,.534)) if label=='detail' else ((0,.613,.152) if plank else (0,.013,1.00))
        camera(cam,angle,16,1.00 if plank else 1.115,center)
        still(sc,root/(label+'.png'),1056,792,40)
    for i,f in enumerate(range(1,sc.frame_end,2)):
        sc.frame_set(f)
        camera(cam,(68 if plank else 39)+22*sin(2*pi*i*2/(sc.frame_end-1)),16 if plank else 9,2.47 if plank else 2.86,(0,-.12,.22) if plank else (0,0,.90))
        still(sc,root/'frames'/f'{i:03d}.png',768,576,12)

if __name__=='__main__':
    for mode in os.getenv('RENDER_LAYERS','natural muscle skeleton focus cutaway').split():
        for kind in os.getenv('RENDER_EXERCISES',' '.join(POC_EXERCISES)).split():
            render(kind,mode)
