import publish_review as p
from pathlib import Path
import json
R=Path('../review02/BEAST_MODE_3D_MASTER_LIBRARY/12_rendered_previews')
S=R/'02'
V=R/'Visual02'
V.mkdir(exist_ok=True)
p.R=V
def sheet(name,title,caption,items,n=3):
    p.board(V/(name+'.jpg'),title,caption,items,n,432,432,p.credit if name=='G' else 'BEAST MODE    /    CHECKPOINT 02     +     OptiX development renders     /     Visual approval pending')
frames=['masculine','feminine','neutral']
rpg=['god','goddess','neutral']
for k in frames:p.encode(S/k/'spin',V/(k+'.mp4'),12,36)
for k in rpg:p.encode(S/k/'guardian',V/(k+'_guardian.mp4'),8,24)
sheet('A','Foundation comparison','Previous front, revised front, profile and rear. Shared base with local shape changes.',[(k+' / '+l,S/k/f)for k in frames for l,f in [('01','before.png'),('02','spin/000.png'),('side','spin/009.png'),('rear','spin/018.png')]],4)
sheet('B','Face and hair','Shared skin texture and eye geometry. The hairline and beard texture still need refinement.',[(k,S/k/'face.png') for k in frames])
s='barbell_back_squat';b='forearm_plank'
sheet('C','Training kit','Fitted mesh panels and bound edges. Review the collar, armholes and waistband.',[(l,S/k/'kit.png')for k,l in zip(frames,['Tee','Sports top','Tank'])]+[(str(i),S/s/'42'/f'{i:03}.png') for i in [0,7,13]])
sheet('D','Grip and footwear','Check wrist position, sole profile and floor contact.',[('Grip',S/s/'contact.png'),('Plank toes',S/b/'contact.png'),('Stance',S/s/'0/000.png')])
for k,title,N,letter in [(s,'Back squat',26,'E'),(b,'Forearm plank',32,'F')]:
    for angle in (0,90,180,42):
        p.encode(S/k/str(angle),V/f'{k}_{angle}.mp4',8,N)
    sheet(letter,title,'Front, side, rear and oblique. Five instants across the clip.',[(str(a)+'°   '+str(i/8)+' s',S/k/str(a)/f'{i:03}.png')for a in (0,90,180,42)for i in [0,N//4,N//2,3*N//4,N-1]],5)
sheet('G','Synchronized views','Original reference anatomy at mid-cycle with revised natural kit. Gold marks selected structures.',[(l,S/k/'42'/f'{i:03}.png' if l=='natural' else R/'stills'/k/l/'master.png')for k,i in [(s,13),(b,16)]for l in ['natural','muscle','skeleton','focus','cutaway']],5)
sheet('H','Mobile topology','Master export 41,490 triangles · 3.40 MB · 1024 px    /    LOD 29,570 triangles · 1.75 MB · 512 px',[(label,S/(k+str(w)+'.png'))for k in ['masculine','masculine_lod'] for w,label in [(False,'Surface'),(True,'Edges')]],2)
sheet('I','Ascension guardians','Warrior C4 adaptations. Armour silhouette and character identity remain under review.',[(k,S/k/f) for f in ['guardian/002.png','armour.png'] for k in rpg])
sheet('J','Equipment and stage','Modular scale studies for equipment bindings and scene layout.',[(f.stem,f) for f in sorted((S/'equipment').glob('*.png'))])
(V/'videos.json').write_text(json.dumps(p.video,indent=2))
