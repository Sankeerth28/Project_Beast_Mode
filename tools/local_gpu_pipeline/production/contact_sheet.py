"""Small CPU diagnostic strips. Flat material IDs, depth-tested triangles, no studio effects."""
import cv2
import numpy as np


def raster(tri, shades, width, height):
    """Orthographic depth buffer. Test pixel centers with barycentric coordinates."""
    img = np.full((height, width, 3), (44, 37, 35), np.uint8)
    depth = np.full(width*height, -np.inf)
    for start in range(0, len(tri), 1024):
        block = tri[start:start+1024]
        lo = np.maximum(0, np.ceil(block[:, :, :2].min(1))).astype(int)
        hi = np.minimum([width-1, height-1], np.floor(block[:, :, :2].max(1))).astype(int)
        size = np.maximum(0, hi-lo+1)
        count = size[:, 0]*size[:, 1]
        idx = np.repeat(np.arange(len(block)), count)
        if not len(idx):
            continue
        offsets = np.arange(len(idx)) - (count.cumsum()-count)[idx]
        x = lo[idx, 0] + offsets % size[idx, 0]
        y = lo[idx, 1] + offsets // size[idx, 0]
        a, b, c = block[idx].transpose(1, 0, 2)
        u, v = b-a, c-a
        dx, dy = x-a[:, 0], y-a[:, 1]
        det = u[:, 0]*v[:, 1]-u[:, 1]*v[:, 0]
        with np.errstate(invalid="ignore", divide="ignore"):
            p = (dx*v[:, 1]-dy*v[:, 0])/det
            q = (dy*u[:, 0]-dx*u[:, 1])/det
            z = a[:, 2]+p*u[:, 2]+q*v[:, 2]
            hit = (np.abs(det) > 1e-12) & (p >= 0) & (q >= 0) & (p+q <= 1)
        pixel = y*width+x
        np.maximum.at(depth, pixel[hit], z[hit])
        front = hit & (z == depth[pixel])
        img[y[front], x[front]] = shades[start+idx[front]]
    return img


def views(points, faces, name, frame):
    colors = {"Skin": (125, 165, 211), "Tee": (160, 135, 45), "Shorts": (103, 75, 68),
              "shoes05": (80, 75, 72), "short02": (51, 43, 38)}
    images = []
    for yaw, label in [(0, "Front"), (90, "Side"), (36, "3/4")]:
        horizontal = name == "forearm_plank"
        width, height = 320, 272
        scale = 119 if not horizontal else 133
        angle = np.radians(yaw)
        co, si = np.cos(angle), np.sin(angle)
        triangles, shades = [], []
        for key, vertices in points.items():
            if key == "Platform" or key.startswith("Mat"):
                continue
            tri = vertices[faces[key]] @ np.array([[co, 0, si], [0, 1, 0], [-si, 0, co]])
            normal = np.cross(tri[:, 1]-tri[:, 0], tri[:, 2]-tri[:, 0])
            length = np.maximum(np.linalg.norm(normal, axis=1), 1e-10)
            light = .55 + .45*abs((normal @ np.array([-.33, .61, .72])) / length)
            color = (62, 157, 255) if key.startswith("Olympic") else colors.get(key, (55, 53, 55))
            shades.append((light[:, None]*color).astype(np.uint8))
            triangles.append(tri)
        tri = np.vstack(triangles)
        tri[:, :, :2] *= [scale, -scale]
        tri[:, :, :2] += [width/2, 202 if horizontal else height-14]
        img = raster(tri, np.vstack(shades), width, height)
        cv2.putText(img, f"{label}  key {frame:g}", (8, 18), 0, .45, (225, 225, 225), 1, cv2.LINE_AA)
        images.append(img)
    return np.vstack(images)


def save(output, name, label, frames):
    strip = np.hstack(frames)
    path = output / f"{name}-{label}.png"
    if not cv2.imwrite(str(path), strip):
        raise OSError(path)
