"""Center the DEV deadlift shaft between the two hand origins without editing the handoff."""
import hashlib
import json
from pathlib import Path
import struct

from pilot_bounds import measure
from verify import validate_glb


def center():
    source = Path("gpu_handoff/lod/conventional_deadlift.glb")
    raw = source.read_bytes()
    assert hashlib.sha256(raw).hexdigest() == "5117308d85118e638fb5f0d75479a588156ae77d1b64acc90c7429c76054066e"
    length = struct.unpack_from("<I", raw, 12)[0]
    doc = json.loads(raw[20:20 + length])
    payload = bytearray(raw[28 + length:])
    node = doc["nodes"][1]
    assert node["name"].startswith("Olympic bar")
    node["translation"][0] = 0
    anim = doc["animations"][0]
    channel, = [c for c in anim["channels"] if c["target"]["node"] == 1]
    assert channel["target"]["path"] == "translation"
    index = anim["samplers"][channel["sampler"]]["output"]
    assert sum(s["output"] == index for s in anim["samplers"]) == 1
    acc = doc["accessors"][index]
    view = doc["bufferViews"][acc["bufferView"]]
    assert acc["count"] == 73 and acc["componentType"] == 5126 and acc["type"] == "VEC3"
    offset = view["byteOffset"] + acc.get("byteOffset", 0)
    for frame in range(73):
        x = offset + frame * view.get("byteStride", 12)
        assert abs(struct.unpack_from("<f", payload, x)[0] + .291) < 1e-6
        struct.pack_into("<f", payload, x, 0)
    header = json.dumps(doc, ensure_ascii=False, separators=(",", ":")).encode()
    header += b" " * (-len(header) % 4)
    result = struct.pack("<4sIII4s", b"glTF", 2, 28+len(header)+len(payload), len(header), b"JSON")
    result += header + raw[20+length:28+length] + payload
    dest = Path("app/src/dev/assets/exercise_pilot/refined") / source.name
    dest.parent.mkdir(exist_ok=True)
    if dest.exists():
        assert dest.read_bytes() == result
    else:
        dest.write_bytes(result)
    report = validate_glb(dest, expected_clip_name=source.stem)
    assert not report["errors"], report["errors"]
    before, after = measure(source), measure(dest)
    for key in before:
        if key.startswith("Olympic bar"):
            for a, b in zip(before[key], after[key]):
                assert abs(b[0]+b[3]) < .01 and abs(b[0]-a[0]-291) < .01
                assert a[1:3] == b[1:3] and a[4:] == b[4:]
        elif key not in {"low", "high"}:
            assert before[key] == after[key], key
    print(len(result), hashlib.sha256(result).hexdigest(), report.get("warnings"))


if __name__ == "__main__":
    center()
