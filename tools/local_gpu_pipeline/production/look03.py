from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from drive03 import *
from mathutils.kdtree import KDTree
import shutil
SRC=P/'sources'
def asset(leaf):
    source=W/'core'/leaf;dest=SRC/leaf
    if not dest.exists():shutil.copytree(source,dest)
    return dest
def texture(mat,path,alpha=False):
    t=mat.node_tree;bs=t.nodes.get('Principled BSDF')
    image=bpy.data.images.load(str(path),check_existing=True)
    image.pack()
    node=t.nodes.new('ShaderNodeTexImage');node.image=image
    t.links.new(node.outputs[0],bs.inputs['Base Color'])
    if alpha:t.links.new(node.outputs[1],bs.inputs['Alpha'])
    bs.inputs['Specular IOR Level'].default_value=.24
    return bs
def proxy(body,leaf):
    folder=asset(leaf)
    lines=next(folder.glob('*.mhclo')).read_text().split('verts 0')[-1].split('delete_verts')[0].splitlines()
    vertices=[]
    for l in lines:
        q=l.split()
        if len(q)==1 and q[0].isdigit():vertices.append(ref[int(q[0])]);continue
        if len(q)!=9 or not q[0].isdigit():continue
        a,b,c=map(int,q[:3]);u,v,w,x,y,z=map(float,q[3:])
        vertices.append(ref[a]*u+ref[b]*v+ref[c]*w+V((x,-z,y))*.105)
    uv=[];faces=[];ids=[]
    for l in next(folder.glob('*.obj')).read_text().splitlines():
        if l.startswith('vt '):uv.append(tuple(map(float,l.split()[1:3])))
        if l.startswith('f '):
            pairs=[tuple(int(j)-1 for j in i.split('/')[:2]) for i in l.split()[1:]]
            faces.append([i[0] for i in pairs]);ids.extend(i[1] for i in pairs)
    if max(max(f) for f in faces)>=len(vertices):raise ValueError((leaf,len(vertices)))
    mesh=bpy.data.meshes.new(folder.name)
    mesh.from_pydata(vertices,[],faces);mesh.update()
    layer=mesh.uv_layers.new()
    for loop,i in zip(layer.data,ids):loop.uv=uv[i]
    mat=material(folder.name,(.15,.079,.042),.63)
    png=next(l.split()[1] for l in next(folder.glob('*.mhmat')).read_text().splitlines() if l.startswith('diffuseTexture'))
    texture(mat,folder/png,not leaf.startswith('clothes'))
    o=bind(body,mesh,folder.name,'head',mat)
    if leaf.startswith('clothes'):
        o.vertex_groups.clear()
        for g in body.vertex_groups:o.vertex_groups.new(name=g.name)
        for i,point in enumerate(vertices):
            _,idx,_=tree.find(point)
            for g in body.data.vertices[idx].groups:o.vertex_groups[g.group].add([i],g.weight,'REPLACE')
    o.parent=next(m.object for m in body.modifiers if m.type=='ARMATURE')
    return o
