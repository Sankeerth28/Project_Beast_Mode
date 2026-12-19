# GPU handoff • development review

This branch keeps Android v2.4.4-beta (21), Room v9 and all 123 live exercise models and thumbnails unchanged. The files here are optional review inputs. No Android module packages them. Do not release or use them as technique guidance.

| Location | Purpose |
|---|---|
| [Asset manifest](ASSET_MANIFEST.json) | Source revision, byte counts, hashes, embedded images and per-file provenance |
| [Recovery inventory](FILE_INVENTORY.csv) | All 39 local transfer files, including retained archives and sidecars |
| [Status](GPU_HANDOFF_STATUS.json) | Checkpoints, private prerequisites and approval gates |
| [Restore instructions](RESTORE_INSTRUCTIONS.md) | CPU verification, optional Blender and GPU work, AI Studio import |
| [Open findings](KNOWN_DEFECTS.md) | Release blockers, contact limitations and registration measurements |
| [Rights](licenses/README.md) | Scope, required notices and redistribution boundaries |
| [Science records](SCIENCE.md) | Original movement audits and limits of the evidence |

## Review an exercise

Start with [the squat job](jobs/barbell_back_squat.json). Its ID selects the standard GLB in exchange, the lighter variant in lod and a Blender action library plus a JSON binding in actions. Each GLB stands alone with its required images embedded. The job's assetPath names the historical Android file. Some filenames differ from the exercise ID. Do not copy a candidate over that path.

The eight pairs cover back squat, conventional deadlift, incline dumbbell press, lat pulldown, push-up, Bulgarian split squat, forearm plank and rowing. Two additional exchange files ending in _atlas contain the corrected control trials. The matching editable trials include nondeforming tool sockets. They retain separate actions from the earlier atlas libraries. Never apply an old atlas action directly over a rebased trial. Equipment includes the independent pulldown and ergometer assemblies.

Only eight jobs have candidates. The other 115 are blocked. No job is approved. The jobs are a snapshot, not instructions to execute arbitrary commands. [Production tooling](../tools/local_gpu_pipeline/production/) was already part of this branch's parent. The registration directory adds the exit trial workflow. Keep master scenes, textures, private archives and videos in the owner-controlled recovery set. No remote storage receipt was available.
