#!/usr/bin/env python3
"""
Project Beast Mode — Ascension 4.0 (Phase 7.1C, Stage C3)
Zero-Cost Apache 2.0 InstantMesh Client (HuggingFace ZeroGPU Space — Gradio 5.50.0 Queue Protocol).

Calls the live `TencentARC/InstantMesh` Gradio Space (`https://tencentarc-instantmesh.hf.space`)
using standard Python 3 HTTP/multipart + Gradio 5 Queue SSE (zero third-party pip installs required):
  1. Upload isolated component PNG/JPG via `/gradio_api/upload`
  2. Queue `fn_index=2` (`/preprocess`: rembg background removal & centering)
  3. Queue `fn_index=3` (`/generate_mvs`: Zero123++ v1.2 6-view diffusion -> populates gr.State[32])
  4. Queue `fn_index=4` (`/make3d`: InstantMesh-Large FlexiCubes using gr.State[32] -> OBJ + GLB)
  5. Download actual generated `.glb`, `.obj`, processed PNG, and 6-view sheet.
"""

from __future__ import annotations

import argparse
import json
import mimetypes
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from pathlib import Path

BASE_URL = "https://tencentarc-instantmesh.hf.space"


def auth_headers(extra: dict | None = None) -> dict:
    headers = {"User-Agent": "Mozilla/5.0"}
    token = os.environ.get("HF_TOKEN", "").strip()
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if extra:
        headers.update(extra)
    return headers


