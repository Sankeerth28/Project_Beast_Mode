"""Assemble an offline review checkpoint from an explicit list of production artifacts."""
from pathlib import Path
import argparse,ast,csv,hashlib,json,os,shutil,subprocess,sys,zipfile
from collections import Counter
from importlib.metadata import version
from PIL import Image

def check(test,msg):
    if not test:raise RuntimeError(str(msg))

def sha(path):
    with path.open('rb') as handle:return hashlib.file_digest(handle,'sha256').hexdigest()

def put(src,target):
    check(src.is_file() and not src.is_symlink(),src)
    target.parent.mkdir(exist_ok=True,parents=True)
    shutil.copyfile(src,target)

def data(path,value):
    path.write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')

def load(path):
    return json.loads(path.read_text(encoding='utf-8'))

def git(*args):
    return subprocess.check_output(['git',*args],text=True).strip()

def inventory():
    scripts=[]
    for prefix in ['scripts/ascension_3d_pipeline','scripts/ascension_character_3d_pipeline','tools/local_gpu_pipeline']:
        for p in sorted(Path(prefix).rglob('*.py')):
            tree=ast.parse(p.read_text(encoding='utf-8-sig'))
            scripts.append(dict(file=str(p),sha256=sha(p),functions=[n.name for n in ast.walk(tree)
                if isinstance(n,(ast.FunctionDef,ast.ClassDef))],imports=sorted({a.name for n in ast.walk(tree)
                if isinstance(n,ast.Import) for a in n.names})))
    return scripts

def archive(root,path):
    files=sorted(p for p in root.rglob('*') if p.is_file())
    checks=root/'SHA256SUMS'
    with checks.open('w',encoding='utf-8',newline='\n') as f:
        for p in files:
            relative=p.relative_to(root).as_posix()
            check(p.suffix.lower() in {'.glb','.blend','.jpg','.mp4','.json','.py','.md','.png','.sha256','.csv','.txt'} or p.name=='LICENSE',relative)
            check(not p.is_symlink(),p)
            f.write(f'{sha(p)}  {relative}\n')
    path.parent.mkdir(exist_ok=True,parents=True)
    with zipfile.ZipFile(path,'x',compression=zipfile.ZIP_DEFLATED,compresslevel=3) as z:
        for p in [*files,checks]:z.write(p,p.relative_to(root.parent).as_posix())
    with zipfile.ZipFile(path) as z:
        check(z.testzip() is None,'zip CRC')
        for line in z.read(root.name+'/SHA256SUMS').decode().splitlines():
            digest,rel=line.split('  ',1)
            check(hashlib.sha256(z.read(root.name+'/'+rel)).hexdigest()==digest,rel)
    path.with_suffix('.zip.sha256').write_text(f'{sha(path)}  {path.name}\n')
    print(path,len(files)+1,path.stat().st_size,sha(path))

