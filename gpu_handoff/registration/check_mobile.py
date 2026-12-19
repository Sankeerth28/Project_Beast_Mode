import sys,json
from pathlib import Path
R=Path(__file__).resolve().parent
(R/"work").mkdir(exist_ok=True)
sys.path.insert(0,str(Path('tools/local_gpu_pipeline/production').resolve()))
import rescue_validate as check
check.root=R
(R/'exchange').mkdir(exist_ok=True)
reports=[]
for p in (R/'work/raw').glob('*_atlas.glb'):
    check.rebase(p)
    report=check.test(R/'exchange'/p.name)
    reports.append(report)
(R/'reports/mobile.json').write_text(json.dumps(reports,indent=2))
assert len(reports)==2 and all(x['passed'] and 'sampled' in x for x in reports)