def upload_file(local_path: str) -> dict:
    boundary = f"----BeastMode{uuid.uuid4().hex}"
    fname = os.path.basename(local_path)
    ctype = mimetypes.guess_type(local_path)[0] or "application/octet-stream"
    raw = Path(local_path).read_bytes()
    body = (
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="files"; filename="{fname}"\r\n'
        f"Content-Type: {ctype}\r\n\r\n"
    ).encode("utf-8") + raw + f"\r\n--{boundary}--\r\n".encode("utf-8")

    upload_id = uuid.uuid4().hex[:10]
    req = urllib.request.Request(
        f"{BASE_URL}/gradio_api/upload?upload_id={upload_id}",
        data=body,
        headers=auth_headers({"Content-Type": f"multipart/form-data; boundary={boundary}"}),
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        uploaded = json.loads(resp.read().decode("utf-8"))
    if not uploaded:
        raise RuntimeError("Empty upload response from InstantMesh Space")
    remote_path = uploaded[0]
    return {
        "path": remote_path,
        "url": f"{BASE_URL}/gradio_api/file={urllib.parse.quote(remote_path)}",
        "orig_name": fname,
        "size": len(raw),
        "mime_type": ctype,
        "meta": {"_type": "gradio.FileData"},
    }


def call_gradio_queue(fn_index: int, data: list, session_hash: str, timeout: int = 240):
    payload = json.dumps({
        "data": data,
        "event_data": None,
        "fn_index": fn_index,
        "trigger_id": 1,
        "session_hash": session_hash,
    }).encode("utf-8")
    req = urllib.request.Request(
        f"{BASE_URL}/gradio_api/queue/join",
        data=payload,
        headers=auth_headers({"Content-Type": "application/json"}),
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        join_res = json.loads(resp.read().decode("utf-8"))
    event_id = join_res.get("event_id")

    sse_url = f"{BASE_URL}/gradio_api/queue/data?session_hash={urllib.parse.quote(session_hash)}"
    sse_req = urllib.request.Request(
        sse_url,
        headers=auth_headers({"Accept": "text/event-stream"}),
    )
    with urllib.request.urlopen(sse_req, timeout=timeout) as resp:
        for raw_line in resp:
            line = raw_line.decode("utf-8", errors="replace").strip()
            if not line.startswith("data:"):
                continue
            msg = json.loads(line[5:].strip())
            mtype = msg.get("msg")
            if mtype == "process_completed":
                if event_id and msg.get("event_id") and msg["event_id"] != event_id:
                    continue
                if not msg.get("success", False):
                    raise RuntimeError(
                        f"InstantMesh fn_index={fn_index} failed: {json.dumps(msg.get('output', msg))}"
                    )
                return msg["output"]["data"]
            if mtype == "queue_full":
                raise RuntimeError("InstantMesh ZeroGPU queue is currently full")
            if mtype == "unexpected_error":
                raise RuntimeError(f"InstantMesh unexpected_error: {msg}")
    raise RuntimeError(f"InstantMesh fn_index={fn_index} stream closed before process_completed")


def download_gradio_file(file_obj, out_path: str) -> str:
    if isinstance(file_obj, dict):
        url = file_obj.get("url")
        if not url and file_obj.get("path"):
            url = f"{BASE_URL}/gradio_api/file={urllib.parse.quote(file_obj['path'])}"
    elif isinstance(file_obj, str):
        url = file_obj if file_obj.startswith("http") else f"{BASE_URL}/gradio_api/file={urllib.parse.quote(file_obj)}"
    else:
        raise ValueError(f"Unexpected Gradio file object: {file_obj}")

    req = urllib.request.Request(url, headers=auth_headers())
    with urllib.request.urlopen(req, timeout=90) as r:
        Path(out_path).write_bytes(r.read())
    return out_path


def run_component(input_img: str, out_dir: str, name: str, steps: int = 75, seed: int = 42) -> dict:
    os.makedirs(out_dir, exist_ok=True)
    session_hash = uuid.uuid4().hex[:12]
    t0 = time.time()

    print(f"[{name}] Uploading {input_img} ...")
    file_data = upload_file(input_img)

    print(f"[{name}] Step 1/3: fn_index=2 (/preprocess: rembg + centering) ...")
    prep_out = call_gradio_queue(2, [file_data, True], session_hash, timeout=90)
    prep_file = prep_out[0]
    prep_local = os.path.join(out_dir, f"{name}_preprocessed.png")
    download_gradio_file(prep_file, prep_local)

    print(f"[{name}] Step 2/3: fn_index=3 (/generate_mvs: Zero123++ v1.2, steps={steps}, seed={seed}) ...")
    mvs_out = call_gradio_queue(3, [prep_file, steps, seed], session_hash, timeout=180)
    mv_state = mvs_out[0]
    mvs_file = mvs_out[1]
    mvs_local = os.path.join(out_dir, f"{name}_multiviews.png")
    download_gradio_file(mvs_file, mvs_local)

    print(f"[{name}] Step 3/3: fn_index=4 (/make3d: InstantMesh-Large FlexiCubes -> OBJ + GLB) ...")
    mesh_out = call_gradio_queue(4, [mv_state], session_hash, timeout=180)
    obj_local = os.path.join(out_dir, f"{name}_raw.obj")
    glb_local = os.path.join(out_dir, f"{name}_raw.glb")
    download_gradio_file(mesh_out[0], obj_local)
    download_gradio_file(mesh_out[1], glb_local)

    elapsed = round(time.time() - t0, 2)
    meta = {
        "component": name,
        "input_image": input_img,
        "preprocessed_png": prep_local,
        "multiviews_png": mvs_local,
        "raw_obj": obj_local,
        "raw_obj_bytes": os.path.getsize(obj_local),
        "raw_glb": glb_local,
        "raw_glb_bytes": os.path.getsize(glb_local),
        "sample_steps": steps,
        "sample_seed": seed,
        "elapsed_sec": elapsed,
    }
    Path(os.path.join(out_dir, f"{name}_meta.json")).write_text(json.dumps(meta, indent=2))
    print(f"[{name}] DONE in {elapsed}s | GLB={meta['raw_glb_bytes']} bytes | OBJ={meta['raw_obj_bytes']} bytes")
    return meta


STAGE_C3_COMPONENTS = [
    ("01_corinthian_helmet", "docs/concepts/phase_7_1c/stage_c3_inputs/01_corinthian_helmet.jpg"),
    ("02_sculpted_chestplate", "docs/concepts/phase_7_1c/stage_c3_inputs/02_sculpted_chestplate.jpg"),
    ("03_layered_pauldron", "docs/concepts/phase_7_1c/stage_c3_inputs/03_layered_pauldron.jpg"),
    ("04_engraved_gauntlet", "docs/concepts/phase_7_1c/stage_c3_inputs/04_engraved_gauntlet.jpg"),
    ("05_layered_waist_armour", "docs/concepts/phase_7_1c/stage_c3_inputs/05_layered_waist_armour.jpg"),
]


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("--input")
    p.add_argument("--out-dir")
    p.add_argument("--name")
    p.add_argument("--batch-c3", action="store_true", help="Run all 5 Stage C3 isolated armour components")
    p.add_argument("--steps", type=int, default=75)
    p.add_argument("--seed", type=int, default=42)
    args = p.parse_args()
    if args.batch_c3:
        for comp_name, inp in STAGE_C3_COMPONENTS:
            out_dir = os.path.join("assets_src/characters/stage_c3_sculpts", comp_name)
            run_component(inp, out_dir, comp_name, steps=args.steps, seed=args.seed)
        return
    if not (args.input and args.out_dir and args.name):
        p.error("Provide --batch-c3 OR all of --input, --out-dir, --name")
    run_component(args.input, args.out_dir, args.name, steps=args.steps, seed=args.seed)


if __name__ == "__main__":
    main()
