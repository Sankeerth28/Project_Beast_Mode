"""Human53 diagnostics in mm. Run from repository root, use an empty local output directory."""
import argparse
import hashlib
import json
from pathlib import Path
import numpy as np

from pilot_bounds import measure
from contact_ik import DEAD, SQUAT, trial, unit
from verify import parse_glb, _read_accessor

HUMAN = {"Skin", "Shorts", "Tee", "AscensionHumanEyes", "eyebrow001", "eyelashes01", "short02", "shoes05"}


def shaft_gap(vertices, faces, center, limit=.23):
    """Triangle-to-shaft clearance by YZ projection. Restrict to central triangles."""
    tri = vertices[faces]
    tri = tri[(np.abs(tri[:, :, 0]) <= limit).all(axis=1), :, 1:] - center
    if not len(tri):
        raise ValueError("No central triangles")
    # Closest projected edge, or zero for a triangle covering the axis.
    a = tri
    b = np.roll(a, -1, axis=1)
    d = b-a
    side = a[:, :, 0]*b[:, :, 1] - b[:, :, 0]*a[:, :, 1]
    cover = (side.min(1) >= 0) | (side.max(1) <= 0)
    if np.any(cover & (np.abs(side.sum(1)) > 1e-12)):
        return -14.
    t = np.clip(-(a*d).sum(2) / np.maximum((d*d).sum(2), 1e-18), 0, 1)
    return float(np.linalg.norm(a+d*t[:, :, None], axis=2).min()*1000 - 14)


def status(gap):
    if gap < -2:
        return "penetrating"
    if gap > 3:
        return "separated"
    return "near"


def summarize(values):
    a = np.asarray(values)
    return np.round([a.min(axis=0), a.max(axis=0)], 3).tolist()


def nearest(cloud, prop, indices):
    """Unsigned vertex-to-triangle distance. -1 denotes no query points in the broad phase."""
    keep = ((cloud >= prop.min(0)-.08) & (cloud <= prop.max(0)+.08)).all(1)
    points = cloud[keep]
    if not len(points):
        return -1.
    tri = prop[indices]
    low, high = tri.min(1), tri.max(1)
    best = np.linalg.norm(prop-points[0], axis=1).min()
    for start in range(0, len(points), 64):
        query = points[start:start+64]
        # Reject pairs outside the current distance bound before projecting.
        mask = np.ones((len(query), len(tri)), dtype=bool)
        for axis in range(3):
            x = query[:, axis, None]
            mask &= (low[:, axis] <= x+best) & (high[:, axis] >= x-best)
        i, j = np.nonzero(mask)
        if not len(j):
            continue
        a, b, c = tri[j].transpose(1, 0, 2)
        normal = np.cross(b-a, c-a)
        norm = np.linalg.norm(normal, axis=1)
        normal /= np.maximum(norm[:, None], 1e-15)
        in_face = norm > 1e-15
        for v, w in ((a, b), (b, c), (c, a)):
            e = w-v
            r = query[i]-v
            in_face &= (r*np.cross(normal, e)).sum(1) >= 0
            t = np.clip((r*e).sum(1) / np.maximum((e*e).sum(1), 1e-20), 0, 1)
            best = min(best, np.linalg.norm(r-e*t[:, None], axis=1).min())
        distance = np.abs(((query[i]-a)*normal).sum(1))
        best = min(best, np.where(in_face, distance, np.inf).min())
    return best*1000


