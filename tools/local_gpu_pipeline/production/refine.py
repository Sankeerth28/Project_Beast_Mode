import sys,gzip
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from scenes import *
from export import hardware,write
R=Path('../review02/BEAST_MODE_3D_MASTER_LIBRARY').resolve()
folder=lambda i:next(R.glob(f'{i:02}_*'))
out=folder(12)/'02'
base=folder(1)
profiles=['masculine','feminine','neutral']
def morph(body,k):
    targets=Path(os.getenv('MPFB_TARGETS',str(Path.home()/'.config/blender/4.5/extensions/blender_org/mpfb/data/targets')))
    for tag,w in [('chin/chin-width-decr',[-.22,.86,.39][k]),('head/head-round',[0,.39,.2][k]),('nose/nose-flaring-decr',[.1,.42,-.22][k]),('hip/hip-scale-horiz-incr',[0,.35,.13][k]),('torso/measure-shoulder-dist-decr',[.08,.29,.18][k])]:
        with gzip.open(targets/(tag+'.target.gz'),'rt') as f:
            for line in f:
                i,x,y,z=map(float,line.split())
                if i<len(body.data.vertices):body.data.vertices[int(i)].co+=V((x,-z,y))*(.105*w)
    for v in body.data.vertices:
        x,y,z=v.co
        if abs(x)<.22 and 1.15<z<1.5 and y<0:
            v.co.y-=[0,.034,.012][k]*np.exp(-((abs(x)-.08)/.066)**2-((z-1.34)/.078)**2)
    body.data.update()
def piece(body,name,group,thickness):
    ob=body.copy();ob.data=body.data.copy();ob.name=name
    bpy.context.scene.collection.objects.link(ob)
    bm=bmesh.new();bm.from_mesh(ob.data)
    keep={f for f in bm.faces if f.material_index in group}
    if not thickness:
        keep.update({f for a in keep for v in a.verts for f in v.link_faces})
        for f in keep:f.material_index=0
    bmesh.ops.delete(bm,geom=[f for f in bm.faces if f not in keep],context='FACES')
    if thickness:
        bm.normal_update()
        for v in bm.verts:
            x,y,z=v.co
            v.co+=v.normal*(thickness+.0017*sin(108*z+16*x+4*sin(30*y)))
        for _ in range(2):
            boundary=[v for v in bm.verts if v.is_boundary]
            coords=[sum((e.other_vert(v).co for e in v.link_edges if e.is_boundary),V())/2 for v in boundary]
            for v,c in zip(boundary,coords):v.co=v.co.lerp(c,.4)
    bm.to_mesh(ob.data);bm.free()
    if thickness:
        sm=ob.modifiers.new('Drape','SMOOTH');sm.iterations=3
        solid=ob.modifiers.new('Bound edges','SOLIDIFY');solid.thickness=.002;solid.offset=1;solid.material_offset_rim=2
    return ob
def surface(ob,k):
    skin=ob.data.materials[0];n=skin.node_tree.nodes['Principled BSDF']
    for port,val in [('Roughness',.72),('Specular IOR Level',.22),('Subsurface Weight',.055)]:
        s=n.inputs[port]
        for link in list(s.links):skin.node_tree.links.remove(link)
        s.default_value=val
    s=n.inputs['Base Color'];tex=s.links[0].from_socket
    mix=skin.node_tree.nodes.new('ShaderNodeMixRGB');mix.blend_type='MULTIPLY';mix.inputs[0].default_value=1
    mix.inputs[2].default_value=[(.93,.84,.78,1),(1.45,1.16,1.1,1),(.56,.46,.41,1)][k]
    skin.node_tree.links.new(tex,mix.inputs[1]);skin.node_tree.links.new(mix.outputs[0],s)
    for m in list(ob.data.materials)[1:]:
        tree=m.node_tree;bs=tree.nodes['Principled BSDF']
        bs.inputs['Roughness'].default_value=.82
        noise=tree.nodes.new('ShaderNodeTexNoise');noise.inputs['Scale'].default_value=380
        bump=tree.nodes.new('ShaderNodeBump');bump.inputs['Distance'].default_value=.0006
        tree.links.new(noise.outputs[0],bump.inputs['Height']);tree.links.new(bump.outputs[0],bs.inputs['Normal'])
    ob.data.materials[2].node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value=[(.012,.106,.126,1),(.049,.062,.085,1),(.085,.052,.023,1)][k]
