"""Pack stand-alone rebuild inputs and extract both baked armature actions per rig."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from scenes import *
out=D/'portable'
out.mkdir(exist_ok=True)
bpy.context.preferences.filepaths.save_version=0

def save(name):
    bpy.context.scene.render.filepath='//renders/'
    bpy.data.use_autopack=False
    if bpy.data.libraries or bpy.data.texts:raise RuntimeError('External library or text')
    for image in bpy.data.images:
        if image.source=='FILE':
            if not image.packed_file:raise RuntimeError(image.name)
            image.filepath_raw='//textures/'+Path(image.name).name
    bpy.ops.wm.save_as_mainfile(filepath=str(out/name),compress=True,relative_remap=False)

bpy.ops.wm.open_mainfile(filepath=str(W/'intermediate'/'human_base.blend'))
save('human_base.blend')
for suffix,rig in [('', 'Human53'),('_atlas','Atlas76')]:
    bpy.ops.wm.read_factory_settings(use_empty=True)
    for kind in POC_EXERCISES:
        with bpy.data.libraries.load(str(D/(kind+suffix+'.blend'))) as (src,dst):
            dst.actions=[a for a in src.actions if a==kind or a.startswith('Olympic bar')]
        for action in dst.actions:
            action.use_fake_user=True
            if action.name!=kind:action.name=kind+'_equipment'
            print('CLIP',rig,action.name,list(action.frame_range))
    bpy.ops.outliner.orphans_purge(do_recursive=True)
    if any(a.library for a in bpy.data.actions):raise ValueError('Linked action')
    bpy.data.batch_remove(list(bpy.data.libraries))
    if len(bpy.data.actions)!=3:raise ValueError('Expected three local actions')
    save(rig+'_actions.blend')
