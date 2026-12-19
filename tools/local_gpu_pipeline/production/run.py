"""Run isolated Blender stages, keep portable logs of GPU and system load."""
import csv,datetime,os,shutil,subprocess,sys,time
from pathlib import Path
previous=(0,0)
def system():
    global previous
    if not Path('/proc/stat').is_file():return ['n/a','n/a']
    a=list(map(int,Path('/proc/stat').read_text().splitlines()[0].split()[1:9]))
    total=sum(a)
    idle=a[3]+a[4]
    load=round(100*(1-(idle-previous[1])/max(1,total-previous[0])),2)
    previous=(total,idle)
    mem={r.split(':')[0]:int(r.split()[1]) for r in Path('/proc/meminfo').read_text().splitlines()}
    return [load,(mem['MemTotal']-mem['MemAvailable'])//1024]
system()
W=Path(os.environ.get('BEAST_OUTPUT_DIR','workstation_artifacts')).resolve()
logdir=W/'logs'
logdir.mkdir(exist_ok=True,parents=True)
for stage in sys.argv[1:]:
    runname=stage+os.getenv('RUN_LABEL','')
    script=Path(__file__).with_name(stage+'.py')
    if not script.is_file():raise ValueError(stage)
    with (logdir/(runname+'.log')).open('w') as log,(logdir/(runname+'.csv')).open('w',newline='') as output:
        stats=csv.writer(output)
        stats.writerow(['utc','gpu','driver','gpu_pct','vram_MiB','gpu_C','gpu_W','cpu_pct','system_used_MiB','disk_free_GiB'])
        cmd=[os.environ['BEAST_BLENDER_EXE'],'-b','--factory-startup','--python-exit-code','1','-P',str(script)]
        proc=subprocess.Popen(cmd,stdout=log,stderr=subprocess.STDOUT)
        while proc.poll() is None:
            try:
                gpu=subprocess.check_output(['nvidia-smi','--query-gpu=name,driver_version,utilization.gpu,memory.used,temperature.gpu,power.draw','--format=csv,noheader,nounits'],text=True,timeout=5).splitlines()[0].split(', ')
            except (OSError,subprocess.SubprocessError,IndexError):gpu=['n/a']*6
            stats.writerow([datetime.datetime.now(datetime.timezone.utc).isoformat(),*gpu,*system(),shutil.disk_usage(W).free//2**30])
            output.flush()
            time.sleep(1)
        if proc.returncode:raise SystemExit(f'{stage} failed with code {proc.returncode}. See logs/{runname}.log')