def style(body,k):
    hair=body.copy();hair.data=body.data.copy();hair.name='Crown'
    bpy.context.scene.collection.objects.link(hair)
    bm=bmesh.new();bm.from_mesh(hair.data)
    def scalp(f):
        x,y,z=f.calc_center_median()
        return z>1.758-.69*(y+.117)+.018*abs(sin(22*x)) and z>1.575
    bmesh.ops.delete(bm,geom=[f for f in bm.faces if not scalp(f)],context='FACES')
    bm.normal_update()
    for v in bm.verts:
        x,y,z=v.co
        v.co+=v.normal*(.005+[.016,.022,.042][k]*max(0,1-abs(x)/.115)+.0016*sin(x*290+13*y))
    bm.to_mesh(hair.data);bm.free()
    hair.data.materials.clear()
    hair.data.materials.append(material('Hair',[(.018,.01,.006),(.064,.019,.009),(.024,.019,.026)][k],.79))
    hair.modifiers.new('Volume','SOLIDIFY').thickness=.004
    hair.modifiers.new('Smooth','SUBSURF').levels=1
    if k==1:
        bm=bmesh.new()
        bmesh.ops.create_uvsphere(bm,u_segments=40,v_segments=20,radius=.064)
        for v in bm.verts:
            v.co*=1+.034*sin(25*v.co.x/.064)
            v.co+=V((0,.074,1.756))
        mesh=bpy.data.meshes.new('Knot');bm.to_mesh(mesh);bm.free()
        bind(body,mesh,'Knot','head',hair.data.materials[0])
def bind(body,mesh,name,bone,mat):
    o=bpy.data.objects.new(name,mesh);bpy.context.scene.collection.objects.link(o)
    o.vertex_groups.new(name=bone).add(list(range(len(mesh.vertices))),1,'REPLACE')
    o.modifiers.new('Fit','ARMATURE').object=next(m.object for m in body.modifiers if m.type=='ARMATURE')
    mesh.materials.append(mat)
    for p in mesh.polygons:p.use_smooth=True
    return o
def footwear(body):
    rubber=material('Rubber',(.021,.031,.04),.81)
    upper=material('Knit',(.061,.108,.13),.76)
    edge=material('Piping',(.59,.83,.064))
    for sign,s in [(1,'_l'),(-1,'_r')]:
        rows=[(.064,.018,.115),(.046,.044,.136),(.0,.049,.143),(-.045,.049,.152),(-.092,.05,.127),(-.148,.061,.102),(-.195,.06,.089),(-.23,.046,.08),(-.248,.023,.07),(-.25,.004,.058)]
        verts=[];faces=[]
        for j,(y,w,h) in enumerate(rows):
            for i,(x,z) in enumerate([(-.93,.031),(.93,.031),(1,.046),(1,.05),(1,.06),(.81,h*.95),(0,h),(-.81,h*.95),(-1,.06),(-1,.05),(-1,.046)]):
                verts.append((sign*.203+x*w,y,z))
                if j:
                    a=j*11+i;b=j*11+(i+1)%11
                    faces.append((a-11,b-11,b,a))
        mesh=bpy.data.meshes.new('Trainer')
        mesh.from_pydata(verts,[],faces+[tuple(range(11)),tuple(reversed(range(len(verts)-11,len(verts))))])
        bm=bmesh.new();bm.from_mesh(mesh);bmesh.ops.recalc_face_normals(bm,faces=list(bm.faces));bm.to_mesh(mesh);bm.free()
        o=bind(body,mesh,'Runner'+s,'foot'+s,rubber)
        mesh.materials.append(upper);mesh.materials.append(edge)
        for p in mesh.polygons:
            p.material_index=2 if p.index%11 in (2,9) else 1 if 3<=p.index%11<=8 else 0
        for v in mesh.vertices:
            t=min(1,max(0,(-v.co.y-.106)/.078))
            if t:
                if not o.vertex_groups.get('ball'+s):o.vertex_groups.new(name='ball'+s)
                o.vertex_groups['foot'+s].add([v.index],1-t,'REPLACE')
                o.vertex_groups['ball'+s].add([v.index],t,'REPLACE')
        o.modifiers.new('Upper','SUBSURF').levels=1

