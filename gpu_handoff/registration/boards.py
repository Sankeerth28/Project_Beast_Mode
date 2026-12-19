"""Diagnostic overlay from registered RGB passes and true projected 3D locations."""
import json,math
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
R=Path(__file__).resolve().parent
coords=json.loads((R/'reports/projection.json').read_text())
def font(n):return ImageFont.truetype('DejaVuSans.ttf',n)
for kind,frame in [('barbell_back_squat',39),('forearm_plank',49)]:
    board=Image.new('RGB',(2200,1190),'#0a1523')
    draw=ImageDraw.Draw(board)
    draw.text((30,18),kind.replace('_',' ').title()+'    /    Control origins     •     Frame '+str(frame),font=font(38),fill='white')
    draw.text((32,74),'Cyan ring   Human      /      Amber dot   Atlas      /      Labels show 3D distance in millimetres. Lines connect projected positions.',font=font(24),fill='#c8d5de')
    base=f'{kind}_natural_{frame}'
    for j,stage in enumerate(['before','after']):
        key=f'{kind}_{stage}_{frame}'
        def load(label):return Image.open(R/'renders'/(label+'.png')).convert('RGB')
        panel=Image.blend(load(base),load(key),.58)
        off=14+j*1092
        board.paste(panel,(off,172))
        draw.text((off+8,122),['01    Original atlas','02    Rebased atlas'][j],font=font(28),fill='#93efd8')
        labels=[]
        for n in ('root','pelvis','hand_l','foot_l'):
            a,b=coords[base][n],coords[key][n]
            dist=math.dist(a['world'],b['world'])*1000
            labels.append(n.replace('_l','').title()+f'   {dist:.2f}')
            def project(d):return (off+d['pixel'][0],172+d['pixel'][1])
            x,y=project(a);u,v=project(b)
            draw.line((x,y,u,v),fill='white',width=3)
            draw.ellipse((x-11,y-11,x+11,y+11),outline='#20fbff',width=4)
            draw.ellipse((u-6,v-6,u+6,v+6),fill='#ffaf34',outline='#392800')
            if n in ('root','pelvis'):
                draw.text((x+17,y-13),n.upper(),font=font(21),fill='white',stroke_width=2,stroke_fill='#122132')
        draw.text((off+10,1072),'      /      '.join(labels),font=font(24),fill='white')
    draw.text((24,1142),'Matched OptiX passes   •   Left hand and foot shown   •   human-muscle-rig © Robin Neubauer and BodyParts3D © The Database Center for Life Science, CC BY 4.0',font=font(20),fill='#97aebf')
    board.save(R/(kind+'.jpg'),quality=95)
