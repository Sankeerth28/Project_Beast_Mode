from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from rescue_pilots import *
meta=json.loads(next(folder(2).glob('*/human-muscle-rig.json')).read_text())
catalog={s['cell']:s for s in meta['structures']}
byid={s['id']:s for s in meta['structures']}
for p in meta['patches']:catalog[p['cell']]=byid[p['covering']]
for kind in POC_EXERCISES:
    pl='plank' in kind
    for mode in ['focus','skeleton','cutaway']:
        bpy.ops.wm.open_mainfile(filepath=str(P/'masters'/(kind+'_atlas.blend')))
        sc=bpy.context.scene;labels={}
        for ob in sc.objects:
            if not ob.name.startswith('Layer'):continue
            label=ob['layer']
            if mode=='focus':
                for i,col in [(0,(.088,.135,.183)),(3,(.06,.085,.13)),(4,(.112,.169,.206)),(5,(.985,.473,.022))]:
                    ob.data.materials[i].node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value=(*col,1)
                for face in ob.data.polygons:
                    cell=int(ob.data.uv_layers.active.data[face.loop_start].uv.x*512)
                    r=catalog[cell]
                    labels[cell]=dict(layer=label,id=r['id'],side=r['side'],names=r['names'],group=r['group'],origin=r['origin'])
            elif label!='Skeletal':
                if mode=='skeleton':ob.hide_render=True
                else:
                    bm=bmesh.new();bm.from_mesh(ob.data);uv=bm.loops.layers.uv.active
                    bmesh.ops.delete(bm,geom=[f for f in bm.faces if catalog[int(f.loops[0][uv].uv.x*512)]['side']!='right'],context='FACES')
                    bm.to_mesh(ob.data);bm.free()
        if labels:(P/'reports'/(kind+'_labels.json')).write_text(json.dumps(labels,indent=2))
        cam=studio(sc);camera(cam,83 if pl else 40,12,2.38 if pl else 2.74,(0,-.12,.24) if pl else (0,0,.91))
        sc.frame_set((sc.frame_end+1)//2)
        still(sc,P/'renders'/(kind+'_'+mode+'.png'),900,720,24)
