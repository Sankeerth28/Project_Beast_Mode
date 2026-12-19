"""Build diagnostic strips and timed loops from eight sparse samples per motion."""
from pathlib import Path
import json,subprocess
from PIL import Image,ImageDraw,ImageFont
root=Path('../handoff')
dest=root/'review';dest.mkdir(exist_ok=True)
credit='human-muscle-rig © 2026 Robin Neubauer and BodyParts3D © The Database Center for Life Science, CC BY 4.0. Retargeted.'
def board(name,items):
    im=Image.new('RGB',(1520,120+340*((len(items)+3)//4)),'#101a26')
    draw=ImageDraw.Draw(im)
    draw.text((24,18),'ASCENSION    /    GPU HANDOFF      +      '+name.upper(),font=ImageFont.truetype('DejaVuSans-Bold.ttf',23),fill='#bcee71')
    for j,(label,path) in enumerate(items):
        tile=Image.open(path);tile.thumbnail((368,294))
        x=14+375*(j%4);y=72+340*(j//4)
        im.paste(tile,(x,y))
        draw.text((x,y+300),label,font=ImageFont.truetype('DejaVuSans.ttf',16),fill='white')
    draw.text((18,im.height-32),credit,font=ImageFont.truetype('DejaVuSans.ttf',14),fill='#bac8de')
    im.save(dest/(name+'.jpg'),quality=94)
panels=[];videos={}
for d in sorted((root/'renders').iterdir()):
    if not d.is_dir():continue
    n=d.name
    frames=96 if 'plank' in n else 76 if 'back_squat' in n else 72
    mp4=dest/(n+'.mp4')
    subprocess.run(['ffmpeg','-loglevel','error','-y','-framerate',f'192/{frames}','-i',str(d/'%03d.png'),'-vf','fps=24','-c:v','libx264','-pix_fmt','yuv420p','-crf','16','-metadata','comment='+credit,str(mp4)],check=True)
    count=int(subprocess.check_output(['ffprobe','-v','error','-count_frames','-show_entries','stream=nb_read_frames','-of','csv=p=0',str(mp4)]))
    assert count==frames
    videos[n]=dict(uniqueSamples=8,playbackFrames=count,fps=24)
    panels.extend([(n.replace('_',' ')+f'    {i}/8',d/f'{i:03}.png') for i in (0,2,4,6)])
board('contact studies',panels)
board('anatomy studies',[(k.replace('_',' ')+'   '+m,root/'renders'/(k+'_atlas/004.png' if m=='muscle' else k+'_'+m+'.png')) for k in ['barbell_back_squat','forearm_plank'] for m in ['muscle','skeleton','focus','cutaway']])
(dest/'video.json').write_text(json.dumps(videos,indent=2))
