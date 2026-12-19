"""Rebase negative local origins without moving world geometry."""
from verify import *
from verify import _read_accessor
from export_mobile_assets import optimize_glb_for_mobile,_pad4
import struct,io
from PIL import Image
from concurrent.futures import ThreadPoolExecutor
root=Path('../handoff')
def rebase(src,folder='exchange',limit=1024):
    d,buf,_=parse_glb(src)
    buf=bytearray(buf)
    shifted={}
    def array(idx,k):
        a=d['accessors'][idx];v=d['bufferViews'][a['bufferView']]
        assert a['componentType']==5126 and 'sparse' not in a
        return np.ndarray((a['count'],k),'<f4',buf,v.get('byteOffset',0)+a.get('byteOffset',0),strides=(v.get('byteStride',4*k),4))
    def shift(idx,h):
        if idx in shifted:
            assert shifted[idx]==h
            return
        shifted[idx]=h
        a=array(idx,3);a[:,1]+=h
        d['accessors'][idx].update(min=a.min(0).tolist(),max=a.max(0).tolist())
    for skin in d.get('skins',[]):
        if 'atlas' in src.stem:
            a=array(skin['inverseBindMatrices'],16).reshape(-1,4,4)
            a[:,3,:]-=a[:,1,:]*.08
    for n in list(d['nodes']):
        if 'mesh' not in n:continue
        inds=[p['attributes']['POSITION'] for p in d['meshes'][n['mesh']]['primitives']]
        if 'skin' in n:
            if 'atlas' in src.stem:
                for i in inds:shift(i,.08)
        elif n['name'] in ('Backrest pivot','Live cable','Return cable','Overhead'):
            h=.5 if 'pivot' not in n['name'] else .038
            for i in inds:shift(i,h)
            n.setdefault('children',[]).append(len(d['nodes']))
            d['nodes'].append(dict(name=n['name'],mesh=n.pop('mesh'),translation=[0,-h,0]))
            n['name']+=' mount'
    head=_pad4(json.dumps(d,separators=(',',':')).encode(),b' ')
    buf=_pad4(buf)
    dst=root/'work'/(folder+'-'+src.name)
    dst.write_bytes(struct.pack('<III',0x46546c67,2,28+len(head)+len(buf))+struct.pack('<I4s',len(head),b'JSON')+head+struct.pack('<I4s',len(buf),b'BIN\0')+buf)
    optimize_glb_for_mobile(dst,root/folder/src.name,limit)
def test(src):
    r=validate_glb(src)
    r.update(file=src.name,sha256=sha256_file(src))
    if src.stem in ['Cedar','Iris','Onyx']:
        r['staticException']=r['errors']==['GLB has 0 animations.']
    d,b,_=parse_glb(src)
    def read(i):return np.asarray(_read_accessor(d,b,i))
    for i,a in enumerate(d['accessors']):
        v=read(i)
        assert np.isfinite(v).all()
        for field,op in [('min',np.min),('max',np.max)]:
            if field in a:assert np.allclose(op(v,axis=0),a[field],atol=1e-5)
    for im in d.get('images',[]):
        view=d['bufferViews'][im['bufferView']];off=view.get('byteOffset',0)
        with Image.open(io.BytesIO(b[off:off+view['byteLength']])) as img:img.verify()
    for n in d['nodes']:
        if 'mesh' not in n:continue
        for p in d['meshes'][n['mesh']]['primitives']:
            a=p['attributes'];assert read(p['indices']).max()<len(read(a['POSITION']))
            assert p['material']<len(d['materials'])
            if 'skin' in n:
                sk=d['skins'][n['skin']]
                assert max(sk['joints'])<len(d['nodes']) and read(a['JOINTS_0']).max()<len(sk['joints'])
                assert np.allclose(read(a['WEIGHTS_0']).sum(1),1,atol=.001)
    for a in d.get('animations',[]):
        assert a['name']==src.stem.removesuffix('_atlas')
        drift=[]
        for c in a['channels']:
            assert c['target']['node']<len(d['nodes'])
            s=a['samplers'][c['sampler']]
            v=read(s['output']);t=read(s['input']).flatten()
            assert len(v)==len(t) and np.all(np.diff(t)>0)
            err=np.linalg.norm(v[0]-v[-1])
            if c['target']['path']=='rotation':err=min(err,np.linalg.norm(v[0]+v[-1]))
            drift.append(float(err))
        r.update(clip=a['name'],maxEndpointDelta=max(drift))
    if src.stem.removesuffix('_atlas') in ['forearm_plank','barbell_back_squat']:
        try:r['sampled']=audit(src)
        except Exception as e:r['sampleFailure']=str(e)
    print(src.name,r['errors'],r.get('sampleFailure'),flush=True)
    return r
if __name__=="__main__":
    with ThreadPoolExecutor(5) as pool:
        list(pool.map(rebase,[p for p in (root/"work/raw").glob("*.glb") if not os.getenv("ONLY") or p.stem in os.environ["ONLY"].split(",")]))
        results=list(pool.map(test,sorted((root/'exchange').glob('*.glb'))))
    assert len(results)==16
    (root/'reports/validation.json').write_text(json.dumps(results,indent=2))
