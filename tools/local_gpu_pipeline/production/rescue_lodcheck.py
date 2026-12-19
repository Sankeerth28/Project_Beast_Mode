from rescue_validate import *
def process(f):
    out=root/'lod'/f.name
    rebase(f,"lod",512)
    return test(out)
with ThreadPoolExecutor(4) as pool:
    results=list(pool.map(process,sorted((root/'work/lod').glob('*.glb'))))
assert len(results)==8
(root/'reports/lod.json').write_text(json.dumps(results,indent=2))
