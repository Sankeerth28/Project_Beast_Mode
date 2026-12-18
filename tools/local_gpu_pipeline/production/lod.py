"""Preserve both sources, export small texture variants, and inspect each static rig."""
import sys,json,os
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from export_mobile_assets import optimize_glb_for_mobile
from validate_assets import parse_glb,sha256_file,_read_accessor
from PIL import Image
import io
import numpy as np
D=Path(os.environ.get('BEAST_OUTPUT_DIR','workstation_artifacts'))/'candidate'
reports=[]
for src in sorted((D/'foundations').glob('*/*.glb')):
    out=D/'foundation_mobile'/src.name
    size=512 if 'lod1' in src.name else 1024
    optimize_glb_for_mobile(src,out,size)
    doc,buf,_=parse_glb(out)
    tris=0
    prims=0
    def acc(attr):return np.array(_read_accessor(doc,buf,attr))
    joints=len(doc['skins'][0]['joints'])
    if joints!=53 or len(acc(doc['skins'][0]['inverseBindMatrices']))!=joints:raise ValueError('binding')
    for m in doc['meshes']:
        for p in m['primitives']:
            attr=p['attributes']
            for key in ['POSITION','NORMAL','TEXCOORD_0','WEIGHTS_0']:
                if not np.isfinite(acc(attr[key])).all():raise ValueError(key)
            if acc(attr['JOINTS_0']).max()>=joints or not np.allclose(acc(attr['WEIGHTS_0']).sum(1),1,atol=.001):raise ValueError('skin')
            tris+=doc['accessors'][p['indices']]['count']//3
            prims+=1
    textures=[]
    for im in doc['images']:
        b=doc['bufferViews'][im['bufferView']]
        start=b.get('byteOffset',0)
        with Image.open(io.BytesIO(buf[start:start+b['byteLength']])) as img:
            if img.format not in ('PNG','JPEG') or max(img.size)>size:raise ValueError('texture')
            textures.append(img.size)
    reports.append(dict(file=src.name,sha256=sha256_file(out),joints=joints,triangles=tris,primitives=prims,textureSizes=textures,bytes=out.stat().st_size))
    print(src.name,tris,out.stat().st_size,flush=True)
if len(reports)!=6:raise ValueError('missing foundation exports')
(D/'foundation-audit.json').write_text(json.dumps(reports,indent=2))