def audit(path, output, label, render=False):
    name = path.stem
    doc, buf, _ = parse_glb(path)
    meshes = {}
    for n in doc["nodes"]:
        if "skin" not in n:
            continue
        attrs = [p["attributes"] for p in doc["meshes"][n["mesh"]]["primitives"]]
        weights = np.vstack([_read_accessor(doc, buf, a["WEIGHTS_0"]) for a in attrs])
        meshes[n["name"]] = [len(weights), round(float(abs(weights.sum(1)-1).max()), 7)]
    poses, rows, frames = [], [], []
    first, last = {}, {}
    count = max(doc["accessors"][s["input"]]["count"] for s in doc["animations"][0]["samplers"])

    def observe(frame, points, faces, world):
        body = np.vstack([points[k] for k in HUMAN])
        row = {"key": frame/2, "human": np.r_[body.min(0), body.max(0)]*1000}
        for k, cloud in points.items():
            if frame == 0:
                first[k] = cloud
            last[k] = cloud
        for side in ("l", "r"):
            for j in ("hand", "lowerarm", "upperarm", "foot", "calf", "thigh"):
                row[j+side] = world[j+"_"+side][:3, 3]*1000
            upper, lower, hand = [row[k+side] for k in ("upperarm", "lowerarm", "hand")]
            row["elbowDeg"+side] = np.degrees(np.arccos(np.clip(unit(upper-lower) @ unit(hand-lower), -1, 1)))
            row["wristAxis"+side] = world["hand_"+side][:3, 1]
        # Track the same distal shoe vertices, avoiding apparent slide from
        # a different vertex becoming the lowest point during a toe roll.
        for side, sign in (("l", 1), ("r", -1)):
            shoe = points["shoes05"]
            ids = np.flatnonzero(first["shoes05"][:, 0]*sign > 0)
            index = ids[first["shoes05"][ids, 1].argmin()]
            row["shoeSlide"+side] = np.linalg.norm((shoe[index]-first["shoes05"][index])[[0, 2]])*1000
            row["shoeLow"+side] = shoe[ids, 1].min()*1000
            for grip in ("Grip" if sign == 1 else "Grip.001", "Lat grip", "Handle"):
                if grip not in points:
                    continue
                v = points[grip]
                mid = (v.max(0)+v.min(0))/2
                row["gripOffset"+side] = row["hand"+side]-mid*1000
                # Hand region against actual handle triangles. Unsigned, so this
                # cannot distinguish penetration from a close or missing grasp.
                hand = points["Skin"]
                hand = hand[np.linalg.norm(hand-row["hand"+side]/1000, axis=1) < .20]
                row["gripNearest"+side] = nearest(hand, v, faces[grip])
                break
        if name == "rowing_ergometer_intervals":
            for k in ("Footplate", "Footplate.001"):
                row[k+"Nearest"] = nearest(points["shoes05"], points[k], faces[k])
        if name == "lat_pulldown":
            for k in ("Thigh roll", "Thigh roll.001"):
                row[k+"Nearest"] = nearest(points["Shorts"], points[k], faces[k])
        if name in ("lat_pulldown", "rowing_ergometer_intervals"):
            key = "Lat grip" if name == "lat_pulldown" else "Handle"
            row["cableNearest"] = nearest(points["Live cable"], points[key], faces[key])
        row["pelvis"] = world["pelvis"][:3, 3]*1000
        if name in (DEAD, SQUAT):
            bar = next(v for k, v in points.items() if k.startswith("Olympic bar"))
            center = (bar.max(0)+bar.min(0))/2
            row["shaft"] = center*1000
            for k in ("Skin", "Shorts", "Tee"):
                gap = shaft_gap(points[k], faces[k], center[1:])
                row[k+"Gap"] = gap
                row[k+"Class"] = status(gap)
            for side in ("l", "r"):
                row["anchor"+side] = row["hand"+side]-row["shaft"]
            if frame % 2 == 0:
                sign = 1 if name == DEAD else -1
                surface = body[(abs(body[:, 0]) <= .23) & (abs(body[:, 1]-center[1]) < .030)]
                bound = (sign*surface[:, 2]).max() if len(surface) else sign*center[2]-.014
                if name == SQUAT:
                    # Outer tangent with 0.5 mm allowance at the support surface.
                    cloud = points["Tee"]
                    tri = faces["Tee"]
                    tri = tri[(np.abs(cloud[tri, 1] - center[1]).min(1) < .12)]
                    low, high = center[2]-.16, center[2]
                    for _ in range(14):
                        z = (low+high)/2
                        if shaft_gap(cloud, tri, [center[1], z]) > .5:
                            low = z
                        else:
                            high = z
                    bound = -low-.015
                poses.append(dict(world=world, bar=center, limit=bound))
        if render and frame in np.linspace(0, 2*(count-1), 5).astype(int):
            from contact_sheet import views
            frames.append(views(points, faces, name, frame/2))
        rows.append(row)

    metrics = measure(path, midpoints=True, observe=observe)
    if frames:
        from contact_sheet import save
        save(output, name, label, frames)
    report = dict(id=name, version=label, sourceHash=hashlib.sha256(path.read_bytes()).hexdigest(),
                  samples=len(rows), sourceKeys=count, meshVerticesAndMaxWeightSumError=meshes,
                  loopMaxMm=round(max(np.linalg.norm(last[k]-v, axis=1).max() for k, v in first.items())*1000, 5))
    report["ranges"] = {k: summarize(v) for k, v in metrics.items() if len(v)}
    report["motion"] = {k: summarize([r[k] for r in rows]) for k in rows[0] if not k.endswith("Class")}
    if poses:
        report["shaftPath"] = np.round([r["shaft"] for r in rows], 3).tolist()
        for k in ("Skin", "Shorts", "Tee"):
            report[k] = {s: [r["key"] for r in rows if r[k+"Class"] == s] for s in ("penetrating", "near", "separated")}
        for side in ("l", "r"):
            anchors = np.array([r["anchor"+side] for r in rows])
            report["anchorDrift"+side] = round(float(np.linalg.norm(anchors-anchors[0], axis=1).max()), 4)
        report["maxStepMm"] = round(float(np.linalg.norm(np.diff([r["shaft"] for r in rows], axis=0), axis=1).max()), 3)
    for k in ("gripOffsetl", "gripOffsetr"):
        if k in rows[0]:
            offsets = np.array([r[k] for r in rows])
            report[k+"Drift"] = round(float(np.linalg.norm(offsets-offsets[0], axis=1).max()), 4)
    if not poses:
        report["supports"] = {k: summarize(metrics[k]) for k in metrics
                              if k.endswith(("Gap", "Above18", "Plane")) or k == "rearShoe"}
    return report, poses


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("output", type=Path)
    ap.add_argument("--render", action="store_true")
    ap.add_argument("--only", nargs="+")
    args = ap.parse_args()
    out = args.output.resolve()
    if out.is_relative_to(Path.cwd().resolve()):
        raise ValueError("Use a local output directory outside the checkout")
    out.mkdir(parents=True, exist_ok=True)
    for source in sorted(Path("gpu_handoff/lod").glob("*.glb")):
        name = source.stem
        if args.only and name not in args.only:
            continue
        if name == DEAD:
            source = Path("app/src/dev/assets/exercise_pilot/refined") / source.name
        render = args.render and name in (SQUAT, DEAD, "forearm_plank")
        before, poses = audit(source, out, "baseline", render)
        result = {"baseline": before}
        if poses:
            path, errors = trial(source, out, poses)
            result["structuralErrors"] = errors
            if not errors:
                result["trial"], _ = audit(path, out, "trial", render)
        (out / (name+".json")).write_text(json.dumps(result, indent=2), encoding="utf8")
        print(name, "evaluated", flush=True)


if __name__ == "__main__":
    main()
