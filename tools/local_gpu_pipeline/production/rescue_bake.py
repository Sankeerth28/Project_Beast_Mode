import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from drive03 import *
root=Path('../handoff').resolve()/'materials';root.mkdir(exist_ok=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
studio(sc);sc.cycles.samples=4
for label in ['skin','weave']:
    bpy.ops.mesh.primitive_plane_add(size=.1,location=(0,0,1))
    obj=bpy.context.object;obj.name=label
    mat=material(label,(.12,.15,.17));obj.data.materials.append(mat)
    nodes=mat.node_tree.nodes;link=mat.node_tree.links.new
    def node(typ):return nodes.new('ShaderNode'+typ)
    bs=nodes['Principled BSDF']
    uv=node('TexCoord').outputs['UV']
    noise=node('TexNoise');link(uv,noise.inputs[0]);noise.inputs['Scale'].default_value=240;noise.inputs['Detail'].default_value=3
    height=noise.outputs[0]
    if label=='weave':
        weave=node('TexWave');weave.bands_direction='DIAGONAL';weave.inputs['Scale'].default_value=108;link(uv,weave.inputs[0])
        mix=node('Math');mix.operation='MULTIPLY';link(height,mix.inputs[0]);link(weave.outputs[0],mix.inputs[1]);height=mix.outputs[0]
    bump=node('Bump');bump.inputs['Distance'].default_value=.000075;link(height,bump.inputs['Height']);link(bump.outputs[0],bs.inputs['Normal'])
    ramp=node('MapRange');ramp.inputs['To Min'].default_value=.39 if label=='skin' else .62;ramp.inputs['To Max'].default_value=.78 if label=='skin' else .94
    link(height,ramp.inputs[0]);link(ramp.outputs[0],bs.inputs['Roughness'])
    for typ in ['NORMAL','ROUGHNESS']:
        name=label+'_'+typ
        img=bpy.data.images.new(name,width=4096,height=4096,alpha=False);img.colorspace_settings.name='Non-Color'
        tex=node('TexImage');tex.image=img;nodes.active=tex
        bpy.ops.object.bake(type=typ,margin=4)
        img.filepath_raw=str(root/(name+'.png'));img.file_format='PNG';img.save()
        print('BAKED',name,flush=True)
        nodes.remove(tex)
