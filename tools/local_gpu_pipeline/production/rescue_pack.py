"""Make an incremental private archive from allowlisted production directories."""
import hashlib,json,subprocess,zipfile,datetime,shutil,csv
from pathlib import Path
P=Path('../handoff').resolve()
E=P.parent/'exports'
S=Path(__file__).resolve().parent
def digest(f):return hashlib.file_digest(f.open('rb'),'sha256').hexdigest()
def git(*args):return subprocess.check_output(['git',*args],text=True).strip()
def read(name):return json.loads((P/'reports'/(name+'.json')).read_text())
def clean(f):
    b=f.read_bytes()
    if f.suffix=='.blend':
        raw=subprocess.check_output(['zstd','-dc',f]) if b[:4]==bytes.fromhex('28b52ffd') else b
        prefix=str(P.parent).encode()
        if prefix in raw:
            raw=raw.replace(prefix,b'/'*len(prefix))
            b=subprocess.check_output(['zstd','-3','-c'],input=raw)
        assert str(Path.home()).encode() not in raw
    if f.suffix=='.png':
        clean=bytearray(b[:8]);i=8
        while i<len(b):
            end=i+12+int.from_bytes(b[i:i+4],'big')
            if b[i+4:i+8] not in (b'tEXt',b'iTXt',b'zTXt'):clean.extend(b[i:end])
            i=end
        b=bytes(clean)
    if str(Path.home()).encode() in b:raise ValueError(f.name)
    return b
times={}
for f in (P/'work/logs').glob('*.csv'):
    r=list(csv.DictReader(f.open()))
    times[f.stem]=round((datetime.datetime.fromisoformat(r[-1]['utc'])-datetime.datetime.fromisoformat(r[0]['utc'])).total_seconds(),2)
    shutil.copy(f,P/'reports')
v=read('validation');lod=read('lod')
for group,folder in [(v,'exchange'),(lod,'lod')]:
    for item in group:
        assert item['sha256']==digest(P/folder/item['file'])
        assert item['passed'] or item.get('staticException')
        assert not item.get('sampleFailure')
assert len(v)==16 and len(lod)==8 and len(read('families'))==123
status=dict(start='2026-12-19T16:21:07+05:30',snapshot=datetime.datetime.now().astimezone().isoformat(),gpu=git('rev-parse','HEAD'),sync=git('rev-parse','sync/latest-workstation'),baseline='824a67927f361d55ef8d05c831be7fe2860980ca',timingSampleSpansSeconds=times,rawValidatorPass=sum(x['passed'] for x in v),staticExceptions=[x['file'] for x in v if x.get('staticException')],structuralByRole=16,lodPass=8,actions=list(read('contact')),queueCount=123,blocked=115,release=False,deviceVerified=False,professionalReview=False,externalTransferVerified=False,registrationPassed=False,openIssues=['registration over 10 mm','grip and bench mechanics require human review','deformation and LOD visual QA','no device test','InBody release blocker'],dependencies={f.name:dict(bytes=f.stat().st_size,sha256=digest(f)) for f in sorted(E.glob('BEAST*')) if f.suffix=='.bundle' or 'review' in f.name and f.suffix=='.zip'})
(E/'GPU_HANDOFF_STATUS.json').write_text(json.dumps(status,indent=2))
dest=E/'BEAST_MODE_3D_MASTER_FINAL_GPU_HANDOFF.zip'
files={}
for folder in ('actions','exchange','jobs','lod','mapped','masters','materials','renders','reports','review','science'):
    for f in (P/folder).rglob('*'):
        if f.is_file() and f.suffix in ['.json','.blend','.glb','.md','.jpg','.png','.mp4','.csv'] and not f.is_symlink():files[f.relative_to(P).as_posix()]=f
for f in S.glob('rescue*.py'):files['scripts/'+f.name]=f
for f in Path('../review03/licenses').glob('*'):files['licenses/'+f.name]=f
for name in ['GPU_HANDOFF_README.md','GPU_HANDOFF_STATUS.json','transfer.sh']:files[name]=E/name
hashes=[]
tmp=dest.with_suffix('.partial')
with zipfile.ZipFile(tmp,'w',zipfile.ZIP_DEFLATED,compresslevel=1) as z:
    for name,f in sorted(files.items()):
        b=clean(f)
        z.writestr('handoff/'+name,b)
        hashes.append(hashlib.sha256(b).hexdigest()+'  '+name)
    z.writestr('handoff/SHA256SUMS','\n'.join(hashes)+'\n')
with zipfile.ZipFile(tmp) as z:
    assert z.testzip() is None
    z.extractall(P/'work/unpack')
for name in files:
    assert digest(P/'work/unpack/handoff'/name)==hashes[sorted(files).index(name)][:64]
tmp.replace(dest)
for f in [dest,E/'GPU_HANDOFF_README.md',E/'GPU_HANDOFF_STATUS.json',E/'transfer.sh',E/'BEAST_MODE_3D_GPU_HANDOFF.bundle']:
    Path(str(f)+'.sha256').write_text(digest(f)+'  '+f.name+'\n')
print(len(files),dest.stat().st_size,digest(dest))
