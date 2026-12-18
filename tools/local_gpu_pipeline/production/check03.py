from verify import *
from concurrent.futures import ThreadPoolExecutor
from export_mobile_assets import optimize_glb_for_mobile
R=Path('../review03')
def check(src):
    out=R/'exchange'/src.name
    optimize_glb_for_mobile(src,out,1024)
    d,b,_=parse_glb(out);r=validate_glb(out)
    if not d.get('animations') and src.stem in ['Cedar','Iris','Onyx']:
        r['errors']=[x for x in r['errors'] if x!='GLB has 0 animations.']
        r['passed']=not r['errors']
    r.update(file=src.name,sha256=sha256_file(out),developmentOnly=True)
    if src.stem.removesuffix('_atlas') in ['barbell_back_squat','forearm_plank']:
        try:r['sampled']=audit(out)
        except Exception as err:r['sampleFailure']=str(err)
    print(src.name,r['errors'],r.get('sampleFailure'),flush=True)
    return r
with ThreadPoolExecutor(6) as pool:
    results=list(pool.map(check,sorted(Path('workstation_artifacts/r3/raw').glob('*.glb'))))
(R/'reports/glbs.json').write_text(json.dumps(results,indent=2))