def costume(ob,k):
    style(ob,k);footwear(ob)
    if len(ob.data.materials)==1:uniform(ob)
    surface(ob,k)
    for f in ob.data.polygons:
        x,y,z=f.center
        if z<.122:f.material_index=4
        elif z<.153:f.material_index=0
        elif z<.68 and k==1:f.material_index=1
        elif f.material_index in (2,3) and z>1.1 and k and abs(x)>.203:f.material_index=0
        elif k==1 and 1.098<z<1.21 and abs(x)<.21:f.material_index=0
        elif f.material_index in (3,4):f.material_index=1 if z<1.097 else 2
    piece(ob,['Training tee','Sports top','Tank'][k],{2},.012)
    piece(ob,'Leggings' if k==1 else 'Shorts',{1},.009)
    piece(ob,'Skin',{0},0)
    bpy.data.objects.remove(ob,do_unlink=True)
def save(path):
    bpy.context.preferences.filepaths.save_version=0
    bpy.context.scene.render.filepath='//renders/'
    for image in bpy.data.images:
        if image.packed_file:image.filepath_raw='//textures/'+image.name
    bpy.ops.wm.save_as_mainfile(filepath=str(path),compress=True,relative_remap=False)
def shot(sc,cam,path,a,t,s,c,w=640,h=640):
    camera(cam,a,t,s,c);still(sc,out/path,w,h,12)
def prep(k):
    bpy.ops.wm.open_mainfile(filepath=str(base/'human_base.blend'))
    ob=bpy.data.objects['AscensionHumanBody'];rig=bpy.data.objects['AscensionHumanRig']
    morph(ob,k);costume(ob,k)
    return rig
def support(sc):
    rig=bpy.data.objects['Human53']
    baseline={}
    for f in range(1,98,2):
        sc.frame_set(f)
        for s in ['_l','_r']:
            b=rig.pose.bones['thigh'+s]
            baseline[f,s]=b.rotation_quaternion.copy()
    for f in range(1,98,2):
        sc.frame_set(f)
        for s in ['_l','_r']:
            b=rig.pose.bones['thigh'+s]
            axis=(b.parent.matrix.to_3x3()@b.parent.bone.matrix_local.to_3x3().inverted()@b.bone.matrix_local.to_3x3()).inverted()@V((1,0,0))
            from mathutils import Quaternion
            b.rotation_quaternion=Quaternion(axis,.0397)@baseline[f,s]
            b.keyframe_insert(data_path='rotation_quaternion',frame=f)
    sc.frame_set(1)
    print('RUNNER',positions(bpy.data.objects['Runner_l'])[:,2].min(),flush=True)

if __name__=='__main__':
    for k,label in enumerate(profiles):
        bpy.ops.wm.open_mainfile(filepath=str(base/(label+'.blend')))
        sc=bpy.context.scene;cam=studio(sc)
        shot(sc,cam,label+'/before.png',0,4,2.04,(0,0,.9))
        rig=prep(k);rig.location.z+=.004
        sc=bpy.context.scene
        save(base/(label+'_02.blend'))
        write(base/(label+'_02.glb'),False)
        cam=studio(sc)
        for i in range(36):shot(sc,cam,label+f'/spin/{i:03}.png',i*10,4,2.04,(0,0,.9))
        shot(sc,cam,label+'/face.png',20,5,.368,(0,-.045,1.647))
        shot(sc,cam,label+'/kit.png',35,8,1.15,(0,0,1.085))
    for kind in POC_EXERCISES:
        plank='plank' in kind
        bpy.ops.wm.open_mainfile(filepath=str(folder(4)/(kind+'.blend')))
        sc=bpy.context.scene;sc.name=kind
        costume(bpy.data.objects['AscensionHumanBody'],0)
        if plank:support(sc)
        save(folder(4)/(kind+'_02.blend'))
        hardware();write(folder(5)/(kind+'_02.glb'))
        cam=studio(sc)
        for a in [0,90,180,42]:
            for i,f in enumerate(range(1,sc.frame_end,3)):
                sc.frame_set(f)
                shot(sc,cam,kind+f'/{a}/{i:03}.png',a,0 if a!=42 else 16,2.42 if plank else 2.84,(0,-.12,.22) if plank else (0,0,.9),768,576)
        sc.frame_set((sc.frame_end+1)//2)
        shot(sc,cam,kind+'/contact.png',132,17,.86,(0,.65,.16) if plank else (.335,.04,1.025))
