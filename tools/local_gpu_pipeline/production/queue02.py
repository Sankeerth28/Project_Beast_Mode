"""Persist specs by canonical ID. Resume a reviewed job only through its assigned stages."""
from pathlib import Path
import json,subprocess,sys
root=Path('../review02/BEAST_MODE_3D_MASTER_LIBRARY')
specs={
'conventional_deadlift':['floor, below knee, standing, floor','both soles fixed, hands on shaft, plates just touch floor','bar follows shins','gluteus_maximus biceps_femoris'],
'incline_db_press':['supported bottom, press, return','head, back, pelvis on 30 degree bench, feet fixed','two independent hand grips','pectoralis_major triceps_brachii'],
'lat_pulldown':['overhead, chest level, overhead','thighs restrained, hips seated, both hands fixed to handle','cable follows handle and stack','latissimus_dorsi biceps_brachii'],
'push_up':['high, low, high','palms and toes fixed, trunk straight','floor','pectoralis_major triceps_brachii'],
'bulgarian_split_squat':['split stance, descend, stand','rear foot bench, lead sole planted, check each side','rear support fixed','vastus_lateralis gluteus_maximus'],
'rowing_ergometer_intervals':['catch, drive, finish, recovery','feet strapped, hips on seat, hands on handle','rail slider and handle travel independently','vastus_medialis latissimus_dorsi']}
rows=json.loads((root/'05_exercise_mobile_assets/original_123/exercise_3d_manifest.json').read_text())['exercises']
state=root/'11_animation_library/jobs02'
state.mkdir(exist_ok=True)
for item in rows:
    i=item['exerciseId'];path=state/(i+'.json')
    if path.exists():continue
    job={k:item[k] for k in ('exerciseId','equipment','motionType','durationSec','defaultCameraPreset','assetPath','thumbnailDrawableName','primaryMuscle')}
    job.update(spec=specs.get(i),status='review' if i in ['barbell_back_squat','forearm_plank'] else 'blocked',steps=[],completed=[])
    path.write_text(json.dumps(job,indent=2))
if len(sys.argv)>1:
    p=state/(sys.argv[1]+'.json')
    if p.parent!=state:raise ValueError(p)
    j=json.loads(p.read_text())
    if j['status']!='approved' or not j['steps']:raise ValueError('Movement review required')
    for step in j['steps']:
        if step['name'] in j['completed']:continue
        subprocess.run(step['argv'],check=True)
        if not Path(step['output']).is_file():raise ValueError('Missing output')
        j['completed'].append(step['name'])
        tmp=p.with_suffix('.tmp');tmp.write_text(json.dumps(j,indent=2));tmp.replace(p)
