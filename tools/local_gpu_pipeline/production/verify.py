"""Independently evaluate each baked glTF pose using its own skin and equipment transforms."""
import json,os,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from validate_assets import parse_glb,_read_accessor,validate_glb,sha256_file
D=Path(os.getenv('BEAST_OUTPUT_DIR','workstation_artifacts'))/'candidate'

def require(test,msg):
    if not test:raise ValueError(msg)

def transform(trs):
    x,y,z,w=trs.get('rotation',[0,0,0,1])
    a=np.eye(4)
    a[:3,:3]=np.array([[1-2*y*y-2*z*z,2*x*y-2*w*z,2*x*z+2*w*y],
                       [2*x*y+2*z*w,1-2*x*x-2*z*z,2*y*z-2*w*x],
                       [2*x*z-2*w*y,2*y*z+2*w*x,1-2*x*x-2*y*y]])*trs.get('scale',[1,1,1])
    a[:3,3]=trs.get('translation',[0,0,0])
    return a

def audit(path):
    glb,buf,_=parse_glb(path)
    def read(i):
        a=np.asarray(_read_accessor(glb,buf,i))
        require(np.isfinite(a).all(),'nonfinite accessor')
        return a
    nodes=glb['nodes']
    skin=glb['skins'][0]
    joints=skin['joints']
    ibm=read(skin['inverseBindMatrices']).reshape((-1,4,4)).transpose((0,2,1))
    require(len(joints)==len(ibm) and max(joints)<len(nodes),'joint reference')
    require(len(glb['animations'])==1,'actions must be merged')
    clip=glb['animations'][0]
    require(clip['name']==path.stem.removesuffix('_atlas'),'clip name')
    plank='plank' in path.name
    atlas='atlas' in path.name
    motion='ISOMETRIC_STATIC_HOLD' if plank else 'REPETITION'
    report=validate_glb(path,motion_type=motion)
    frames=97 if plank else 77
    tracks=[]
    for c in clip['channels']:
        s=clip['samplers'][c['sampler']]
        times=read(s['input']).ravel()
        vals=read(s['output'])
        require(len(vals)==len(times) and np.allclose(times,np.linspace(0,(frames-1)/24,len(vals))),'time base')
        if len(vals)==2:
            require(np.allclose(vals[0],vals[-1],atol=1e-5),'non-constant dual key')
            vals=np.repeat(vals[:1],frames,axis=0)
        require(len(vals)==frames,'sampling')
        tracks.append((c['target']['node'],c['target']['path'],vals))
    up={j:i for i,n in enumerate(nodes) for j in n.get('children',[])}
    meshes=[]
    layers=[]
    normal_error=0
    weight_error=0
    for ni,n in enumerate(nodes):
        require('matrix' not in n,'expected baked TRS nodes')
        if 'mesh' not in n:continue
        if 'layer' in n.get('extras',{}):layers.append(n['extras']['layer'])
        for p in glb['meshes'][n['mesh']]['primitives']:
            attr=p['attributes']
            pos=read(attr['POSITION'])
            require(p.get('mode',4)==4 and read(p['indices']).max()<len(pos),'invalid indices')
            require(p['material']<len(glb['materials']),'invalid material')
            normal_error=max(normal_error,np.abs(np.linalg.norm(read(attr['NORMAL']),axis=1)-1).max())
            w=j=None
            if 'skin' in n:
                j=read(attr['JOINTS_0'])
                w=read(attr['WEIGHTS_0'])
                require(n['skin']==0 and j.max()<len(joints) and w.min()>=0,'joint weights')
                weight_error=max(weight_error,np.abs(w.sum(1)-1).max())
                require(len(read(attr['TEXCOORD_0']))==len(pos),'missing UVs')
            meshes.append((ni,np.column_stack((pos,np.ones(len(pos)))),j,w))
    require(weight_error<.001 and normal_error<.002,'weight or normal error')
    require(set(layers)==({'Connective','Muscle','Skeletal','Focus'} if atlas else {'natural_surface'}),'layer IDs')
    lower=[];upper=[];toe=[];arm=[];grip=[];penetration=[];bars=[];steps=[]
    for f in range(frames):
        for i,prop,vals in tracks:nodes[i][prop]=vals[f]
        table={}
        def world(i):
            if i not in table:
                a=transform(nodes[i])
                table[i]=world(up[i])@a if i in up else a
            return table[i]
        deform=np.array([world(i) for i in joints])@ibm
        body=[]
        bar=[]
        static=[]
        for i,pos,j,w in meshes:
            if w is None:
                verts=(pos@world(i).T)[:,:3]
                (bar if 'Olympic bar' in nodes[i]['name'] else static).append(verts)
            else:
                verts=np.zeros((len(pos),3))
                for col in range(4):
                    verts+=np.einsum('nij,nj->ni',deform[j[:,col],:3,:],pos)*w[:,col,None]
                body.append(verts)
        xyz=np.vstack(body)
        if f==0:start=xyz.copy()
        else:steps.append(np.linalg.norm(xyz-last,axis=1).max())
        last=xyz
        lower.append(xyz.min(0));upper.append(xyz.max(0))
        require(min(x[:,1].min() for x in static)>-.001,'platform below floor')
        for sign in (-1,1):
            side=xyz[xyz[:,0]*sign>0]
            foot=side[side[:,2]<-.42] if plank else side
            toe.append(foot[:,1].min()-.018)
            if plank:
                forearm=side[(side[:,2]>.47)&(side[:,2]<.81)]
                arm.append(forearm[:,1].min()-.018)
            else:
                require(bar,'missing bar')
                axis=np.vstack(bar)
                center=(axis.max(0)+axis.min(0))*.5
                bars.append(center)
                hand=side[(abs(side[:,0])>.304)&(abs(side[:,0])<.475)]
                dist=np.linalg.norm(hand[:,1:]-center[1:],axis=1)
                grip.append(abs(dist-.014).min())
                penetration.append(max(0,.014-dist.min()))
    drift=np.linalg.norm(start-last,axis=1).max()
    if not plank:require(max(grip)<.002 and max(penetration)<.001,'hand to bar distance')
    require(drift<.001 and max(steps)<.12,'loop or continuity')
    require(max(abs(np.array(toe)))<.01 and (not plank or max(abs(np.array(arm)))<.012),'support contact')
    def bounds(x):
        return [round(1000*float(v),3) for v in (min(x),max(x))] if x else None
    return dict(file=path.name,sha256=sha256_file(path),bytes=path.stat().st_size,bakedFrames=frames,
        clip=clip['name'],duration=(frames-1)/24,rigJoints=len(joints),layers=layers,
        triangles=report['triangleCount'],primitives=len(meshes),materials=report['materialCount'],
        maxNormalLengthError=float(normal_error),maxWeightSumError=float(weight_error),
        minimumMetres=np.min(lower,0).round(5).tolist(),maximumMetres=np.max(upper,0).round(5).tolist(),
        footGapMm=bounds(toe),forearmGapMm=bounds(arm),closestHandVertexToBarSurfaceMm=bounds(grip),
        maxVertexIntrusionIntoGripMm=bounds(penetration),barCenterHeightMm=bounds([b[1] for b in bars]),
        loopDisplacementMm=round(float(drift)*1000,5),maxVertexMovementPerFrameMm=bounds(steps),
        rawMeshValidatorErrors=report['errors'],rawMeshValidatorWarnings=report['warnings'],
        animatedWorldChecksPassed=True)

if __name__=='__main__':
    results=[]
    for path in sorted(D.glob('exchange_bundle/G4-review01/glb/*.glb'))+sorted(D.glob('study/*.glb')):
        result=audit(path)
        results.append(result)
        print(json.dumps(result),flush=True)
    require(len(results)==4,'missing exercise files')
    (D/'animated-audit.json').write_text(json.dumps(results,indent=2))
