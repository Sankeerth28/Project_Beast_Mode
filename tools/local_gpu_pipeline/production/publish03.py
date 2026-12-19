"""Assemble local proof boards and MP4s from the original Cycles sequence. No network I/O."""
import json,os,subprocess
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
D=Path("../review03")
R=D/'review'
R.mkdir(exist_ok=True)
credit='Anatomy adapted from human-muscle-rig © 2026 Robin Neubauer and BodyParts3D © The Database Center for Life Science  /  CC BY 4.0'
fontroot=Path(os.getenv('REVIEW_FONTS','/usr/share/fonts/truetype/dejavu'))
def face(size,bold=False):
    return ImageFont.truetype(str(fontroot/('DejaVuSans-Bold.ttf' if bold else 'DejaVuSans.ttf')),size)

def board(path,title,subtitle,items,cols,w=456,h=342,source=credit):
    rows=(len(items)+cols-1)//cols
    width=64+(w+12)*cols-12
    height=135+(h+50)*rows+48
    im=Image.new('RGB',(width,height),'#0c141f')
    ctx=ImageDraw.Draw(im)
    def text(x,y,msg,size,color='#f3f5fa',bold=False):
        ctx.text((x,y),msg,font=face(size,bold),fill=color)
    text(32,20,'BEAST MODE    /    ASCENSION                                             MOVEMENT STUDIES     +     03',15,'#c4ed66',True)
    text(32,46,title,35,bold=True)
    text(32,96,subtitle,17,'#bac9d7')
    for i,(label,p) in enumerate(items):
        x=32+(w+12)*(i%cols)
        y=135+(h+50)*(i//cols)
        with Image.open(p) as tile:
            tile.thumbnail((w,h),Image.Resampling.LANCZOS)
            im.paste(tile,(x+(w-tile.width)//2,y+(h-tile.height)//2))
        text(x,y+h+8,f'{i+1:02d}',15,'#c4ed66',True)
        text(x+36,y+h+7,label,16,bold=True)
    text(32,height-34,source,13,'#98aebe')
    im.save(path)

video=[]
def encode(root,out,fps,frames,atlas=False):
    out.parent.mkdir(exist_ok=True,parents=True)
    if len(list(root.glob('*.png')))!=frames:raise RuntimeError(f'Incomplete sequence {root}')
    subprocess.run(['ffmpeg','-loglevel','error','-y','-framerate',str(fps),'-i',str(root/'%03d.png'),
        '-c:v','libx264','-pix_fmt','yuv420p','-crf','16','-threads','6','-movflags','+faststart',
        '-metadata','comment='+(credit if atlas else 'Beast Mode / Ascension'),str(out)],check=True)
    data=json.loads(subprocess.check_output(['ffprobe','-loglevel','error','-count_frames','-show_entries',
        'stream=width,height,nb_read_frames,codec_name,duration','-of','json',str(out)]))['streams'][0]
    if int(data['nb_read_frames'])!=frames:raise ValueError(out)
    video.append(dict(path=out.relative_to(R).as_posix(),**data))

A=D/'renders'
for d in sorted(A.iterdir()):
    if d.is_dir():
        n=48 if 'plank' in d.name else 38 if 'back_squat' in d.name else 24 if d.name in ('Spartan','Olympian','Vanguard') else 36
        encode(d,R/(d.name+'.mp4'),12,n,'atlas' in d.name)
(R/'video.json').write_text(json.dumps(video,indent=2))
note='Development studies    /    MakeHuman system assets    /    Cycles OptiX'
board(R/'faces.png','Human foundations','Inspect eyelids, hairlines, footwear and seams. Clothing remains provisional.',[(k+s,A/(k+s+'.png')) for s in ('','Full') for k in ('Cedar','Iris','Onyx')],3,470,510,note)
board(R/'armour.png','Ascension armour','Independent equipment studies    /    Inspect plate clearance and face fit.',[(l,A/(k+'.png')) for k,l in zip(('Spartan','Olympian','Vanguard'),('Obsidian Spartan','Olympian Guardian','Celestial Vanguard'))],3,510,680,note)
for k,i in [('barbell_back_squat','019'),('forearm_plank','024')]:
    board(R/(k+'.png'),k.replace('_',' ').title(),'Registration pending    /    Gold identifies selected structures without quantifying activation.',[('Human',A/k/(i+'.png')),('Muscle',A/(k+'_atlas')/(i+'.png'))]+[(s.title(),A/(k+'_'+s+'.png')) for s in ('skeleton','focus','cutaway')],5,350,300)
for j,names in enumerate([['conventional_deadlift','incline_db_press','lat_pulldown','push_up'],['bulgarian_split_squat','rowing_ergometer_intervals','Pulldown','Ergometer']]):
    board(R/f'motion{j+1}.png','Movement and equipment','Development only    /    Start, quarter cycle and midpoint. Review the accompanying loops for continuity.',[(k.replace('_',' ').title(),A/k/f'{i:03}.png') for k in names for i in (0,9,18)],3,425,340,note)
