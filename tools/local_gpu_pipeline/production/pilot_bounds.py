"""Read-only Human53 mobile pose audit. Run with python -B from repository root."""
from collections import defaultdict
from pathlib import Path
import json
import numpy as np
from verify import parse_glb, _read_accessor, transform


def measure(path, *, midpoints=False, observe=None):
    doc, buf, _ = parse_glb(path)
    nodes = doc["nodes"]
    skin, = doc["skins"]
    clip, = doc["animations"]
    assert clip["name"] == path.stem

    def read(index):
        return np.asarray(_read_accessor(doc, buf, index))

    inv = read(skin["inverseBindMatrices"]).reshape(-1, 4, 4).transpose(0, 2, 1)
    count = max(doc["accessors"][s["input"]]["count"] for s in clip["samplers"])
    tracks = []
    for channel in clip["channels"]:
        s = clip["samplers"][channel["sampler"]]
        times = read(s["input"]).ravel()
        values = read(s["output"])
        assert np.allclose(times, np.linspace(0, (count-1)/24, len(values)))
        if len(values) == 2:
            assert np.allclose(values[0], values[1], atol=1e-5)
            values = np.repeat(values[:1], count, axis=0)
        assert len(values) == count
        if midpoints:
            assert len(times) == 2 or s.get("interpolation", "LINEAR") == "LINEAR"
            dense = np.empty((2 * count - 1, values.shape[1]))
            dense[::2] = values
            other = values[1:].copy()
            if channel["target"]["path"] == "rotation":
                # Short-arc SLERP at exactly 1/2 for unit quaternions.
                other[(values[:-1] * other).sum(axis=1) < 0] *= -1
            dense[1::2] = (values[:-1] + other) / 2
            if channel["target"]["path"] == "rotation":
                dense[1::2] /= np.linalg.norm(dense[1::2], axis=1)[:, None]
            values = dense
        tracks.append((channel["target"], values))

    parents = {j: i for i, node in enumerate(nodes) for j in node.get("children", [])}
    meshes = []
    triangles = defaultdict(list)
    offsets = defaultdict(int)
    for i, node in enumerate(nodes):
        assert "matrix" not in node
        if "mesh" not in node:
            continue
        for prim in doc["meshes"][node["mesh"]]["primitives"]:
            attr = prim["attributes"]
            v = read(attr["POSITION"])
            joints = weights = None
            if "skin" in node:
                joints = read(attr["JOINTS_0"])
                weights = read(attr["WEIGHTS_0"])
                assert np.allclose(weights.sum(1), 1, atol=.001)
            name = node["name"]
            faces = read(prim["indices"]).reshape(-1, 3)
            triangles[name].append(faces + offsets[name])
            offsets[name] += len(v)
            meshes.append((i, np.column_stack((v, np.ones(len(v)))), joints, weights))

    faces = {k: np.vstack(t) for k, t in triangles.items()}
    stats = defaultdict(list)
    for frame in range(2 * count - 1 if midpoints else count):
        for target, values in tracks:
            nodes[target["node"]][target["path"]] = values[frame]
        cache = {}

        def world(i):
            if i not in cache:
                local = transform(nodes[i])
                cache[i] = world(parents[i]) @ local if i in parents else local
            return cache[i]

        deform = np.array([world(i) for i in skin["joints"]]) @ inv
        groups = defaultdict(list)
        for i, pos, joints, weights in meshes:
            if weights is None:
                v = (pos @ world(i).T)[:, :3]
            else:
                v = sum(np.einsum("nij,nj->ni", deform[joints[:, k], :3], pos)
                        * weights[:, k, None] for k in range(4))
            groups[nodes[i]["name"]].append(v)
        points = {k: np.vstack(v) for k, v in groups.items()}
        if observe is not None:
            observe(frame, points, faces, {n["name"]: world(i) for i, n in enumerate(nodes)})
        all_points = np.vstack(list(points.values()))
        if frame == 0:
            start = all_points
        stats["low"].append(all_points.min(0))
        stats["high"].append(all_points.max(0))
        for name, cloud in points.items():
            stats[name].append(np.r_[cloud.min(0), cloud.max(0)])
        for i in skin["joints"]:
            stats["joint/" + nodes[i]["name"]].append(world(i)[:3, 3])
        # Reference-plane checks are support proxies, not closest surface distances.
        def plane_gap(label, surface, cloud, axis=1):
            others = [i for i in range(3) if i != axis]
            lo, hi = surface.min(0), surface.max(0)
            over = ((cloud[:, others] >= lo[others]) & (cloud[:, others] <= hi[others])).all(1)
            if over.any():
                stats[label].append(cloud[over, axis].min() - hi[axis])

        body = np.vstack([points[k] for k in ["Skin", "Tee", "Shorts"]])
        if "Seat" in points:
            plane_gap("seatGap", points["Seat"], body)
        if "Sliding seat" in points:
            plane_gap("seatGap", points["Sliding seat"], body)
        if path.stem == "incline_db_press":
            bench = points["Backrest pivot"]
            _, axes = np.linalg.eigh(np.cov(bench[:, 1:].T))
            along = axes[:, -1] * np.sign(axes[0, -1])
            normal = np.array([-along[1], along[0]])
            stats["inclineDegrees"].append(np.degrees(np.arctan2(along[0], -along[1]))/1000)
            for label, cloud in [("head", points["Skin"]), ("back", points["Tee"])]:
                u = cloud[:, 1:] @ along
                within = (abs(cloud[:, 0]) < .16) & (u > (bench[:, 1:] @ along).min()) & (u < (bench[:, 1:] @ along).max())
                if label == "head":
                    within &= cloud[:, 2] < -.35
                if within.any():
                    stats[label+"Plane"].append((cloud[within, 1:] @ normal).min() - (bench[:, 1:] @ normal).max())
            stats["hubGap"].append(points["Hub"][:, 0].min() - points["Hub.002"][:, 0].max())
        if path.stem in {"push_up", "forearm_plank"}:
            skin_points = points["Skin"]
            for label, low, high in [("hand", .79 if path.stem == "forearm_plank" else .57, 1.2),
                                     ("elbow", .47, .74)]:
                area = skin_points[(skin_points[:, 2] > low) & (skin_points[:, 2] < high)]
                stats[label+"Above18"].append(area[:, 1].min() - .018)
            stats["teeAbove18"].append(points["Tee"][:, 1].min() - .018)
        if path.stem == "bulgarian_split_squat":
            plane_gap("rearShoe", points["Seat"], points["shoes05"])
        if path.stem in {"barbell_back_squat", "conventional_deadlift"}:
            bar = next(v for k, v in points.items() if k.startswith("Olympic bar"))
            name = next(k for k in points if k.startswith("Olympic bar"))
            mid = (bar[:, 0].min()+bar[:, 0].max()) / 2
            tri = bar[faces[name]]
            shaft = tri[(tri[:, :, 0].min(1) < mid) & (tri[:, :, 0].max(1) > mid)]
            yz = shaft[:, :, 1:].reshape(-1, 2)
            center = (yz.max(0) + yz.min(0)) / 2
            radial = np.linalg.norm(yz-center, axis=1)
            radius = radial.mean()
            assert np.allclose(radial, .014, atol=.00001)
            stats["shaft"].append(np.r_[center, radius])
            floor = points["Platform"][:, 1].max()
            stats["floor"].append([floor, bar[:, 1].min()-floor, points["shoes05"][:, 1].min()-floor])
            for label in ["Skin", "Shorts", "Tee"]:
                v = points[label]
                radial = np.linalg.norm(v[:, 1:] - center, axis=1) - radius
                # Intersect the x-directed shaft axis with each triangle in YZ projection.
                tri = v[faces[label]]
                lo, hi = tri[:, :, 1:].min(1), tri[:, :, 1:].max(1)
                tri = tri[((lo <= center) & (hi >= center)).all(1)]
                a, b, c = tri.transpose(1, 0, 2)
                u, w = b-a, c-a
                det = u[:, 1]*w[:, 2]-u[:, 2]*w[:, 1]
                dy, dz = (center-a[:, 1:]).T
                with np.errstate(divide="ignore", invalid="ignore"):
                    p = (dy*w[:, 2]-dz*w[:, 1])/det
                    q = (dz*u[:, 1]-dy*u[:, 2])/det
                    x = a[:, 0]+p*u[:, 0]+q*w[:, 0]
                hits = x[(p >= 0) & (q >= 0) & (p+q <= 1) & (np.abs(x) < .23)]
                stats[label + "/hits"].append(len(hits)/1000)
                stats[label + "/shaft"].append(radial[np.abs(v[:, 0]) < .23].min())
            for sign in [-1, 1]:
                v = points["Skin"]
                band = v[(v[:, 0]*sign > .245) & (v[:, 0]*sign < .55)]
                stats["gripBand" + str(sign)].append(np.linalg.norm(band[:, 1:]-center, axis=1).min()-radius)
    stats["loop"] = [np.linalg.norm(start-all_points, axis=1).max()]
    return {k: np.round(np.asarray(v)*1000, 3).tolist() for k, v in stats.items()}


if __name__ == "__main__":
    print(json.dumps({p.stem: measure(p) for p in sorted(Path("gpu_handoff/lod").glob("*.glb"))}))
