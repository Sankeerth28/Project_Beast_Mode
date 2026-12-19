from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).parent))
from drive03 import *
P=Path('../handoff').resolve()
from rescue_motion import rx,Motion
def append(src,filter):
    with bpy.data.libraries.load(str(src)) as (data,dst):dst.objects=[n for n in data.objects if filter(n)]
    for o in dst.objects:bpy.context.scene.collection.objects.link(o)
    bpy.ops.outliner.orphans_purge(do_recursive=True)
    return dst.objects
def load(name='Cedar'):
    bpy.ops.wm.open_mainfile(filepath=str(P/'masters'/(name+'.blend')))
    sc=bpy.context.scene
    r=next(o for o in sc.objects if o.type=='ARMATURE')
    m=Motion(r)
    sc.render.fps=24;sc.frame_start=1;sc.frame_end=73
    return sc,m
def fit03(m,kind):
    shoe=bpy.data.objects['shoes05'];skin=bpy.data.objects['Skin']
    if 'plank' in kind:
        m.offset=.3
        for _ in range(8):
            m.pose(kind,.25)
            p=positions(skin);gap=p[(p[:,1]<-.46)&(p[:,1]>-.81),2].min()
            z=positions(shoe)[:,2].min()
            m.offset+=float(.019-z)
            m.plankAngle+=float((gap-z)*104)
    else:
        m.pose(kind,.25);m.ankle+=float(.019-positions(shoe)[:,2].min())
    print('FIT',m.ankle,m.offset,m.plankAngle,flush=True)
def diag(kind,sc,rig,bar):
    sample=[]
    for i in range(2*(sc.frame_end-1)+1):
        sc.frame_set(i//2+1,subframe=(i%2)/2)
        pt={b.name:np.array(b.head) for b in rig.pose.bones}
        a=positions(sc.objects['shoes05']);b=positions(sc.objects['Skin'])
        d=dict(seconds=i/48,shoeMinMm=round(1000*(a[:,2].min()-.018),3))
        def angle(a,b):return round(float(np.degrees(np.arccos(np.clip(np.dot(a,b)/np.linalg.norm(a)/np.linalg.norm(b),-1,1)))),3)
        hip=pt['thigh_l'];ankle=pt['foot_l'];shoulder=pt['upperarm_l']
        d['kneeFlexion']=angle(hip-pt['calf_l'],pt['calf_l']-ankle)
        if bar:
            d['bar']=list(bar.location)
            d['handRadialErrorMm']=[round(1000*float(abs(np.linalg.norm(b[b[:,0]*s>.32,1:]-np.array(bar.location)[1:],axis=1)-.014).min()),3) for s in (-1,1)]
            d['wristBend']=angle(pt['hand_l']-pt['lowerarm_l'],pt['middle_01_l']-pt['hand_l'])
        else:
            d['trunkLegDeviationDeg']=angle((pt['upperarm_l']+pt['upperarm_r'])/2-(hip+pt['thigh_r'])/2,(hip+pt['thigh_r']-ankle-pt['foot_r'])/2)
            d['elbowOffsetMm']=round(1000*float(shoulder[1]-pt['lowerarm_l'][1]),3)
            d['armMinMm']=round(1000*(b[(b[:,1]<-.48)&(b[:,1]>-.81),2].min()-.018),3)
        sample.append(d)
    (P/'reports'/(kind+'.json')).write_text(json.dumps(sample))
if __name__=='__main__':
    for kind in POC_EXERCISES:
        if os.getenv("PILOT") and kind!=os.environ["PILOT"]:continue
        pl='plank' in kind
        sc,m=load()
        fit03(m,kind);bar=equipment(pl)
        m.animate(kind,bar)
        diag(kind,sc,m.rig,bar)
        save(P/'masters'/(kind+'.blend'))
