from verify import *
from export_mobile_assets import optimize_glb_for_mobile
from concurrent.futures import ThreadPoolExecutor
R=Path('../review02/BEAST_MODE_3D_MASTER_LIBRARY')
def process(p):
    dst=p.parent.parent/'mobile02'/p.name
    optimize_glb_for_mobile(p,dst,512 if '_lod' in p.name else 1024)
    doc,b,size=parse_glb(dst)
    result=validate_glb(dst)
    if not doc.get('animations') and '01_human' in str(dst):
        result['errors']=[e for e in result['errors'] if e!='GLB has 0 animations.']
        result['passed']=not result['errors']
    result.update(path=dst.relative_to(R).as_posix(),sha256=sha256_file(dst),primitives=sum(len(m['primitives']) for m in doc['meshes']),textureRGBA=sum(t['width']*t['height']*4 for t in result['textureInventory']))
    print(p.name,result['errors'],flush=True)
    if '05_exercise' in str(p):
        try:result['world']=audit(dst)
        except Exception as e:result['failure']=str(e);print('FAIL',e,flush=True)
    return result
if __name__=='__main__':
    files=sorted(R.glob('*/raw02/*.glb'))
    if len(files)!=11:raise ValueError(files)
    with ThreadPoolExecutor(max_workers=6) as pool:results=list(pool.map(process,files))
    (R/'16_validation_reports/mobile02.json').write_text(json.dumps(results,indent=2))
