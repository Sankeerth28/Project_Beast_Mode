"""Build local review bundles from explicit production inputs."""
import csv,datetime,json,hashlib,re,shutil,subprocess,zipfile,sys
from pathlib import Path
P=Path('../review03').resolve()
W=Path('workstation_artifacts/r3')
S=Path(__file__).resolve().parent
A=Path('../review02/BEAST_MODE_3D_MASTER_LIBRARY')
def copy(f,d):
    d.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(f,d)
def record(f,d):f.write_text(json.dumps(d,indent=2))
for pattern in ['01*/human_base.blend','02*/*/human-muscle-rig.json','04*/*_atlas.blend','08*/[BDEP]*_02.blend','14*/production02.json','15*/*']:
    for f in A.glob(pattern):
        copy(f,P/'inputs'/f.relative_to('..'))
        if f.parent.name.startswith('15'):copy(f,P/'licenses'/f.name)
data=Path.home()/'.config/blender/4.5/extensions/blender_org/mpfb/data'
for f in ['refine','look03']:
    for t in re.findall(r"\('([a-z]+/[-a-z0-9]+)',\[",(S/(f+'.py')).read_text()):
        path=Path('targets')/(t+'.target.gz')
        copy(data/path,P/'inputs/mpfb'/path)
copy(data/'3dobjs/base.obj',P/'inputs/mpfb/3dobjs/base.obj')
for d in (S,S.parent):
    for f in d.glob('*.py'):copy(f,P/'scripts'/f.relative_to(S.parents[2]))
times={}
for f in (W/'logs').glob('*.csv'):
    rows=list(csv.DictReader(f.open()))
    if not rows:continue
    copy(f,P/'reports/telemetry'/f.name)
    def stamp(i):return datetime.datetime.fromisoformat(rows[i]['utc'])
    times[f.stem]=round((stamp(-1)-stamp(0)).total_seconds(),2)
record(P/'reports/sample-span-seconds.json',times)
print(times,flush=True)
g={r['file']:r for r in json.loads((P/'reports/glbs.json').read_text())}
states={}
for f in (P/'masters').glob('*.blend'):
    n=f.stem
    r=g.get(n+'.glb',{})
    states[n]=dict(sourceAcquired=True,license='see notices, public release pending',geometryGenerated=True,rigValidated=None,animationGenerated=(P/'review'/(n+'.mp4')).exists(),gpuRendered=True,visualReviewPassed=None,structuralValidationPassed=r.get('passed'),deviceVerified=False,professionalReview=False)
record(P/'reports/gates.json',states)
record(P/'reports/queues.json',dict(geometry=['look03','drive03'],animation=['pilots03','six03','register03','forged03'],render=['layers03','publish03'],baking=['bake03'],export=['exchange03','check03','world03'],libraryExpansion='blocked'))
if '--stage' in sys.argv:sys.exit()
for short,name in [(True,'VISUAL_REVIEW_03'),(False,'MASTER_G4_review03')]:
    dest=Path('../exports/BEAST_MODE_3D_'+name+'.zip')
    hashes=[]
    with zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED,compresslevel=1) as z:
        for f in sorted(P.rglob('*')):
            if not f.is_file() or f.is_symlink():continue
            rel=f.relative_to(P)
            if rel.parts[0] not in ['licenses','review','reports','README.md']+([] if short else ['inputs','scripts','sources','materials','exchange','renders','trials','masters']):continue
            if rel.as_posix()=='scripts/drive03.py' or f.suffix in ['.blend1','.pyc']:continue
            b=f.read_bytes()
            if f.suffix=='.blend':
                if b[:4]==bytes.fromhex('28b52ffd'):b=subprocess.check_output(['zstd','-dc',f])
                # Preserve fixed-length fields in packed binary data, including append history.
                prefix=str(P.parent).encode()
                b=b.replace(prefix,b'/'*len(prefix))
            if f.suffix==".png" and str(Path.home()).encode() in b:
                clean=bytearray(b[:8])
                i=8
                while i<len(b):
                    end=i+12+int.from_bytes(b[i:i+4],"big")
                    if b[i+4:i+8] not in (b"tEXt",b"iTXt",b"zTXt"):clean.extend(b[i:end])
                    i=end
                b=bytes(clean)
            if str(Path.home()).encode() in b:raise ValueError(rel)
            z.writestr('review03/'+rel.as_posix(),b)
            hashes.append(hashlib.sha256(b).hexdigest()+'  '+rel.as_posix())
        z.writestr('review03/SHA256SUMS','\n'.join(hashes)+'\n')
    with zipfile.ZipFile(dest) as z:
        assert z.testzip() is None
        if not short:z.extractall(W/'reopen')
    digest=hashlib.file_digest(dest.open('rb'),'sha256').hexdigest()
    Path(str(dest)+'.sha256').write_text(digest+'  '+dest.name+'\n')
    print(dest,len(hashes),digest,flush=True)
