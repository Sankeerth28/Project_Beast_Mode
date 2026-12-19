"""Write independent, editable copies with embedded texture data and clean paths."""
from pathlib import Path
import sys,hashlib
sys.path.insert(0,str(Path(__file__).resolve().parent))
from scenes import *
folder=D/'packed'
folder.mkdir(exist_ok=True)
bpy.context.preferences.filepaths.save_version=0
audit=[]
sources=[*D.glob('*.blend'),*D.glob('study/*.blend'),*D.glob('foundations/*/*.blend'),
         *D.glob('portable/*.blend'),*D.glob('library/*.blend')]
for src in sources:
    if src.stem.endswith('_atlas') and src.parent==D:continue
    bpy.ops.wm.open_mainfile(filepath=str(src))
    sc=bpy.context.scene
    bpy.data.use_autopack=False
    sc.render.filepath='//renders/'
    for screen in bpy.data.screens:
        for area in screen.areas:
            for space in area.spaces:
                if space.type=='FILE_BROWSER' and space.params:
                    space.params.directory=b'/'*600
                    space.params.directory=b'//'
    if bpy.data.libraries or bpy.data.texts:raise RuntimeError(src.name)
    images=[]
    for image in bpy.data.images:
        if image.source!='FILE':continue
        if not image.packed_file:raise ValueError(image.name)
        image.filepath_raw='//textures/'+Path(image.name).name
        images.append(dict(name=image.name,sha256=hashlib.sha256(image.packed_file.data).hexdigest()))
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/src.name),compress=True,relative_remap=False)
    audit.append(dict(name=src.name,images=images,actions=[a.name for a in bpy.data.actions],objects=len(sc.objects)))
(D/'packed.json').write_text(json.dumps(audit,indent=2))
