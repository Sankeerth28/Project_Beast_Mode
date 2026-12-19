"""Assemble local proof boards and MP4s from the original Cycles sequence. No network I/O."""
import json,os,subprocess
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
D=Path(os.getenv('BEAST_OUTPUT_DIR','workstation_artifacts'))/'candidate'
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
    text(32,20,'BEAST MODE    /    ASCENSION                                             MOVEMENT STUDIES     +     02',15,'#c4ed66',True)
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

labels={'natural':'Training kit','focus':'Group highlight','muscle':'Muscle study','skeleton':'Skeleton','cutaway':'One-sided cutaway'}
kinds={'barbell_back_squat':'Barbell back squat','forearm_plank':'Forearm plank'}
if __name__=='__main__':
    tile=[]
    for kind,title in kinds.items():
        root=D/'renders'/kind
        static='plank' in kind
        span=48 if static else 38
        (R/kind).mkdir(exist_ok=True)
        for mode,label in labels.items():
            encode(root/mode/'frames',R/kind/(mode+'.mp4'),12,span,mode!='natural')
            if mode in ('natural','muscle'):
                encode(root/mode/'full',R/kind/(mode+'_24fps.mp4'),24,span*2,mode!='natural')
            items=[(f'{i/12:.2f} s',root/mode/'frames'/f'{i:03d}.png') for i in [round((span-1)*j/7) for j in range(8)]]
            board(R/kind/(mode+'_motion.jpg'),title+'   /   '+label,
                'Held position with a moving camera' if static else 'One controlled cycle, sampled at eight points',items,4,360,270)
        board(R/kind/'angles.jpg',title,'Front, side, rear and three-quarter views   /   Midpoint of the clip',
              [(label+'   /   '+angle.replace('_',' '),root/mode/(angle+'.png')) for mode,label in labels.items()
               for angle in ['front','side','rear','three_quarter']],4,420,315)
        board(R/kind/'detail.jpg',title+'   /   Detail','Inspect mesh deformation, equipment and points of support.',
              [(label+'   /   '+angle,root/mode/(angle+'.png')) for mode,label in labels.items()
               for angle in ['detail','support']],2,656,492)
        tile+=[(title+'   /   '+labels[mode],root/mode/'master.png') for mode in ['natural','muscle','skeleton']]
    board(R/'review.jpg','Squat and plank    /    First review',
          'Two retargeted rigs   •   Cycles OptiX   •   Movement and anatomy require expert review',tile,3,508,381)
    board(R/'layers.jpg','Anatomy    /    Selection and visibility',
          'Gold identifies selected structures. It carries no activation or intensity score.',
          [(title+'   /   '+labels[mode],D/'renders'/k/mode/'master.png') for k,title in kinds.items()
           for mode in ['focus','cutaway']],2,624,468)
    frames=['masculine','neutral','feminine']
    board(R/'contours.jpg','Human foundation    /    Contour studies',
          'Single hm08 rig   •   Adjustable proportions   •   Shared temporary appearance',
          [(label.title(),D/'foundations'/label/'frames'/f'{i:03d}.png') for i in [0,8,20] for label in frames],
          3,378,432,'Project Beast Mode   /   Warrior hm08 lineage   /   Source files retain the contour slider.')
    for label in frames:
        encode(D/'foundations'/label/'frames',R/'turntables'/(label+'.mp4'),12,48)
    (R/'videos.json').write_text(json.dumps(video,indent=2))