def prepare(k):
    global ref,tree
    bpy.ops.wm.open_mainfile(filepath=str(base/'human_base.blend'))
    rig=bpy.data.objects['AscensionHumanRig'];body=bpy.data.objects['AscensionHumanBody']
    morph(body,k)
    path=Path(os.getenv('MPFB_TARGETS',str(Path.home()/'.config/blender/4.5/extensions/blender_org/mpfb/data/targets')))
    for name,weight in [('chin/chin-height-decr',[.12,.68,.35]),('chin/chin-bones-decr',[0,.8,.33]),('chin/chin-triangle',[0,.45,.1]),('eyes/l-eye-height1-incr',[.16,.48,.28]),('eyes/r-eye-height1-incr',[.16,.48,.28]),('head/head-square',[.33,0,.08]),('nose/nose-base-up',[0,.5,.14]),('mouth/mouth-lowerlip-width-incr',[.05,.25,.35]),('nose/nose-curve-convex',[.3,-.1,.03])]:
        for l in gzip.open(path/(name+'.target.gz'),'rt'):
            i,x,y,z=map(float,l.split())
            if i<len(body.data.vertices):body.data.vertices[int(i)].co+=V((x,-z,y))*(.105*weight[k])
    for v in body.data.vertices:
        if 1.55<v.co.z<1.7:
            v.co.x*=1-[.02,.13,.06][k]*sin(pi*(v.co.z-1.55)/.15)
    body.data.update()
    raw=path.parent/'3dobjs/base.obj'
    initial=[V((x,-z,y))*.105 for x,y,z in [map(float,l.split()[1:]) for l in raw.read_text().splitlines() if l.startswith('v ')]]
    ref=[v.co.copy() for v in body.data.vertices]
    tree=KDTree(len(ref));orig=KDTree(len(ref))
    for i,v in enumerate(ref):tree.insert(v,i);orig.insert(initial[i],i)
    tree.balance();orig.balance()
    for v in initial[len(ref):]:
        near=orig.find_n(v,8)
        weights=[1/(.001+d)**2 for _,_,d in near]
        ref.append(v+sum(((ref[i]-pos)*w for (pos,i,d),w in zip(near,weights)),V())/sum(weights))
    hair=proxy(body,'hair/'+['short02','ponytail01','afro01'][k])
    proxy(body,'eyebrows/'+['eyebrow001','eyebrow005','eyebrow007'][k])
    proxy(body,'eyelashes/eyelashes01')
    shoe=proxy(body,'clothes/shoes05')
    path=asset('skins/'+['young_asian_male','young_caucasian_female2','young_african_female'][k])
    mat=material('Skin',(.25,.12,.08),.61)
    bs=texture(mat,next(path.glob('*.png')))
    bs.inputs['Subsurface Weight'].default_value=.065
    body.data.materials[0]=mat
    return body,rig,shoe
def dress(body,k):
    uniform(body)
    for f in body.data.polygons:
        x,y,z=f.center
        if z<.129:f.material_index=4
        elif z<.154:f.material_index=0
        elif z<.68 and k==1:f.material_index=1
        elif f.material_index in (2,3) and z>1.1 and k and abs(x)>.208:f.material_index=0
        elif k==1 and 1.098<z<1.21 and abs(x)<.21:f.material_index=0
        elif f.material_index in (3,4):f.material_index=1 if z<1.097 else 2
    for name,idx in [(['Tee','Sports top','Singlet'][k],2),('Leggings' if k==1 else 'Shorts',1)]:
        o=piece(body,name,{idx},.012)
        bm=bmesh.new();bm.from_mesh(o.data)
        for _ in range(12):
            verts=[v for v in bm.verts if v.is_boundary]
            target=[sum((e.other_vert(v).co for e in v.link_edges if e.is_boundary),V())/2 for v in verts]
            for v,c in zip(verts,target):v.co=v.co.lerp(c,.48)
        bm.to_mesh(o.data);bm.free()
        sm=o.modifiers.new('Edge finish','SUBSURF');sm.levels=1;sm.render_levels=1
    skin=piece(body,'Skin',{0},0)
    skin['layer']='natural_surface'
    bpy.data.objects.remove(body,do_unlink=True)
    return skin
if __name__=='__main__':
    for k,name in enumerate(['Cedar','Iris','Onyx']):
        body,rig,shoe=prepare(k);dress(body,k)
        bpy.context.view_layer.update()
        rig.location.z-=float(positions(shoe)[:,2].min())
        sc=bpy.context.scene;sc.frame_set(1)
        save(P/'masters'/(name+'.blend'))
        cam=studio(sc);camera(cam,19,4,.42,(0,-.055,1.65))
        still(sc,P/'renders'/(name+'.png'),640,640,20)
        camera(cam,22,5,2.04,(0,0,.89))
        still(sc,P/'renders'/(name+'Full.png'),640,760,16)