def build(root,env):
    sync='2e08cbe8013a2019b0bf63bb9b53530b9f21a29b'
    subprocess.run(['git','merge-base','--is-ancestor',sync,'HEAD'],check=True)
    check(not git('diff','--name-only',sync,'--','app','assets_src'),'changed Android or production masters')
    root.mkdir(parents=True,exist_ok=False)
    names='human_foundations muscle_anatomy skeletal_anatomy exercise_master_assets exercise_mobile_assets rpg_character_master_assets rpg_character_mobile_assets equipment_library sanctuary_environments textures_and_materials animation_library rendered_previews production_scripts environment_manifests licenses_and_provenance validation_reports android_exchange_bundles documentation'.split()
    dirs={i:root/f'{i:02d}_{name}' for i,name in enumerate(names,1)}
    for d in dirs.values():d.mkdir()
    W=Path(os.getenv('BEAST_OUTPUT_DIR','workstation_artifacts'))
    D=W/'candidate'
    P=Path('tools/local_gpu_pipeline')
    A=W/'atlas'/'human-muscle-rig-1.0.0'
    check(sha(A.with_suffix('.0.zip'))=='323beb73244630bce297f3b8e423d7b04e3327d9fadb7b5c89b82d7627635161','upstream digest')
    for p in (D/'packed').glob('*.blend'):
        target=1
        if p.stem.startswith(('barbell','forearm')):target=4
        if p.stem in ('platform_and_bar','mat'):target=8
        if p.stem.endswith('_actions'):target=11
        if p.stem=='studio':target=9
        put(p,dirs[target]/p.name)
    for p in (D/'foundation_mobile').glob('*.glb'):put(p,dirs[1]/'mobile'/p.name)
    records=load(D/'atlas-structures.json')
    for index,bone in [(2,False),(3,True)]:
        data(dirs[index]/'structures.json',[r for r in records if (r['layer']=='bones')==bone])
    (dirs[3]/'README.md').write_text('The skeletal meshes share the atlas armature in folder 04. Hide all Layer objects except Skeletal to isolate them. The source rig and metadata are in folder 02. Keep the notice in folder 15.\n')
    for ext in ['glb','lite.glb','json','palette.png','build.json','NOTICE.md']:
        p=A/('human-muscle-rig.'+ext)
        check(sha(p)+'  '+p.name in (A/'human-muscle-rig.SHA256SUMS').read_text(),p)
        put(p,dirs[2]/A.name/p.name)
    for p in (D/'study').glob('*.glb'):put(p,dirs[4]/'offline_atlas'/p.name)
    for p in (D/'hero_glb').glob('*.glb'):put(p,dirs[4]/'natural_glb'/p.name)
    bundle=D/'exchange_bundle'/'G4-review01'
    for asset in load(bundle/'exchange_manifest.json')['assets']:
        check(asset['anatomicalLayers']==['natural_surface'],'study in exchange')
        for field in ['glbPath','thumbnailPath']:
            p=bundle/asset[field]
            put(p,dirs[5]/'review01'/p.name)
            put(p,dirs[17]/bundle.name/asset[field])
    for name in ['exchange_manifest.json','checksums.sha256']:put(bundle/name,dirs[17]/bundle.name/name)
    app=Path('app/src/main')
    models=app/'assets/models'
    draw=app/'res/drawable-nodpi'
    old=dirs[5]/'original_123'
    production=sorted(models.glob('*.glb'))
    portraits=sorted(draw.glob('img_*_rank_*.jpg'))+sorted(draw.glob('img_warrior_*.jpg'))
    check(len(production)==123 and len(list(draw.glob('thumb_ex_*.png')))==123 and len(portraits)==30,'legacy inventory')
    put(models/'exercise_3d_manifest.json',old/'exercise_3d_manifest.json')
    canonical=load(models/'exercise_3d_manifest.json')['exercises']
    thumbs={Path(r['assetPath']).name:r['thumbnailDrawableName'] for r in canonical}
    for p in production:
        put(p,old/'models'/p.name)
        thumb=draw/(thumbs[p.name]+'.png')
        put(thumb,old/'thumbnails'/thumb.name)
    # Preserve portrait hashes. Keep concept images outside the new archive.
    data(dirs[16]/'legacy-portraits.json',{p.name:sha(p) for p in portraits})
    for p in Path('assets_src/characters/stage_c3_2b_warrior').glob('*.blend'):
        put(p,dirs[9 if 'sanctuary' in p.name else 6]/'original'/p.name)
    for name in ['warrior_rank3_c3_2b_mobile.glb','ascension_sanctuary_c3_2b.glb']:
        put(models/'characters'/name,dirs[7]/'original'/name)
    for p in (W/'intermediate/textures').glob('warrior_*.png'):put(p,dirs[10]/p.name)
    for p in (D/'review').rglob('*'):
        if p.suffix in ('.jpg','.mp4','.json'):put(p,dirs[12]/p.relative_to(D/'review'))
    for p in (D/'renders').rglob('*.png'):
        if p.parent.name not in ('frames','full'):put(p,dirs[12]/'stills'/p.relative_to(D/'renders'))
    check(len(list(dirs[12].rglob('*.mp4')))==17 and len(list(dirs[12].rglob('*.png')))==70,'render count')
    for p in [*P.glob('*.py'),*P.glob('production/*.py'),P/'version_manifest.json',P/'production/README.md']:
        put(p,dirs[13]/p)
    report=load(env)
    report['blender'].pop('blender_exe',None)
    data(dirs[14]/'original-environment.json',report)
    data(dirs[14]/'production.json',dict(base=sync,commit=git('rev-parse','HEAD'),
        python=sys.version.split()[0],versions={n:version(n) for n in ['numpy','Pillow','torch','torchvision']},
        blender='4.5.17 LTS',blenderPython='3.11.15',ffmpeg=subprocess.check_output(['ffmpeg','-version'],text=True).splitlines()[0]))
    for p in [Path('LICENSE'),Path('docs/3D_ASSET_LICENSES.md'),Path('docs/HUMAN_ANATOMICAL_ASSET_LICENSES.md'),A/'human-muscle-rig.NOTICE.md']:
        put(p,dirs[15]/p.name)
    data(dirs[15]/'sources.json',dict(version='1.0.0',url='https://github.com/robin38n/human-muscle-rig/releases/tag/v1.0.0',
        releaseSHA256=sha(A.with_suffix('.0.zip')),attribution=load(A/'human-muscle-rig.json')['attribution'],
        entries=dict(Counter(r['origin'] for r in records)),sourceCommit=sync))
    for name in ['animated-audit','foundation-audit','validation','packed']:
        put(D/(name+'.json'),dirs[16]/(name+'.json'))
    check(load(D/'validation.json')['passed'],'exchange')
    data(dirs[16]/'script-inventory.json',inventory())
    data(dirs[16]/'rejected-g1.json',dict(errors=load(W/'logs/validate.log')['errors'],status='rejected',
        exercises={k:{'shots':v['shotsRendered'],'samples':v['samples'],'backend':v['cyclesBackend'],'device':v['cyclesDevices']}
        for k,v in load(W/'telemetry/render_previews_telemetry.json')['metrics']['renders'].items()},
        gripDriftMm=2011.122,geometry='Duplicated surface and proxy bones'))
    stats=[]
    for stage in ['render','natural','foundations','render_grip','master']:
        p=W/'logs'/(stage+'.csv')
        put(p,dirs[14]/p.name)
        stats+=list(csv.DictReader(p.open()))
        log=(W/'logs'/(stage+'.log')).read_text(errors='replace')
        check('RENDER_DEVICE OPTIX' in log and 'Blender quit' in log and 'Traceback' not in log,stage)
    peaks={k:max(float(s[k]) for s in stats) for k in ('gpu_pct','vram_MiB','gpu_C','gpu_W','cpu_pct','system_used_MiB')}
    peaks['minDiskFreeGiB']=min(int(s['disk_free_GiB']) for s in stats)
    data(dirs[14]/'system-peaks.json',peaks)
    states=[]
    for name in ['animated-audit','foundation-audit']:
        for v in load(D/(name+'.json')):
            study='atlas' in v['file']
            states.append(dict(file=v['file'],sourceAcquired=True,licenseVerified='CC BY 4.0 offline study' if study else 'project MIT and hm08 lineage',
                    geometryGenerated=True,rigValidated='skin, joint and weight checks',animationGenerated=name=='animated-audit',
                    gpuRendered='source scene' if name=='animated-audit' else 'source turntable',
                    visualReviewPassed=None,structuralValidationPassed=not bool(v.get('rawMeshValidatorErrors')),
                    androidPhysicalDeviceVerification=None,professionalReview=None))
    data(dirs[16]/'review-status.json',states)
    put(P/'production/README.md',root/'README.md')
    put(P/'production/README.md',dirs[18]/'REBUILD_AND_REVIEW.md')
    # Reject personal workstation strings in exported JSON and text.
    for p in root.rglob('*'):
        if p.suffix in {'.md','.py','.txt','.json','.csv'}:
            s=p.read_text(encoding='utf-8')
            check(str(Path.home()) not in s and ('PRIVATE '+'KEY-----') not in s,p)
    return root

if __name__=='__main__':
    ap=argparse.ArgumentParser()
    ap.add_argument('folder',type=Path)
    ap.add_argument('zipfile',type=Path)
    ap.add_argument('environment',type=Path)
    args=ap.parse_args()
    archive(build(args.folder,args.environment),args.zipfile)
