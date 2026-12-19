"""Persist review state separately from the original production queue."""
from pathlib import Path
import json,sys,subprocess,os
root=Path('../handoff')
source=Path('../review02/BEAST_MODE_3D_MASTER_LIBRARY/11_animation_library/jobs02')
jobs=root/'jobs'
jobs.mkdir(exist_ok=True)
pilot=json.loads((root/'reports/contact.json').read_text())
states={}
for p in sorted(source.glob('*.json')):
    j=json.loads(p.read_text())
    n=j['exerciseId'];assert n==p.stem
    dst=jobs/p.name
    if dst.exists():j=json.loads(dst.read_text())
    else:
        if n=='barbell_back_squat':j['spec']=['stand, descend, return','sole and bar contact','shared shaft','anatomical labels in reports']
        if n=='forearm_plank':j['spec']=['hold with breath motion','elbows and toes on mat','static mat','anatomical labels in reports']
        j.update(reference='No exercise-specific source verified. See science for historical audits.',deviceVerified=False,professionalReview=False,approved=False)
        if n in pilot:
            j.update(status='candidate',completed=['motion','render','export','structural','sampled playback'],clip=n,rig='Human53',animation='actions/'+n+'.blend',binding='actions/'+n+'.json',diagnostics='reports/contact.json',mobile='exchange/'+n+'.glb',lod='lod/'+n+'.glb',atlas=(root/'actions'/(n+'_atlas.blend')).exists())
        else:j.update(status='blocked',animation=None)
        dst.write_text(json.dumps(j,indent=2))
    states[n]=[j['motionType'],j['status']]
assert len(states)==123 and set(pilot)<=states.keys()
(root/'reports/families.json').write_text(json.dumps(states,indent=2))
if len(sys.argv)>1:
    n=sys.argv[1]
    if n not in states:raise SystemExit('Unknown ID')
    dst=jobs/(n+'.json');j=json.loads(dst.read_text())
    if len(sys.argv)==2:print(json.dumps(j,indent=2));sys.exit()
    if sys.argv[2:]!=['--resume'] or not j['approved'] or not j['steps']:raise SystemExit('Review ID, movement and steps before enabling a job')
    for s in j['steps']:
        out=Path(s['output'])
        if s['name'] in j['completed'] and out.is_file():continue
        subprocess.run(s['argv'],check=True)
        if not out.is_file() or not out.stat().st_size:raise RuntimeError(out)
        if s['name'] not in j['completed']:j['completed'].append(s['name'])
        temp=dst.with_suffix('.tmp');temp.write_text(json.dumps(j,indent=2));temp.replace(dst)
