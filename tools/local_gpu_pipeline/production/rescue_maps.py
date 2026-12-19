from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from rescue_pilots import *
for name in ('Cedar','Iris','Onyx'):
    sc,m=load(name)
    for o in sc.objects:
        if o.name not in ('Skin','Tee','Singlet','Sports top','Shorts','Leggings'):continue
        label='skin' if o.name=='Skin' else 'weave'
        assert o.data.uv_layers
        for idx in set(f.material_index for f in o.data.polygons):
            mat=o.data.materials[idx]
            t=mat.node_tree
            bs=t.nodes.get('Principled BSDF')
            if not bs or t.nodes.get('Rescue normal'):continue
            normal=t.nodes.new('ShaderNodeNormalMap');normal.name='Rescue normal'
            normal.inputs['Strength'].default_value=.18 if label=='skin' else .36
            t.links.new(normal.outputs[0],bs.inputs['Normal'])
            for kind,port in [('NORMAL',normal.inputs['Color']),('ROUGHNESS',bs.inputs['Roughness'])]:
                tex=t.nodes.new('ShaderNodeTexImage')
                img=bpy.data.images.load(str(Path('../review03/materials').resolve()/(label+'_'+kind+'.png')),check_existing=True)
                img.colorspace_settings.name='Non-Color'
                if not img.packed_file:img.pack()
                assert tuple(img.size)==(2048,2048)
                tex.image=img;t.links.new(tex.outputs[0],port)
            print('MAP',name,label,mat.name,flush=True)
    for img in bpy.data.images:
        for item in img.packed_files:item.filepath='//textures/'+img.name
    save(P/'mapped'/(name+'.blend'))
    cam=studio(sc);camera(cam,28,5,1.18,(0,0,1.31))
    still(sc,P/'renders'/(name+'.png'),800,800,12)
