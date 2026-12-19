"""Run from any directory with the production NumPy and Pillow environment."""
import hashlib
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(ROOT / "tools/local_gpu_pipeline/production"))
from rescue_validate import test

def require(ok, name):
    if not ok:
        raise ValueError(name)

def verify():
    for line in (HERE / "SHA256SUMS").read_text().splitlines():
        expected, rel = line.split("  ", 1)
        path = (HERE / rel).resolve()
        require(path.is_relative_to(HERE), rel)
        require(hashlib.sha256(path.read_bytes()).hexdigest() == expected, rel)
    models = ROOT / "app/src/main/assets/models"
    canonical = json.loads((models / "exercise_3d_manifest.json").read_text())["exercises"]
    ids = {item["exerciseId"] for item in canonical}
    jobs = {p.stem: json.loads(p.read_text()) for p in (HERE / "jobs").glob("*.json")}
    require(len(ids) == 123 and jobs.keys() == ids, "canonical IDs")
    for name, job in jobs.items():
        require(job["exerciseId"] == name and not job["approved"], name)
        require((models.parent / job["assetPath"]).is_file(), name)
        require(any((ROOT / "app/src/main/res/drawable-nodpi").glob(job["thumbnailDrawableName"] + ".*")), name)
    pilots = {n for n,j in jobs.items() if j["status"] == "candidate"}
    require(len(pilots) == 8, "pilot count")
    atlas = {n+"_atlas" for n in pilots if jobs[n].get("atlas")}
    require(len(atlas) == 2, "atlas count")
    for directory, expected in [("exchange",pilots|atlas), ("lod",pilots)]:
        files = list((HERE/directory).glob("*.glb"))
        require({f.stem for f in files} == expected, directory)
        for path in sorted(files):
            result = test(path)
            require(result["passed"] and not result.get("sampleFailure"), path)
            bindings = json.loads((HERE/"actions"/(path.stem+".json")).read_text())
            require(len(bindings["bones"]) == result["skinnedJointCount"], path)
            require((HERE/"actions"/(path.stem+".blend")).is_file(), path)
    print("Verified handoff checksums, 123 jobs and 18 experimental GLBs")

if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Run without -O so validator assertions remain enabled")
    verify()
