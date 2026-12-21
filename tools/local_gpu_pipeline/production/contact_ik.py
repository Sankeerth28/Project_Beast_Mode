"""Offline Human53 arm constraint trials. Never writes application assets."""
import struct
from collections import defaultdict
from pathlib import Path

import numpy as np
from verify import parse_glb, validate_glb

DEAD = "conventional_deadlift"
SQUAT = "barbell_back_squat"


def unit(v):
    length = np.linalg.norm(v)
    if length < 1e-8:
        raise ValueError("Degenerate constraint")
    return v / length


def align(a, b):
    a, b = unit(a), unit(b)
    x, y, z = np.cross(a, b)
    k = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]])
    if a @ b < -.99999:
        raise ValueError("Ambiguous half-turn")
    return np.eye(3) + k + k @ k / (1 + a @ b)


def quaternion(m):
    # Eigenvector form, glTF XYZW order. Project small scale residuals to SO(3).
    a, b, c = m
    k = [[a[0]-b[1]-c[2], b[0]+a[1], c[0]+a[2], c[1]-b[2]],
         [b[0]+a[1], b[1]-a[0]-c[2], c[1]+b[2], a[2]-c[0]],
         [c[0]+a[2], c[1]+b[2], c[2]-a[0]-b[1], b[0]-a[1]],
         [c[1]-b[2], a[2]-c[0], b[0]-a[1], np.trace(m)]]
    return np.linalg.eigh(k)[1][:, -1]


def bend(a, b, c, target):
    """Two-link IK. Keep original elbow plane and link lengths."""
    axis = unit(target-a)
    pole = unit(b-a-axis*((b-a) @ axis))
    d, upper, lower = map(np.linalg.norm, (target-a, b-a, c-b))
    if not abs(upper-lower) < d < upper+lower:
        raise ValueError("Target outside arm reach")
    x = (upper**2 - lower**2 + d**2)/(2*d)
    return a + axis*x + pole*np.sqrt(max(0, upper**2-x*x))


def solve(name, poses):
    # Use the front (deadlift) or rear (squat) surface of the central body
    # near the moving shaft. Smooth the constraint, then enforce reach.
    sign = 1 if name == DEAD else -1
    raw = np.array([pose["limit"] for pose in poses])
    smooth = np.convolve(np.pad(raw, 3, mode="reflect"), [1, 6, 15, 20, 15, 6, 1], "valid")/64
    tracks = defaultdict(list)
    for pose, bound, avg in zip(poses, raw, smooth):
        world = pose["world"]
        bar = pose["bar"]
        z = sign * (max(avg, bound) + (.008 if name == DEAD else .001) + .014)
        shift = np.array([0., 0., z-bar[2]])
        arms = []
        for side in ("l", "r"):
            keys = [k+"_"+side for k in ("clavicle", "upperarm", "lowerarm", "hand")]
            parent, shoulder, elbow, wrist = [world[k] for k in keys]
            a, b, c = [t[:3, 3] for t in (shoulder, elbow, wrist)]
            reach = np.linalg.norm(a-b)+np.linalg.norm(b-c)-.001
            lateral = (c+shift-a)[[0, 2]]
            if lateral @ lateral >= reach**2:
                raise ValueError("No vertical reach")
            shift[1] = max(shift[1], a[1]-c[1]-np.sqrt(reach**2-lateral @ lateral))
            arms.append((keys, parent, shoulder, elbow, wrist, a, b, c))
        for keys, parent, shoulder, elbow, wrist, a, b, c in arms:
            end = c+shift
            mid = bend(a, b, c, end)
            u = align(b-a, mid-a) @ shoulder[:3, :3]
            v = align(c-b, end-mid) @ elbow[:3, :3]
            for key, r in zip(keys[1:], (parent[:3,:3].T @ u, u.T @ v, v.T @ wrist[:3,:3])):
                q = quaternion(r)
                if tracks[key] and tracks[key][-1] @ q < 0:
                    q *= -1
                tracks[key].append(q)
        tracks["bar"].append(shift)
    return tracks


def trial(source, out, poses):
    doc, _, _ = parse_glb(source)
    tracks = solve(source.stem, poses)
    raw = bytearray(source.read_bytes())
    base = 28 + struct.unpack_from("<I", raw, 12)[0]
    anim, = doc["animations"]
    written = set()
    for ch in anim["channels"]:
        target = ch["target"]
        name = doc["nodes"][target["node"]]["name"]
        key = "bar" if name.startswith("Olympic bar") else name
        prop = "translation" if key == "bar" else "rotation"
        if key not in tracks or target["path"] != prop:
            continue
        index = anim["samplers"][ch["sampler"]]["output"]
        assert sum(s["output"] == index for s in anim["samplers"]) == 1
        acc = doc["accessors"][index]
        view = doc["bufferViews"][acc["bufferView"]]
        assert acc["componentType"] == 5126 and acc["count"] == len(poses)
        assert not any(k in acc for k in ("sparse", "min", "max"))
        n = 3 if key == "bar" else 4
        assert view.get("byteStride", n*4) == n*4
        offset = base + view.get("byteOffset", 0) + acc.get("byteOffset", 0)
        data = np.ndarray((len(poses), n), dtype="<f4", buffer=raw, offset=offset)
        data[:] = data + tracks[key] if key == "bar" else tracks[key]
        written.add(key)
    assert written == set(tracks)
    path = out / source.name
    if path.exists():
        if path.read_bytes() != raw:
            raise FileExistsError("Use a fresh output directory")
    else:
        path.write_bytes(raw)
    return path, validate_glb(path, expected_clip_name=source.stem)["errors"]
