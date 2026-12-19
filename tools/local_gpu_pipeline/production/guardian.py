import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from refine import *
for k,label in enumerate(['god','goddess','neutral']):
    bpy.ops.wm.open_mainfile(filepath=str(next((folder(6)/'original').glob('*.blend'))))
    sc=bpy.context.scene
    sc.frame_set(1)
    body=bpy.data.objects['warrior_body']
    rig=bpy.data.objects['WarriorRig']
    if k:
        before=[v.co.copy() for v in body.data.vertices]
        morph(body,k)
        for v,co in zip(body.data.vertices,before):
            if co.z<1.535:v.co=co
        style(body,k)
        bpy.data.objects['warrior_hair_cap'].hide_render=True
    for ob in list(sc.objects):
        if ob.type in ('CAMERA','LIGHT'):bpy.data.objects.remove(ob,do_unlink=True)
        elif ob.name.startswith('Helmet') and k:
            ob.hide_render=True;ob.hide_viewport=True
    for name,col in [('Mat_ObsidianSteel',[(.028,.034,.051),(.11,.044,.025),(.016,.081,.105)][k]),('Mat_AntiqueBronze',[(.56,.24,.06),(.79,.46,.13),(.48,.63,.69)][k])]:
        m=bpy.data.materials[name]
        n=next(n for n in m.node_tree.nodes if n.type=='BSDF_PRINCIPLED')
        s=n.inputs['Base Color']
        for link in list(s.links):m.node_tree.links.remove(link)
        s.default_value=(*col,1)
    rig.animation_data_create()
    rig.animation_data.action=bpy.data.actions['idle_breathing']
    sc.frame_start=1;sc.frame_end=int(rig.animation_data.action.frame_range[1]);sc.frame_set(1)
    save(folder(6)/(label+'_02.blend'))
    write(folder(7)/(label+'_02.glb'))
    cam=studio(sc)
    for i in range(24):
        sc.frame_set(1+int(i*(sc.frame_end-1)/24))
        shot(sc,cam,label+f'/guardian/{i:03}.png',15*i,7,2.37,(0,0,.98))
    shot(sc,cam,label+'/armour.png',25,6,.923,(0,0,1.47))
